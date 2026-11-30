package web;

import catalogo.CatalogoPublico;
import catalogo.MarcaPublica;
import catalogo.VehiculoPublico;
import modelo.Descriptible;
import exception.PersistenciaException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * API de solo lectura del frontoffice (S2, S6), bajo {@code /api/publico}. No requiere sesión y
 * solo responde GET y HEAD:
 * <ul>
 *   <li>{@code GET /api/publico/marcas}: las marcas habilitadas, ordenadas por nombre,
 *       {@code [{"id":n,"nombre":"...","logo":"/img/marcas/..."}]}.</li>
 *   <li>{@code GET /api/publico/vehiculos?marca=<id>}: la marca y sus unidades disponibles,
 *       {@code {"marca":{...},"vehiculos":[{"tipo":"AUTOMOVIL","tipoDescripcion":"Automóvil",
 *       "modelo":"...","anio":n,"color":"...","condicion":"Nueva","condicionCodigo":"NUEVA",
 *       "kilometraje":n,"precio":n,"transmision":"Automática", ...campos del tipo,"imagen":"..."|null}]}};
 *       400 para un id faltante o inválido y 404 cuando la marca es desconocida o no está
 *       habilitada.</li>
 *   <li>{@code GET /api/publico/catalogo}: las unidades disponibles de todas las marcas
 *       habilitadas (L6), {@code {"vehiculos":[...]}} con los mismos campos de vehículo.</li>
 * </ul>
 * Cada vehículo lleva además su marca como {@code "marcaId"} y {@code "marca"} (nombre). Las
 * unidades nunca llevan su id interno ni su número de serie. Los errores de base de datos responden
 * 500 {@code {"ok":false}}; cualquier otra ruta responde 404.
 *
 * <p>[Capa de presentación: web] [Polimorfismo] implementa {@link HttpHandler}.
 * [Patrón de diseño: Inyección de dependencias] recibe el {@link CatalogoPublico} por constructor:
 * depende de la [Interfaz], no de su implementación JDBC.
 *
 * <p>[Excepciones] captura {@link PersistenciaException} y la traduce a un 500 sin mostrar detalles
 * internos al cliente.
 */
final class ManejadorApiPublico implements HttpHandler {

    /** Prefijo de las rutas de esta API. */
    static final String RUTA = "/api/publico";
    /** Cuerpo de la respuesta 500. */
    private static final String RECHAZO = "{\"ok\":false}";

    /** Consultas públicas; null si no hay base configurada. */
    private final CatalogoPublico catalogo;

    /**
     * Crea el manejador.
     *
     * @param catalogo consultas públicas, o null para que todas las rutas respondan 404
     */
    ManejadorApiPublico(CatalogoPublico catalogo) {
        this.catalogo = catalogo;
    }

    /**
     * Rutea la petición al endpoint que corresponde según su ruta exacta.
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla el envío de la respuesta
     */
    @Override
    public void handle(HttpExchange intercambio) throws IOException {
        try (intercambio) {
            if (!ArchivosEstaticos.esMetodoDeLectura(intercambio)) {
                Respuestas.metodoNoPermitido(intercambio, ArchivosEstaticos.METODOS_PERMITIDOS);
                return;
            }
            String ruta = intercambio.getRequestURI().getPath();
            if (catalogo == null) {
                noEncontrado(intercambio);
                return;
            }
            try {
                // Ruteo con switch sobre String: RUTA + "/..." son constantes en tiempo de compilación.
                switch (ruta) {
                    case RUTA + "/marcas" -> marcas(intercambio);
                    case RUTA + "/vehiculos" -> vehiculos(intercambio);
                    case RUTA + "/catalogo" -> catalogoCompleto(intercambio);
                    default -> noEncontrado(intercambio);
                }
            } catch (PersistenciaException | IllegalStateException e) {
                // El detalle queda en el log del servidor; el cliente solo recibe {"ok":false}.
                System.err.println("Public API: could not read the catalog: " + e.getMessage());
                Respuestas.enviarJson(intercambio, 500, RECHAZO);
            }
        }
    }

