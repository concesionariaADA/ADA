package web;

import exception.ImagenInvalidaException;

import catalogo.HabilitacionMarcas;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Map;

/**
 * Permite elegir desde la página "Marcas" de {@code /admin} qué marcas muestra el frontoffice (S3,
 * S4, RN23, RN29). Una marca se habilita de a una y siempre con su logo; el logo se envía como
 * cuerpo crudo de la petición y {@link AlmacenImagenes} lo valida por su contenido (S5). La sesión
 * ya la verificó el filtro de admin.
 * <ul>
 *   <li>{@code POST /api/admin/marcas/habilitar?id=} — cuerpo: la imagen cruda; guarda el logo y
 *       habilita la marca; 200 {@code {"ok":true,"id","logoRuta"}}.</li>
 *   <li>{@code POST /api/admin/marcas/logo?id=} — cuerpo: la imagen cruda; reemplaza el logo de una
 *       marca habilitada; 200 {@code {"ok":true,"id","logoRuta"}}. El archivo anterior se
 *       conserva.</li>
 *   <li>{@code POST /api/admin/marcas/deshabilitar} — campo de formulario {@code id}: oculta la
 *       marca del frontoffice, conserva su logo y nunca marca {@code baja}; 200
 *       {@code {"ok":true,"id"}}.</li>
 * </ul>
 * Los errores responden {@code {"error","campo"}}: 400 para un id faltante o inválido o una imagen
 * vacía, 404 cuando no existe esa marca (sin {@code baja}; habilitada, para un cambio de logo), 413
 * para una imagen de más de 2 MB, 415 para un formato de imagen no aceptado (SVG incluido) o un
 * cuerpo de {@code deshabilitar} que no es un formulario; 500 {@code {"ok":false}} ante un error de
 * base de datos.
 *
 * <p>[Capa de presentación: web] módulo de rutas al que delega {@link ManejadorApiAdmin}.
 * [Patrón de diseño: Inyección de dependencias] recibe la [Interfaz] {@link HabilitacionMarcas} y
 * el {@link AlmacenImagenes} por constructor.
 *
 * <p>[Excepciones] traduce {@link ImagenInvalidaException} al código HTTP que trae y
 * {@link SQLException} a 500.
 */
final class AbmMarcasAdmin {

    /** Ruta para habilitar una marca con su logo. */
    static final String RUTA_HABILITAR = "/api/admin/marcas/habilitar";
    /** Ruta para reemplazar el logo de una marca habilitada. */
    static final String RUTA_LOGO = "/api/admin/marcas/logo";
    /** Ruta para deshabilitar una marca. */
    static final String RUTA_DESHABILITAR = "/api/admin/marcas/deshabilitar";

    /** Mensaje para un id de marca faltante o inválido. */
    static final String ERROR_MARCA = "Elija una marca de la lista.";
    /** Mensaje para una marca inexistente o dada de baja. */
    static final String ERROR_INEXISTENTE = "No existe la marca o está dada de baja.";
    /** Mensaje para un cambio de logo de una marca no habilitada. */
    static final String ERROR_NO_HABILITADA = "La marca no está habilitada: habilítela desde \"Alta de marca\".";
    /** Mensaje cuando no se pudo escribir la imagen en disco. */
    static final String ERROR_GUARDAR = "No se pudo guardar la imagen.";

    /** Cuerpo de la respuesta 500. */
    private static final String RECHAZO = "{\"ok\":false}";

    /** Habilitación de marcas en la base. */
    private final HabilitacionMarcas marcas;
    /** Almacén de archivos de imagen. */
    private final AlmacenImagenes almacen;

    /**
     * Crea el módulo.
     *
     * @param marcas  habilitación de marcas en la base
     * @param almacen almacén de imágenes subidas
     */
    AbmMarcasAdmin(HabilitacionMarcas marcas, AlmacenImagenes almacen) {
        this.marcas = marcas;
        this.almacen = almacen;
    }

