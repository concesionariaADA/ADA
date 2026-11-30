package web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Área pública: {@code /} es el inicio del frontoffice, {@code /marca} la página de una marca (S6;
 * su {@code ?id=} lo lee el script de la página), {@code /catalogo} el catálogo completo (L6) y
 * {@code /css/**}, {@code /js/**} y {@code /img/**} corresponden a las carpetas del mismo nombre
 * dentro de {@code frontend/}. Cada prefijo queda confinado a su propia carpeta, así el área
 * pública nunca puede llegar a las páginas de admin.
 *
 * <p>[Capa de presentación: web] [Polimorfismo] implementa {@link HttpHandler}.
 * [Colecciones] usa una {@link List} de carpetas y un {@link Map} inmutable de páginas.
 */
final class ManejadorPublico implements HttpHandler {

    /** Carpetas de recursos estáticos que se publican tal cual. */
    private static final List<String> CARPETAS = List.of("css", "js", "img");
    /** Páginas del frontoffice: ruta exacta a archivo dentro de {@code templates/frontoffice}. */
    private static final Map<String, String> PAGINAS = Map.of(
            "/", "index.html",
            "/marca", "marca.html",
            "/catalogo", "catalogo.html");

    /** Carpeta raíz {@code frontend/}. */
    private final Path directorioFrontend;

    /**
     * Crea el manejador.
     *
     * @param directorioFrontend carpeta raíz {@code frontend/}
     */
    ManejadorPublico(Path directorioFrontend) {
        this.directorioFrontend = directorioFrontend;
    }

    /**
     * Sirve una página del frontoffice o un recurso estático; responde 404 si la ruta no
     * corresponde a ninguno y 405 si el método no es GET ni HEAD.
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
            // Primero las páginas con ruta exacta.
            String ruta = intercambio.getRequestURI().getPath();
            String pagina = PAGINAS.get(ruta);
            if (pagina != null) {
                ArchivosEstaticos.servir(intercambio,
                        directorioFrontend.resolve("templates").resolve("frontoffice"), pagina);
                return;
            }
            // Después los recursos: el resto de la ruta se resuelve dentro de la carpeta del prefijo.
            for (String carpeta : CARPETAS) {
                String prefijo = "/" + carpeta + "/";
                if (ruta.startsWith(prefijo)) {
                    ArchivosEstaticos.servir(intercambio, directorioFrontend.resolve(carpeta),
                            ruta.substring(prefijo.length()));
                    return;
                }
            }
            Respuestas.noEncontrado(intercambio);
        }
    }
}
