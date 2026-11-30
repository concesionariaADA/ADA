package web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;

/**
 * {@code GET /api/salud}: le indica al frontend que el backend está en funcionamiento.
 *
 * <p>[Capa de presentación: web] [Polimorfismo] implementa {@link HttpHandler} y sobrescribe
 * {@link #handle(HttpExchange)}; el {@code HttpServer} del JDK lo invoca por cada petición.
 *
 * <p>Respuestas: 200 {@code {"estado":"ok"}}; 404 si la ruta no es exactamente
 * {@code /api/salud}; 405 (con {@code Allow: GET}) para otro método.
 */
final class ManejadorSalud implements HttpHandler {

    /** Crea el manejador; no guarda estado. */
    ManejadorSalud() {
    }

    /**
     * Atiende la petición y siempre cierra el intercambio.
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla el envío de la respuesta
     */
    @Override
    public void handle(HttpExchange intercambio) throws IOException {
        // try-with-resources sobre el intercambio: HttpExchange es AutoCloseable y se cierra al salir.
        try (intercambio) {
            // El contexto del JDK coincide por prefijo, por eso se compara la ruta exacta.
            if (!"/api/salud".equals(intercambio.getRequestURI().getPath())) {
                Respuestas.enviarJson(intercambio, 404, "{\"error\":\"no encontrado\"}");
            } else if (!"GET".equals(intercambio.getRequestMethod())) {
                intercambio.getResponseHeaders().set("Allow", "GET");
                Respuestas.enviarJson(intercambio, 405, "{\"error\":\"metodo no permitido\"}");
            } else {
                Respuestas.enviarJson(intercambio, 200, "{\"estado\":\"ok\"}");
            }
        }
    }
}
