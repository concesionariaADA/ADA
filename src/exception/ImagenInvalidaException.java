package exception;

/**
 * An uploaded image that cannot be stored (empty, unsupported format or too large), with the
 * HTTP status to answer and a message for the administrator.
 */
public final class ImagenInvalidaException extends Exception {

    private static final long serialVersionUID = 1L;

    private final int codigo;

    public ImagenInvalidaException(int codigo, String mensaje) {
        super(mensaje);
        this.codigo = codigo;
    }

    /** HTTP status: 400 empty, 413 too large, 415 unsupported format. */
    public int getCodigo() {
        return codigo;
    }
}
