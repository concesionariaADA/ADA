package com.ada.servidor;

/**
 * An uploaded image that cannot be stored (empty, unsupported format or too large), with the
 * HTTP status to answer and a message for the administrator.
 */
final class ImagenInvalidaException extends Exception {

    private static final long serialVersionUID = 1L;

    private final int codigo;

    ImagenInvalidaException(int codigo, String mensaje) {
        super(mensaje);
        this.codigo = codigo;
    }

    /** HTTP status: 400 empty, 413 too large, 415 unsupported format. */
    int getCodigo() {
        return codigo;
    }
}
