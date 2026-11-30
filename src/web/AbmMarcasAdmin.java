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
 * Chooses from the {@code /admin} "Marcas" page which brands the front office shows (S3, S4,
 * RN23, RN29). A brand is enabled one at a time and always with its logo; the logo is sent as
 * the raw request body and checked by its content in {@link AlmacenImagenes} (S5). The session
 * was already checked by the admin filter.
 * <ul>
 *   <li>{@code POST /api/admin/marcas/habilitar?id=} — raw image body: saves the logo and enables
 *       the brand; 200 {@code {"ok":true,"id","logoRuta"}}.</li>
 *   <li>{@code POST /api/admin/marcas/logo?id=} — raw image body: replaces the logo of an enabled
 *       brand; 200 {@code {"ok":true,"id","logoRuta"}}. The previous file is kept.</li>
 *   <li>{@code POST /api/admin/marcas/deshabilitar} — form field {@code id}: hides the brand from
 *       the front office, keeping its logo and never setting {@code baja}; 200
 *       {@code {"ok":true,"id"}}.</li>
 * </ul>
 * Errors answer {@code {"error","campo"}}: 400 for a missing or invalid id or an empty image,
 * 404 when there is no such brand (not {@code baja}; enabled for a logo change), 413 for an
 * image over 2 MB, 415 for an image format that is not accepted (SVG included) or a
 * {@code deshabilitar} body that is not a form; 500 {@code {"ok":false}} on a database error.
 */
final class AbmMarcasAdmin {

    static final String RUTA_HABILITAR = "/api/admin/marcas/habilitar";
    static final String RUTA_LOGO = "/api/admin/marcas/logo";
    static final String RUTA_DESHABILITAR = "/api/admin/marcas/deshabilitar";

    static final String ERROR_MARCA = "Elija una marca de la lista.";
    static final String ERROR_INEXISTENTE = "No existe la marca o está dada de baja.";
    static final String ERROR_NO_HABILITADA = "La marca no está habilitada: habilítela desde \"Alta de marca\".";
    static final String ERROR_GUARDAR = "No se pudo guardar la imagen.";

    private static final String RECHAZO = "{\"ok\":false}";

    private final HabilitacionMarcas marcas;
    private final AlmacenImagenes almacen;

    AbmMarcasAdmin(HabilitacionMarcas marcas, AlmacenImagenes almacen) {
        this.marcas = marcas;
        this.almacen = almacen;
    }

    /** Answers the request when the path is one of these endpoints; false otherwise. */
    boolean atender(String ruta, HttpExchange intercambio) throws IOException {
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

    /** Enables the brand with its logo, or replaces the logo of an enabled brand. */
    private void guardarLogo(HttpExchange intercambio, boolean habilitar) throws IOException {
        String consulta = intercambio.getRequestURI().getRawQuery();
        Integer id = id(ManejadorApiAdmin.leerFormulario(consulta == null ? "" : consulta));
        if (id == null) {
            enviarError(intercambio, 400, ERROR_MARCA, "id");
            return;
        }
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
            // The file was written just now and nothing points to it: it is not an old image.
            almacen.descartar(ruta);
            enviarError(intercambio, 404, habilitar ? ERROR_INEXISTENTE : ERROR_NO_HABILITADA, null);
            return;
        }
        Respuestas.enviarJson(intercambio, 200, "{\"ok\":true,\"id\":" + id
                + ",\"logoRuta\":" + Respuestas.textoJson(ruta) + "}");
    }

    private void deshabilitar(HttpExchange intercambio) throws IOException {
        if (!ManejadorApiAdmin.esFormulario(intercambio.getRequestHeaders().getFirst("Content-Type"))) {
            enviarError(intercambio, 415, ERROR_MARCA, null);
            return;
        }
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

    /** The positive brand id of the {@code id} field, or null when it is missing or invalid. */
    private static Integer id(Map<String, String> campos) {
        String texto = campos == null ? null : campos.get("id");
        if (texto == null || !texto.matches("[0-9]{1,9}")) {
            return null;
        }
        int id = Integer.parseInt(texto);
        return id > 0 ? id : null;
    }

    private static void registrarError(Exception e) {
        if (e instanceof SQLException sql) {
            System.err.println("Admin brands: database error (SQLState " + sql.getSQLState() + ")");
        } else {
            System.err.println("Admin brands: " + e.getMessage());
        }
    }

    private static void enviarError(HttpExchange intercambio, int codigo, String mensaje, String campo)
            throws IOException {
        Respuestas.enviarJson(intercambio, codigo, "{\"error\":" + Respuestas.textoJson(mensaje)
                + (campo == null ? "" : ",\"campo\":" + Respuestas.textoJson(campo)) + "}");
    }
}
