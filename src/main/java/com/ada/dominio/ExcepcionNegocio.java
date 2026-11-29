package com.ada.dominio;

/**
 * Base of the dealership's own checked exceptions: a business rule was not met. The
 * message is written for the user, so the console and the web can show it as is.
 */
public class ExcepcionNegocio extends Exception {

    private static final long serialVersionUID = 1L;

    public ExcepcionNegocio(String mensaje) {
        super(mensaje);
    }
}
