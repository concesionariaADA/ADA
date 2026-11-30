package com.ada.dominio;

/** Motorcycle style (decision D11, reduced list). Stored in {@code motocicleta.categoria_uso}. */
public enum EstiloMotocicleta implements Descriptible {

    CALLE("Calle"),
    DEPORTIVA("Deportiva"),
    SCOOTER("Scooter");

    private final String descripcion;

    EstiloMotocicleta(String descripcion) {
        this.descripcion = descripcion;
    }

    @Override
    public String getDescripcion() {
        return descripcion;
    }
}