    /**
     * Responde la petición cuando la ruta es uno de estos endpoints.
     *
     * @param ruta        ruta exacta de la petición
     * @param intercambio petición y respuesta HTTP
     * @return true si la ruta pertenece a este módulo (y ya se respondió); false en otro caso
     * @throws IOException si falla la lectura o el envío
     */
    boolean atender(String ruta, HttpExchange intercambio) throws IOException {
        // Switch con varias etiquetas por caso: las tres rutas exigen POST.
        switch (ruta) {
            case RUTA_HABILITAR, RUTA_LOGO, RUTA_DESHABILITAR -> {
                if (!"POST".equals(intercambio.getRequestMethod())) {
                    intercambio.getResponseHeaders().set("Allow", "POST");
                    Respuestas.enviarJson(intercambio, 405, "{\"error\":\"metodo no permitido\"}");
                } else if (RUTA_DESHABILITAR.equals(ruta)) {
                    deshabilitar(intercambio);
                } else {
                    guardarLogo(intercambio, RUTA_HABILITAR.equals(ruta));
                }
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /**
     * Habilita la marca con su logo, o reemplaza el logo de una marca habilitada.
     *
     * @param intercambio petición (id en la query, imagen en el cuerpo) y respuesta HTTP
     * @param habilitar   true para habilitar; false para solo cambiar el logo
     * @throws IOException si falla el envío
     */
    private void guardarLogo(HttpExchange intercambio, boolean habilitar) throws IOException {
        // El id viaja en la query porque el cuerpo son los bytes de la imagen.
        String consulta = intercambio.getRequestURI().getRawQuery();
        Integer id = id(ManejadorApiAdmin.leerFormulario(consulta == null ? "" : consulta));
        if (id == null) {
            enviarError(intercambio, 400, ERROR_MARCA, "id");
            return;
        }
        // Paso 1: validar y escribir el archivo.
        String ruta;
        try {
            ruta = almacen.guardar(AlmacenImagenes.MARCAS, AlmacenImagenes.leerCuerpo(intercambio));
        } catch (ImagenInvalidaException e) {
            enviarError(intercambio, e.getCodigo(), e.getMessage(), "logo");
            return;
        } catch (IOException e) {
            System.err.println("Admin brands: could not write the logo: " + e.getMessage());
            enviarError(intercambio, 500, ERROR_GUARDAR, "logo");
            return;
        }
        // Paso 2: guardar la ruta en la base; si falla, se borra el archivo recién escrito.
        boolean cambiada;
        try {
            cambiada = habilitar ? marcas.habilitar(id, ruta) : marcas.cambiarLogo(id, ruta);
        } catch (SQLException | IllegalStateException e) {
            almacen.descartar(ruta);
            registrarError(e);
            Respuestas.enviarJson(intercambio, 500, RECHAZO);
            return;
        }
        if (!cambiada) {
            // El archivo se acaba de escribir y nada apunta a él: no es una imagen vieja.
            almacen.descartar(ruta);
            enviarError(intercambio, 404, habilitar ? ERROR_INEXISTENTE : ERROR_NO_HABILITADA, null);
            return;
        }
        Respuestas.enviarJson(intercambio, 200, "{\"ok\":true,\"id\":" + id
                + ",\"logoRuta\":" + Respuestas.textoJson(ruta) + "}");
    }

    /**
     * Deshabilita la marca indicada en el campo {@code id} del formulario.
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla la lectura o el envío
     */
    private void deshabilitar(HttpExchange intercambio) throws IOException {
        if (!ManejadorApiAdmin.esFormulario(intercambio.getRequestHeaders().getFirst("Content-Type"))) {
            enviarError(intercambio, 415, ERROR_MARCA, null);
            return;
        }
        // Límite de tamaño: se lee un byte más que el máximo para detectar un cuerpo demasiado grande.
        byte[] cuerpo;
        try (InputStream entrada = intercambio.getRequestBody()) {
            cuerpo = entrada.readNBytes(ManejadorApiAdmin.CUERPO_MAXIMO + 1);
        }
        if (cuerpo.length > ManejadorApiAdmin.CUERPO_MAXIMO) {
            enviarError(intercambio, 413, ERROR_MARCA, null);
            return;
        }
        Integer id = id(ManejadorApiAdmin.leerFormulario(new String(cuerpo, StandardCharsets.UTF_8)));
        if (id == null) {
            enviarError(intercambio, 400, ERROR_MARCA, "id");
            return;
        }
        boolean cambiada;
        try {
            cambiada = marcas.deshabilitar(id);
        } catch (SQLException | IllegalStateException e) {
            registrarError(e);
            Respuestas.enviarJson(intercambio, 500, RECHAZO);
            return;
        }
        if (!cambiada) {
            enviarError(intercambio, 404, ERROR_INEXISTENTE, null);
            return;
        }
        Respuestas.enviarJson(intercambio, 200, "{\"ok\":true,\"id\":" + id + "}");
    }

    /**
     * Lee el id positivo de marca del campo {@code id}.
     *
     * @param campos campos del formulario o de la query, o null si no se pudieron leer
     * @return el id, o null cuando falta o no es válido
     */
    private static Integer id(Map<String, String> campos) {
        String texto = campos == null ? null : campos.get("id");
        if (texto == null || !texto.matches("[0-9]{1,9}")) {
            return null;
        }
        int id = Integer.parseInt(texto);
        return id > 0 ? id : null;
    }

    /**
     * Registra un error en la salida de errores del servidor.
     *
     * @param e excepción ocurrida
     */
    private static void registrarError(Exception e) {
        // Pattern matching de instanceof: si es SQLException queda disponible como "sql".
        if (e instanceof SQLException sql) {
            System.err.println("Admin brands: database error (SQLState " + sql.getSQLState() + ")");
        } else {
            System.err.println("Admin brands: " + e.getMessage());
        }
    }

    /**
     * Envía un error JSON {@code {"error":"...","campo":"..."}}.
     *
     * @param intercambio petición y respuesta HTTP
     * @param codigo      código de estado HTTP
     * @param mensaje     mensaje para el usuario
     * @param campo       campo del formulario con el error, o null
     * @throws IOException si falla el envío
     */
    private static void enviarError(HttpExchange intercambio, int codigo, String mensaje, String campo)
            throws IOException {
        Respuestas.enviarJson(intercambio, codigo, "{\"error\":" + Respuestas.textoJson(mensaje)
                + (campo == null ? "" : ",\"campo\":" + Respuestas.textoJson(campo)) + "}");
    }
}
