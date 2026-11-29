package com.ada.dominio;

/** No active vehicle has the requested id. */
public class VehiculoNoEncontradoException extends ExcepcionNegocio {

    private static final long serialVersionUID = 1L;

    private final Long id;

    public VehiculoNoEncontradoException(Long id) {
        super("No existe un vehículo con id " + id + ".");
        this.id = id;
    }

    public Long getId() {
        return id;
    }
}
