package web;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sesiones de admin guardadas en la memoria del servidor (se pierden al reiniciar).
 *
 * <p>Cada sesión se identifica con un token de 32 bytes de {@link SecureRandom} codificado en
 * base64url sin relleno. Una sesión vence tras {@link #INACTIVIDAD_MAXIMA} sin uso; cada búsqueda
 * exitosa la renueva (vencimiento deslizante). Las sesiones vencidas se eliminan cuando se las
 * busca y cada vez que se crea una sesión nueva.
 *
 * <p>[Seguridad] el token es imposible de adivinar (256 bits aleatorios).
 *
 * <p>[Colecciones] usa un {@link ConcurrentHashMap} porque el {@code HttpServer} atiende
 * peticiones en varios hilos a la vez; sus operaciones atómicas ({@code putIfAbsent},
 * {@code computeIfPresent}) evitan condiciones de carrera.
 *
 * <p>[Patrón de diseño: Inyección de dependencias] recibe el {@link Clock} por constructor: las
 * pruebas pasan un reloj ajustable para simular el paso del tiempo.
 */
public final class AlmacenSesiones {

    /** Tiempo de inactividad después del cual una sesión deja de ser válida. */
    public static final Duration INACTIVIDAD_MAXIMA = Duration.ofMinutes(30);

    /** Largo del token, en bytes aleatorios. */
    private static final int BYTES_TOKEN = 32;
    /** Generador aleatorio criptográficamente seguro. */
    private static final SecureRandom ALEATORIO = new SecureRandom();
    /** Codificador base64 apto para URL y cookies, sin el relleno {@code =}. */
    private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();

    /**
     * Una sesión abierta.
     *
     * <p>[Record] inmutable: renovar una sesión crea un registro nuevo con otro {@code ultimoUso}.
     *
     * @param usuario   nombre de usuario de la sesión
     * @param ultimoUso último momento en que se usó
     */
    private record Sesion(String usuario, Instant ultimoUso) {
    }

    /** Sesiones abiertas por token. */
    private final Map<String, Sesion> sesiones = new ConcurrentHashMap<>();
    /** Fuente de la hora actual. */
    private final Clock reloj;

    /**
     * Crea el almacén.
     *
     * @param reloj fuente de la hora; las pruebas pasan un reloj ajustable
     */
    public AlmacenSesiones(Clock reloj) {
        this.reloj = reloj;
    }

    /**
     * Abre una sesión para {@code usuario} y devuelve su token.
     *
     * @param usuario nombre de usuario autenticado
     * @return el token de la nueva sesión
     */
    public String crear(String usuario) {
        Instant ahora = reloj.instant();
        // Limpieza: antes de agregar se eliminan las sesiones vencidas.
        sesiones.values().removeIf(sesion -> vencida(sesion, ahora));
        // putIfAbsent garantiza no pisar otra sesión si se repitiera un token (prácticamente imposible).
        while (true) {
            byte[] bytes = new byte[BYTES_TOKEN];
            ALEATORIO.nextBytes(bytes);
            String token = BASE64_URL.encodeToString(bytes);
            if (sesiones.putIfAbsent(token, new Sesion(usuario, ahora)) == null) {
                return token;
            }
        }
    }

    /**
     * Devuelve el usuario de una sesión vigente y la renueva; una sesión vencida se elimina y da
     * vacío, al igual que un token desconocido o null.
     *
     * @param token token de la sesión
     * @return el nombre de usuario, o {@link Optional#empty()}
     */
    public Optional<String> usuarioDe(String token) {
        if (token == null || token.isEmpty()) {
            return Optional.empty();
        }
        Instant ahora = reloj.instant();
        // computeIfPresent es atómico: devolver null elimina la entrada vencida; si no, se reemplaza
        // por una sesión renovada con la hora actual.
        Sesion vigente = sesiones.computeIfPresent(token,
                (clave, sesion) -> vencida(sesion, ahora) ? null : new Sesion(sesion.usuario(), ahora));
        return vigente == null ? Optional.empty() : Optional.of(vigente.usuario());
    }

    /**
     * Cierra la sesión; no hace nada con un token desconocido o null.
     *
     * @param token token de la sesión
     */
    public void invalidar(String token) {
        if (token != null) {
            sesiones.remove(token);
        }
    }

    /**
     * Indica si una sesión venció.
     *
     * @param sesion sesión a evaluar
     * @param ahora  hora actual
     * @return true cuando pasó {@link #INACTIVIDAD_MAXIMA} o más desde su último uso
     */
    private static boolean vencida(Sesion sesion, Instant ahora) {
        return !ahora.isBefore(sesion.ultimoUso().plus(INACTIVIDAD_MAXIMA));
    }
}
