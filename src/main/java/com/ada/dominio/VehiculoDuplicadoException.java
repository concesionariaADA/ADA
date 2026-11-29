package com.ada.dominio;

/** Another vehicle already has the serial number (RN01). */
public class VehiculoDuplicadoException extends ExcepcionNegocio {

    private static final long serialVersionUID = 1L;

    private final String numeroSerie;

    public VehiculoDuplicadoException(String numeroSerie) {
        super("Ya existe un vehículo con número de serie " + numeroSerie + ".");
        this.numeroSerie = numeroSerie;
    }

    public String getNumeroSerie() {
        return numeroSerie;
    }
}
