package com.ada.servidor;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Public area: {@code /} is the frontoffice home, {@code /marca} the brand page (S6, its
 * {@code ?id=} is read by the page script), {@code /catalogo} the full catalog (L6) and
 * {@code /css/**}, {@code /js/**}
 * and {@code /img/**} map to the same folders under {@code frontend/}. Each prefix is
 * confined to its own folder, so the public area can never reach the admin pages.
 */
final class ManejadorPublico implements HttpHandler {

    private static final List<String> CARPETAS = List.of("css", "js", "img");
    /** Front office pages: exact path to file under {@code templates/frontoffice}. */
    private static final Map<String, String> PAGINAS = Map.of(
            "/", "index.html",
            "/marca", "marca.html",
            "/catalogo", "catalogo.html");

    private final Path directorioFrontend;

    ManejadorPublico(Path directorioFrontend) {
        this.directorioFrontend = directorioFrontend;
    }

    @Override
    public void handle(HttpExchange intercambio) throws IOException {
        try (intercambio) {
            if (!ArchivosEstaticos.esMetodoDeLectura(intercambio)) {
                Respuestas.metodoNoPermitido(intercambio, ArchivosEstaticos.METODOS_PERMITIDOS);
                return;
            }
            String ruta = intercambio.getRequestURI().getPath();
            String pagina = PAGINAS.get(ruta);
            if (pagina != null) {
                ArchivosEstaticos.servir(intercambio,
                        directorioFrontend.resolve("templates").resolve("frontoffice"), pagina);
                return;
            }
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
