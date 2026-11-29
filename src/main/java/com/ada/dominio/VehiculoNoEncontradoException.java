package com.ada.dominio;

/** No active vehicle has the requested id or serial number. */
public class VehiculoNoEncontradoException extends ExcepcionNegocio {

    private static final long serialVersionUID = 1L;

    private final Long id;
    private final String numeroSerie;

    /** No active vehicle has the internal id. */
    public VehiculoNoEncontradoException(Long id) {
        super("No existe un vehículo con id " + id + ".");
        this.id = id;
        this.numeroSerie = null;
    }

    /** No active vehicle has the serial number (VIN or frame number) the user typed. */
    public VehiculoNoEncontradoException(String numeroSerie) {
        super("No existe un vehículo con número de serie " + numeroSerie + ".");
        this.id = null;
        this.numeroSerie = numeroSerie;
    }

    /** Requested id, or null when the search was by serial number. */
    public Long getId() {
        return id;
    }

    /** Requested serial number, or null when the search was by id. */
    public String getNumeroSerie() {
        return numeroSerie;
    }
}
