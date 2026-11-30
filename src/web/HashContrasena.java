package web;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Hash de contraseñas con {@code PBKDF2WithHmacSHA256} del JDK (sin bibliotecas, D03b).
 *
 * <p>Formato guardado: {@code pbkdf2_sha256$<iteraciones>$<salt base64>$<hash base64>}. Las
 * contraseñas nunca se guardan en texto plano (Issue #3). La verificación lee la cantidad de
 * iteraciones del valor guardado, así el costo puede subirse más adelante sin invalidar los hashes
 * viejos, y compara en tiempo constante. Un valor guardado mal formado nunca verifica y nunca lanza
 * excepción.
 *
 * <p>[Seguridad] PBKDF2 aplica la función HMAC-SHA256 cientos de miles de veces con una sal
 * aleatoria por contraseña: dos contraseñas iguales dan hashes distintos y probar contraseñas por
 * fuerza bruta resulta muy costoso.
 *
 * <p>Clase utilitaria: solo métodos estáticos y constructor privado.
 */
public final class HashContrasena {

    /** Iteraciones para los hashes nuevos (recomendación de OWASP para PBKDF2-HMAC-SHA256). */
    public static final int ITERACIONES = 310_000;

    /** Nombre del algoritmo en el JDK. */
    private static final String ALGORITMO = "PBKDF2WithHmacSHA256";
    /** Primer campo del formato guardado. */
    private static final String PREFIJO = "pbkdf2_sha256";
    /** Largo de la sal aleatoria, en bytes. */
    private static final int BYTES_SALT = 16;
    /** Largo del hash derivado, en bytes (256 bits). */
    private static final int BYTES_HASH = 32;
    /** Máximo aceptado al verificar, para que un valor corrupto no pueda trabar una petición. */
    private static final int ITERACIONES_MAXIMAS = 10_000_000;
    /** Generador aleatorio criptográficamente seguro para las sales. */
    private static final SecureRandom ALEATORIO = new SecureRandom();

    /** Impide crear instancias. */
    private HashContrasena() {
    }

    /**
     * Calcula el hash de {@code contrasena} con una sal aleatoria nueva. El arreglo no se modifica.
     *
     * @param contrasena contraseña en claro
     * @return el valor a guardar, en el formato {@code pbkdf2_sha256$...}
     * @throws IllegalArgumentException si la contraseña es null o vacía
     */
    public static String generar(char[] contrasena) {
        if (contrasena == null || contrasena.length == 0) {
            throw new IllegalArgumentException("The password must not be empty.");
        }
        byte[] salt = new byte[BYTES_SALT];
        ALEATORIO.nextBytes(salt);
        byte[] hash = derivar(contrasena, salt, ITERACIONES);
        Base64.Encoder base64 = Base64.getEncoder();
        return PREFIJO + "$" + ITERACIONES + "$" + base64.encodeToString(salt) + "$" + base64.encodeToString(hash);
    }

    /**
     * Es true solo cuando {@code contrasena} coincide con {@code almacenado}. Cualquier entrada mal
     * formada o faltante da false.
     *
     * @param contrasena contraseña ingresada
     * @param almacenado valor guardado en la base
     * @return true si la contraseña es correcta
     */
    public static boolean verificar(char[] contrasena, String almacenado) {
        if (contrasena == null || contrasena.length == 0 || almacenado == null) {
            return false;
        }
        // El límite -1 conserva los campos vacíos, así un valor como "a$$b" no pasa por válido.
        String[] partes = almacenado.split("\\$", -1);
        if (partes.length != 4 || !PREFIJO.equals(partes[0])) {
            return false;
        }
        try {
            int iteraciones = Integer.parseInt(partes[1]);
            byte[] salt = Base64.getDecoder().decode(partes[2]);
            byte[] esperado = Base64.getDecoder().decode(partes[3]);
            if (iteraciones < 1 || iteraciones > ITERACIONES_MAXIMAS
                    || salt.length == 0 || esperado.length != BYTES_HASH) {
                return false;
            }
            // MessageDigest.isEqual compara en tiempo constante: no filtra cuántos bytes coinciden.
            return MessageDigest.isEqual(esperado, derivar(contrasena, salt, iteraciones));
        } catch (IllegalArgumentException e) {
            // Número o base64 inválido (NumberFormatException es una IllegalArgumentException).
            return false;
        }
    }

    /**
     * Deriva el hash PBKDF2 de una contraseña.
     *
     * @param contrasena  contraseña en claro
     * @param salt        sal
     * @param iteraciones cantidad de iteraciones
     * @return los {@value #BYTES_HASH} bytes derivados
     * @throws IllegalStateException si el JDK no ofrece PBKDF2 (no debería ocurrir)
     */
    private static byte[] derivar(char[] contrasena, byte[] salt, int iteraciones) {
        PBEKeySpec especificacion = new PBEKeySpec(contrasena, salt, iteraciones, BYTES_HASH * 8);
        try {
            return SecretKeyFactory.getInstance(ALGORITMO).generateSecret(especificacion).getEncoded();
        } catch (GeneralSecurityException e) {
            // PBKDF2WithHmacSHA256 es obligatorio en todo entorno Java 8 o superior.
            throw new IllegalStateException("PBKDF2 is not available in this Java runtime.", e);
        } finally {
            // Borra la copia interna de la contraseña que guarda PBEKeySpec.
            especificacion.clearPassword();
        }
    }
}