    /**
     * {@code GET /api/publico/marcas}: envía el arreglo JSON de marcas habilitadas.
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla el envío
     */
    private void marcas(HttpExchange intercambio) throws IOException {
        List<MarcaPublica> marcas = catalogo.listarMarcasHabilitadas();
        // Armado manual del arreglo JSON: una coma antes de cada elemento salvo el primero.
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < marcas.size(); i++) {
            if (i > 0) {
                json.append(',');
            }
            json.append(marcaJson(marcas.get(i)));
        }
        Respuestas.enviarJson(intercambio, 200, json.append(']').toString());
    }

    /**
     * {@code GET /api/publico/vehiculos?marca=<id>}: envía la marca y sus unidades disponibles.
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla el envío
     */
    private void vehiculos(HttpExchange intercambio) throws IOException {
        Integer id = idDeMarca(intercambio.getRequestURI().getRawQuery());
        if (id == null) {
            Respuestas.enviarJson(intercambio, 400, "{\"error\":\"La marca indicada no es válida.\"}");
            return;
        }
        Optional<MarcaPublica> marca = catalogo.buscarMarcaHabilitada(id);
        if (marca.isEmpty()) {
            noEncontrado(intercambio);
            return;
        }
        String json = "{\"marca\":" + marcaJson(marca.get()) + ",\"vehiculos\":"
                + listaJson(catalogo.listarVehiculosDisponibles(id)) + '}';
        Respuestas.enviarJson(intercambio, 200, json);
    }

    /**
     * {@code GET /api/publico/catalogo}: envía todas las unidades disponibles (L6).
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla el envío
     */
    private void catalogoCompleto(HttpExchange intercambio) throws IOException {
        Respuestas.enviarJson(intercambio, 200,
                "{\"vehiculos\":" + listaJson(catalogo.listarCatalogoDisponible()) + '}');
    }

    /**
     * Convierte una lista de unidades en un arreglo JSON.
     *
     * @param vehiculos unidades a convertir
     * @return el arreglo JSON
     */
    private static String listaJson(List<VehiculoPublico> vehiculos) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < vehiculos.size(); i++) {
            if (i > 0) {
                json.append(',');
            }
            json.append(vehiculoJson(vehiculos.get(i)));
        }
        return json.append(']').toString();
    }

    /**
     * Lee el parámetro {@code marca} de la consulta como id positivo.
     *
     * @param consulta query string cruda (sin decodificar), o null
     * @return el id, o null cuando falta o no es válido
     */
    static Integer idDeMarca(String consulta) {
        Map<String, String> parametros = ManejadorApiAdmin.leerFormulario(consulta == null ? "" : consulta);
        if (parametros == null) {
            return null;
        }
        // Hasta 9 dígitos: así Integer.parseInt nunca desborda.
        String valor = parametros.get("marca");
        if (valor == null || !valor.matches("[0-9]{1,9}")) {
            return null;
        }
        int id = Integer.parseInt(valor);
        return id > 0 ? id : null;
    }

    /**
     * Envía 404 en JSON.
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla el envío
     */
    private static void noEncontrado(HttpExchange intercambio) throws IOException {
        Respuestas.enviarJson(intercambio, 404, "{\"error\":\"No encontrado\"}");
    }

    /**
     * Convierte una marca en un objeto JSON.
     *
     * @param marca marca a convertir
     * @return {@code {"id":n,"nombre":"...","logo":"..."}}
     */
    private static String marcaJson(MarcaPublica marca) {
        return "{\"id\":" + marca.id() + ",\"nombre\":" + Respuestas.textoJson(marca.nombre())
                + ",\"logo\":" + Respuestas.textoJson(marca.logo()) + '}';
    }

    /**
     * Convierte una unidad en un objeto JSON, con los campos comunes y los propios de su tipo.
     *
     * @param vehiculo unidad a convertir
     * @return el objeto JSON
     */
    private static String vehiculoJson(VehiculoPublico vehiculo) {
        // Los textos pasan por Respuestas.textoJson (escapes); los números se escriben tal cual.
        StringBuilder json = new StringBuilder("{")
                .append("\"marcaId\":").append(vehiculo.marcaId())
                .append(",\"marca\":").append(Respuestas.textoJson(vehiculo.marca()))
                .append(",\"tipo\":").append(Respuestas.textoJson(vehiculo.tipo().name()))
                .append(",\"tipoDescripcion\":").append(Respuestas.textoJson(vehiculo.tipo().getDescripcion()))
                .append(",\"modelo\":").append(Respuestas.textoJson(vehiculo.modelo()))
                .append(",\"anio\":").append(vehiculo.anio())
                .append(",\"color\":").append(textoONulo(vehiculo.color()))
                .append(",\"condicion\":").append(Respuestas.textoJson(vehiculo.condicion().getDescripcion()))
                .append(",\"condicionCodigo\":").append(Respuestas.textoJson(vehiculo.condicion().name()))
                .append(",\"kilometraje\":").append(vehiculo.kilometraje())
                .append(",\"precio\":").append(vehiculo.precio().toPlainString())
                .append(",\"transmision\":").append(descripcion(vehiculo.transmision()));
        // Campos propios de cada tipo de vehículo.
        switch (vehiculo.tipo()) {
            case AUTOMOVIL -> json.append(",\"carroceria\":").append(descripcion(vehiculo.carroceria()));
            case CAMIONETA -> json.append(",\"cabina\":").append(descripcion(vehiculo.cabina()))
                    .append(",\"traccion\":").append(descripcion(vehiculo.traccion()));
            case MOTOCICLETA -> json.append(",\"estilo\":").append(descripcion(vehiculo.estilo()))
                    .append(",\"cilindrada\":")
                    .append(vehiculo.cilindrada() == null ? "null" : vehiculo.cilindrada().toString());
        }
        return json.append(",\"imagen\":").append(textoONulo(vehiculo.imagen())).append('}').toString();
    }

    /**
     * Descripción legible de un valor de enum como texto JSON.
     *
     * <p>[Polimorfismo] recibe cualquier enum que implemente la [Interfaz] {@link Descriptible}
     * (transmisión, carrocería, cabina, tracción, estilo) y llama a su {@code getDescripcion()}.
     *
     * @param valor valor a describir, o null
     * @return el texto JSON, o {@code null} literal
     */
    private static String descripcion(Descriptible valor) {
        return valor == null ? "null" : Respuestas.textoJson(valor.getDescripcion());
    }

    /**
     * Texto JSON de un valor que admite null.
     *
     * @param valor texto, o null
     * @return el texto JSON, o {@code null} literal
     */
    private static String textoONulo(String valor) {
        return valor == null ? "null" : Respuestas.textoJson(valor);
    }
}
