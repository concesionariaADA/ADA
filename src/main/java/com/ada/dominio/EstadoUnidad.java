package com.ada.dominio;

/** Commercial state of a unit (RN02). Stored in {@code unidad.estado}. */
public enum EstadoUnidad implements Descriptible {

    DISPONIBLE("Disponible"),
    RESERVADA("Reservada"),
    VENDIDA("Vendida"),
    FUERA_DE_EXHIBICION("Fuera de exhibición");

    private final String descripcion;

    EstadoUnidad(String descripcion) {
        this.descripcion = descripcion;
    }

    @Override
    public String getDescripcion() {
        return descripcion;
    }
}
