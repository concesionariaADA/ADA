package web;

import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

/**
 * Sirve archivos de una carpeta fija sin salir nunca de ella.
 *
 * <p>La ruta relativa viene de la URL ya decodificada, así que trucos codificados como
 * {@code %2e%2e} o {@code %2f} llegan aquí como {@code ..} o {@code /} comunes y se rechazan igual
 * que cualquier otro intento de recorrer directorios.
 *
 * <p>[Capa de presentación: web] clase utilitaria que usan {@link ManejadorPublico} y
 * {@link ManejadorAdmin}.
 *
 * <p>[Seguridad] defensa contra path traversal en tres capas: se valida el texto de la ruta
 * ({@link #esRutaRelativaSegura(String)}), se normaliza y se comprueba que siga dentro de la
 * carpeta, y se resuelven los enlaces simbólicos para que el archivo real también esté dentro.
 *
 * <p>[Colecciones] un {@link Map} inmutable asocia cada extensión con su tipo de contenido.
 */
final class ArchivosEstaticos {

    /** Métodos HTTP que aceptan los archivos estáticos. */
    static final String METODOS_PERMITIDOS = "GET, HEAD";

    /** Tipo de contenido por extensión de archivo (en minúsculas). */
    private static final Map<String, String> TIPOS = Map.ofEntries(
            Map.entry("html", "text/html; charset=utf-8"),
            Map.entry("css", "text/css; charset=utf-8"),
            Map.entry("js", "text/javascript; charset=utf-8"),
            Map.entry("svg", "image/svg+xml; charset=utf-8"),
            Map.entry("png", "image/png"),
            Map.entry("jpg", "image/jpeg"),
            Map.entry("jpeg", "image/jpeg"),
            Map.entry("ico", "image/x-icon"),
            // Formatos de los logos de marca y de las imágenes de vehículos subidos (AlmacenImagenes, S5).
            Map.entry("webp", "image/webp"),
            Map.entry("gif", "image/gif"),
            Map.entry("bmp", "image/bmp"),
            Map.entry("avif", "image/avif"));
    /** Tipo para una extensión desconocida: el navegador lo descarga en lugar de interpretarlo. */
    private static final String TIPO_POR_DEFECTO = "application/octet-stream";

    /** Impide crear instancias. */
    private ArchivosEstaticos() {
    }

    /**
     * Indica si el método es uno de los únicos que aceptan los archivos estáticos.
     *
     * @param intercambio petición HTTP
     * @return true para GET y HEAD
     */
    static boolean esMetodoDeLectura(HttpExchange intercambio) {
        String metodo = intercambio.getRequestMethod();
        return "GET".equals(metodo) || "HEAD".equals(metodo);
    }

    /**
     * Envía {@code carpeta/rutaRelativa}, o 404 cuando la ruta no es segura, sale de
     * {@code carpeta} o no corresponde a un archivo común.
     *
     * @param intercambio  petición y respuesta HTTP
     * @param carpeta      carpeta raíz permitida
     * @param rutaRelativa ruta pedida, relativa a {@code carpeta}
     * @throws IOException si falla la lectura del archivo o el envío
     */
    static void servir(HttpExchange intercambio, Path carpeta, String rutaRelativa) throws IOException {
        Path archivo = resolverDentro(carpeta, rutaRelativa);
        if (archivo == null) {
            Respuestas.noEncontrado(intercambio);
            return;
        }
        Respuestas.enviar(intercambio, 200, tipoDeContenido(archivo), Files.readAllBytes(archivo));
    }

    /**
     * Devuelve el archivo dentro de {@code carpeta}, o null cuando no es seguro o no existe.
     *
     * @param carpeta      carpeta raíz permitida
     * @param rutaRelativa ruta pedida
     * @return la ruta real del archivo, o null
     */
    static Path resolverDentro(Path carpeta, String rutaRelativa) {
        if (!esRutaRelativaSegura(rutaRelativa)) {
            return null;
        }
        try {
            // normalize() elimina "." y ".."; startsWith(base) confirma que no se salió de la carpeta.
            Path base = carpeta.toAbsolutePath().normalize();
            Path candidato = base.resolve(rutaRelativa).normalize();
            if (!candidato.startsWith(base) || !Files.isRegularFile(candidato)) {
                return null;
            }
            // También se siguen los enlaces: el archivo real debe quedar dentro de la carpeta real.
            Path real = candidato.toRealPath();
            return real.startsWith(base.toRealPath()) ? real : null;
        } catch (InvalidPathException | IOException e) {
            // Multi-catch: una ruta inválida o un error al resolverla se tratan igual que "no existe".
            return null;
        }
    }

    /**
     * Acepta solo rutas relativas simples: sin barras invertidas, letras de unidad, NUL, barra
     * inicial, segmentos vacíos, {@code .} ni {@code ..}.
     *
     * @param ruta ruta a validar
     * @return true si la ruta es segura
     */
    static boolean esRutaRelativaSegura(String ruta) {
        if (ruta == null || ruta.isEmpty() || ruta.startsWith("/")
                || ruta.indexOf('\\') >= 0 || ruta.indexOf(':') >= 0 || ruta.indexOf('\0') >= 0) {
            return false;
        }
        // El límite -1 conserva los segmentos vacíos finales (por ejemplo "css/").
        for (String segmento : ruta.split("/", -1)) {
            if (segmento.isEmpty() || ".".equals(segmento) || "..".equals(segmento)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Elige el {@code Content-Type} según la extensión del archivo.
     *
     * @param archivo archivo a enviar
     * @return el tipo de contenido, o {@value #TIPO_POR_DEFECTO} si la extensión es desconocida
     */
    static String tipoDeContenido(Path archivo) {
        String nombre = archivo.getFileName().toString();
        int punto = nombre.lastIndexOf('.');
        if (punto < 0) {
            return TIPO_POR_DEFECTO;
        }
        String extension = nombre.substring(punto + 1).toLowerCase(Locale.ROOT);
        return TIPOS.getOrDefault(extension, TIPO_POR_DEFECTO);
    }
}
