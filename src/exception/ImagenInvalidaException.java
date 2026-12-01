// Paquete de las excepciones propias de la concesionaria.
package exception;

/**
 * Una imagen subida que no se puede guardar (vacía, formato no soportado o demasiado grande),
 * con el código HTTP con el que hay que responder y un mensaje para el administrador.
 *
 * <p>[Excepción propia] [Herencia] extiende directamente {@link Exception} (excepción
 * verificada) y no forma parte de la jerarquía de {@link ExcepcionNegocio}. Es {@code final}:
 * no admite subclases.
 */
// [Herencia] hereda de Exception; final impide que otra clase la extienda.
public final class ImagenInvalidaException extends Exception {

    // Versión de serialización de la excepción.
    private static final long serialVersionUID = 1L;

    /** Código de estado HTTP con el que hay que responder. */
    // Código de estado HTTP que se devolverá al cliente.
    private final int codigo;

    /**
     * Crea la excepción con el código HTTP de la respuesta y el mensaje.
     *
     * @param codigo código de estado HTTP con el que hay que responder
     * @param mensaje mensaje para el administrador
     */
    // Constructor: recibe el código HTTP y el mensaje.
    public ImagenInvalidaException(int codigo, String mensaje) {
        // [Herencia] pasa el mensaje al constructor de Exception.
        super(mensaje);
        // Guarda el código HTTP.
        this.codigo = codigo;
    }

    /**
     * Código HTTP: 400 vacía, 413 demasiado grande, 415 formato no soportado.
     *
     * @return código de estado HTTP
     */
    public int getCodigo() {
        // Devuelve el código HTTP guardado.
        return codigo;
    }
}
