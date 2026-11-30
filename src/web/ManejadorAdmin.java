package web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.nio.file.Path;
import java.util.regex.Pattern;

/**
 * Páginas de administración: {@code /admin} sirve {@code templates/admin/index.html} y
 * {@code /admin/<nombre>} sirve {@code templates/admin/<nombre>.html}. Solo se aceptan nombres
 * simples (letras, dígitos, {@code -} y {@code _}).
 *
 * <p>Este manejador no controla sesiones: la autenticación se agrega como filtro sobre su contexto
 * (ver {@link ServidorWeb#agregarFiltroAdmin}).
 *
 * <p>[Capa de presentación: web] [Polimorfismo] implementa {@link HttpHandler}.
 *
 * <p>[Seguridad] la expresión regular {@link #NOMBRE_PAGINA} impide nombres con {@code /} o
 * {@code ..}, así no se puede salir de la carpeta {@code templates/admin} (path traversal).
 */
final class ManejadorAdmin implements HttpHandler {

    /** Prefijo de las rutas de páginas de admin. */
    private static final String PREFIJO = "/admin/";
    /** Nombres de página válidos: letras, dígitos, guion y guion bajo. */
    private static final Pattern NOMBRE_PAGINA = Pattern.compile("[A-Za-z0-9_-]+");

    /** Carpeta {@code templates/admin} dentro del frontend. */
    private final Path carpetaAdmin;

    /**
     * Crea el manejador.
     *
     * @param directorioFrontend carpeta raíz {@code frontend/}
     */
    ManejadorAdmin(Path directorioFrontend) {
        this.carpetaAdmin = directorioFrontend.resolve("templates").resolve("admin");
    }

    /**
     * Resuelve la ruta a un archivo HTML de admin y lo sirve; responde 404 si no corresponde a una
     * página válida y 405 si el método no es GET ni HEAD.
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
            // Ruteo: "/admin" y "/admin/" van al índice; "/admin/<nombre>" a su página.
            String ruta = intercambio.getRequestURI().getPath();
            String nombre;
            if ("/admin".equals(ruta) || PREFIJO.equals(ruta)) {
                nombre = "index";
            } else if (ruta.startsWith(PREFIJO)) {
                nombre = ruta.substring(PREFIJO.length());
            } else {
                // p. ej. "/administrar": el JDK asocia los contextos por simple prefijo.
                Respuestas.noEncontrado(intercambio);
                return;
            }
            if (!NOMBRE_PAGINA.matcher(nombre).matches()) {
                Respuestas.noEncontrado(intercambio);
                return;
            }
            ArchivosEstaticos.servir(intercambio, carpetaAdmin, nombre + ".html");
        }
    }
}
