package com.ada.servidor;

import com.ada.catalogo.CatalogoPublico;
import com.ada.catalogo.MarcaPublica;
import com.ada.catalogo.VehiculoPublico;
import com.ada.dominio.Descriptible;
import com.ada.persistencia.PersistenciaException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Read-only API of the front office (S2, S6), under {@code /api/publico}. It needs no session
 * and answers only GET and HEAD:
 * <ul>
 *   <li>{@code GET /api/publico/marcas}: the enabled brands, ordered by name,
 *       {@code [{"id":n,"nombre":"...","logo":"/img/marcas/..."}]}.</li>
 *   <li>{@code GET /api/publico/vehiculos?marca=<id>}: the brand and its available units,
 *       {@code {"marca":{...},"vehiculos":[{"tipo":"AUTOMOVIL","tipoDescripcion":"Automóvil",
 *       "modelo":"...","anio":n,"color":"...","condicion":"Nueva","condicionCodigo":"NUEVA",
 *       "kilometraje":n,"precio":n,"transmision":"Automática", ...type fields,"imagen":"..."|null}]}};
 *       400 for a missing or invalid id and 404 when the brand is unknown or not enabled.</li>
 *   <li>{@code GET /api/publico/catalogo}: the available units of every enabled brand (L6),
 *       {@code {"vehiculos":[...]}} with the same vehicle fields.</li>
 * </ul>
 * Every vehicle also carries its brand as {@code "marcaId"} and {@code "marca"} (name).
 * Units never carry their internal id nor their serial number. Database errors answer 500
 * {@code {"ok":false}}; any other path answers 404.
 */
final class ManejadorApiPublico implements HttpHandler {

    static final String RUTA = "/api/publico";
    private static final String RECHAZO = "{\"ok\":false}";

    private final CatalogoPublico catalogo;

    /** @param catalogo public queries, or null so every path answers 404 */
    ManejadorApiPublico(CatalogoPublico catalogo) {
        this.catalogo = catalogo;
    }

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
                switch (ruta) {
                    case RUTA + "/marcas" -> marcas(intercambio);
                    case RUTA + "/vehiculos" -> vehiculos(intercambio);
                    case RUTA + "/catalogo" -> catalogoCompleto(intercambio);
                    default -> noEncontrado(intercambio);
                }
            } catch (PersistenciaException | IllegalStateException e) {
                System.err.println("Public API: could not read the catalog: " + e.getMessage());
                Respuestas.enviarJson(intercambio, 500, RECHAZO);
            }
        }
    }

    private void marcas(HttpExchange intercambio) throws IOException {
        List<MarcaPublica> marcas = catalogo.listarMarcasHabilitadas();
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < marcas.size(); i++) {
            if (i > 0) {
                json.append(',');
            }
            json.append(marcaJson(marcas.get(i)));
        }
        Respuestas.enviarJson(intercambio, 200, json.append(']').toString());
    }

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

    private void catalogoCompleto(HttpExchange intercambio) throws IOException {
        Respuestas.enviarJson(intercambio, 200,
                "{\"vehiculos\":" + listaJson(catalogo.listarCatalogoDisponible()) + '}');
    }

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

    /** The {@code marca} query parameter as a positive id, or null when missing or invalid. */
    static Integer idDeMarca(String consulta) {
        Map<String, String> parametros = ManejadorApiAdmin.leerFormulario(consulta == null ? "" : consulta);
        if (parametros == null) {
            return null;
        }
        String valor = parametros.get("marca");
        if (valor == null || !valor.matches("[0-9]{1,9}")) {
            return null;
        }
        int id = Integer.parseInt(valor);
        return id > 0 ? id : null;
    }

    private static void noEncontrado(HttpExchange intercambio) throws IOException {
        Respuestas.enviarJson(intercambio, 404, "{\"error\":\"No encontrado\"}");
    }

    private static String marcaJson(MarcaPublica marca) {
        return "{\"id\":" + marca.id() + ",\"nombre\":" + Respuestas.textoJson(marca.nombre())
                + ",\"logo\":" + Respuestas.textoJson(marca.logo()) + '}';
    }

    private static String vehiculoJson(VehiculoPublico vehiculo) {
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

    private static String descripcion(Descriptible valor) {
        return valor == null ? "null" : Respuestas.textoJson(valor.getDescripcion());
    }

    private static String textoONulo(String valor) {
        return valor == null ? "null" : Respuestas.textoJson(valor);
    }
}
