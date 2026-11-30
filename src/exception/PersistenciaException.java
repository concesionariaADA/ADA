// Paquete de las excepciones propias de la concesionaria.
package exception;

/**
 * Falla inesperada de la base de datos (conexión, error de SQL). Es no verificada
 * (unchecked): quien llama no puede corregirla.
 *
 * <p>[Excepción propia] [Herencia] extiende {@link RuntimeException}, por eso el compilador no
 * obliga a declararla con {@code throws}. Envuelve la causa original (por ejemplo una
 * {@link java.sql.SQLException}) para no perder el detalle técnico.
 */
// [Herencia] hereda de RuntimeException (excepción no verificada).
public class PersistenciaException extends RuntimeException {

    // Versión de serialización de la excepción.
    private static final long serialVersionUID = 1L;

    /**
     * Crea la excepción con un mensaje y la causa original.
     *
     * @param mensaje descripción de la falla
     * @param causa excepción original que causó la falla
     */
    // Constructor: recibe un mensaje y la excepción original que causó la falla.
    public PersistenciaException(String mensaje, Throwable causa) {
        // [Herencia] delega en RuntimeException, que guarda mensaje y causa (getCause()).
        super(mensaje, causa);
    }
}
