package com.ada.persistencia;

/** Unexpected database failure (connection, SQL error). Unchecked: the caller cannot fix it. */
public class PersistenciaException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public PersistenciaException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
