package web;

import web.ServicioAutenticacion;
import com.sun.net.httpserver.Filter;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.util.Set;

/**
 * Guardia del área de administración (Issue #3, RN19): ninguna operación del Backoffice sin una
 * sesión válida. Se registra con {@link ServidorWeb#agregarFiltroAdmin}.
 *
 * <p>Solo la página de login, el endpoint de login y el endpoint de logout son accesibles sin
 * sesión. Cualquier otra petición sin sesión válida se rechaza: las páginas bajo {@code /admin} se
 * redirigen (302) a {@code /admin/login} y las llamadas bajo {@code /api/admin} reciben 401 en
 * JSON. Las rutas se comparan exactas, así todo lo desconocido se rechaza por defecto.
 *
 * <p>[Herencia] extiende la clase abstracta {@link Filter} del JDK. [Polimorfismo] sobrescribe
 * {@link #doFilter(HttpExchange, Filter.Chain)} y {@link #description()}.
 *
 * <p>[Patrón de diseño: Chain of Responsibility] el {@code HttpServer} pasa cada petición por la
 * cadena de filtros de su contexto antes de llegar al manejador; este filtro decide si continúa la
 * cadena ({@code cadena.doFilter}) o corta y responde él mismo.
 *
 * <p>[Seguridad] [Patrón de diseño: Inyección de dependencias] recibe el
 * {@link ServicioAutenticacion} por constructor.
 */
public final class FiltroSesion extends Filter {

    /** Atributo de la petición con el nombre de usuario de la sesión, para los manejadores de admin. */
    static final String ATRIBUTO_USUARIO = "ada.usuario";

    /** Página de login (accesible sin sesión). */
    private static final String PAGINA_LOGIN = "/admin/login";
    /** Rutas exactas que no requieren sesión. */
    private static final Set<String> RUTAS_LIBRES = Set.of(
            PAGINA_LOGIN, ManejadorApiAdmin.RUTA_LOGIN, ManejadorApiAdmin.RUTA_LOGOUT);

    /** Servicio que valida los tokens de sesión. */
    private final ServicioAutenticacion autenticacion;

    /**
     * Crea el filtro.
     *
     * @param autenticacion servicio que resuelve el usuario de un token de sesión
     */
    public FiltroSesion(ServicioAutenticacion autenticacion) {
        this.autenticacion = autenticacion;
    }

    /**
     * Deja pasar la petición si la ruta es libre o la sesión es válida; si no, responde 401 (API)
     * o redirige al login (páginas).
     *
     * @param intercambio petición y respuesta HTTP
     * @param cadena      resto de la cadena de filtros y el manejador final
     * @throws IOException si falla el envío de la respuesta
     */
    @Override
    public void doFilter(HttpExchange intercambio, Chain cadena) throws IOException {
        // Las respuestas de admin no deben quedar en la caché del navegador después del logout.
        intercambio.getResponseHeaders().set("Cache-Control", "no-store");
        String ruta = intercambio.getRequestURI().getPath();
        if (ruta != null && RUTAS_LIBRES.contains(ruta)) {
            cadena.doFilter(intercambio);
            return;
        }
        // Cookie -> token -> usuario de la sesión (renovándola); vacío si cualquier paso falla.
        String usuario = CookieSesion.leer(intercambio)
                .flatMap(autenticacion::usuarioDeSesion)
                .orElse(null);
        if (usuario != null) {
            // Sesión válida: se deja el usuario en la petición y sigue la cadena hasta el manejador.
            intercambio.setAttribute(ATRIBUTO_USUARIO, usuario);
            cadena.doFilter(intercambio);
            return;
        }
        // Sin sesión: se corta la cadena y se responde aquí mismo.
        try (intercambio) {
            if (ruta != null && ruta.startsWith("/api/")) {
                Respuestas.noAutorizado(intercambio);
            } else {
                intercambio.getResponseHeaders().set("Location", PAGINA_LOGIN);
                Respuestas.enviar(intercambio, 302, Respuestas.TIPO_TEXTO, new byte[0]);
            }
        }
    }

    /**
     * Descripción del filtro que informa el {@code HttpServer}.
     *
     * @return texto descriptivo
     */
    @Override
    public String description() {
        return "Requires a valid admin session (cookie " + CookieSesion.NOMBRE + ")";
    }
}
