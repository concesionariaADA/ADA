package com.ada.dominio;

/** A vehicle value breaks a rule; {@link #getCampo()} names the offending attribute. */
public class DatoInvalidoException extends ExcepcionNegocio {

    private static final long serialVersionUID = 1L;

    private final String campo;

    public DatoInvalidoException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    /** Name of the attribute that failed, e.g. "precio". */
    public String getCampo() {
        return campo;
    }
}
