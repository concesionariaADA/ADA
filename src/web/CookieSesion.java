package web;

import com.sun.net.httpserver.HttpExchange;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Lee y escribe la cookie de sesión de admin {@value #NOMBRE}.
 *
 * <p>[Seguridad] la cookie se marca {@code HttpOnly} (JavaScript no puede leerla) y
 * {@code SameSite=Strict} (el navegador no la envía en peticiones desde otros sitios, lo que
 * protege contra CSRF). Un valor que no tiene el formato de un token se descarta sin buscarlo.
 *
 * <p>Clase utilitaria: solo métodos estáticos y constructor privado.
 */
final class CookieSesion {

    /** Nombre de la cookie de sesión. */
    static final String NOMBRE = "ADA_SESION";

    /** Los tokens de sesión son 32 bytes aleatorios en base64url sin relleno: 43 caracteres. */
    private static final Pattern FORMATO_TOKEN = Pattern.compile("[A-Za-z0-9_-]{43}");
    /** Atributos de la cookie: válida en todo el sitio, inaccesible desde JavaScript y solo del mismo sitio. */
    private static final String ATRIBUTOS = "; Path=/; HttpOnly; SameSite=Strict";

    /** Impide crear instancias. */
    private CookieSesion() {
    }

    /**
     * Devuelve el token que envió el navegador, o vacío cuando falta la cookie o su valor ni
     * siquiera tiene forma de token (esos valores nunca se buscan).
     *
     * @param intercambio petición HTTP
     * @return el token, o {@link Optional#empty()}
     */
    static Optional<String> leer(HttpExchange intercambio) {
        List<String> cabeceras = intercambio.getRequestHeaders().get("Cookie");
        if (cabeceras == null) {
            return Optional.empty();
        }
        // Cabecera "Cookie: a=1; ADA_SESION=xyz": se separa por ";" y luego por el primer "=".
        for (String cabecera : cabeceras) {
            for (String par : cabecera.split(";")) {
                int igual = par.indexOf('=');
                if (igual > 0 && NOMBRE.equals(par.substring(0, igual).trim())) {
                    String valor = par.substring(igual + 1).trim();
                    return FORMATO_TOKEN.matcher(valor).matches() ? Optional.of(valor) : Optional.empty();
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Escribe la cookie de sesión: no se puede leer desde JavaScript y nunca se envía entre sitios.
     *
     * @param intercambio respuesta HTTP
     * @param token       token de la sesión recién creada
     */
    static void escribir(HttpExchange intercambio, String token) {
        intercambio.getResponseHeaders().set("Set-Cookie", NOMBRE + "=" + token + ATRIBUTOS);
    }

    /**
     * Le indica al navegador que borre la cookie de sesión ({@code Max-Age=0}).
     *
     * @param intercambio respuesta HTTP
     */
    static void borrar(HttpExchange intercambio) {
        intercambio.getResponseHeaders().set("Set-Cookie", NOMBRE + "=; Path=/; Max-Age=0; HttpOnly; SameSite=Strict");
    }
}
