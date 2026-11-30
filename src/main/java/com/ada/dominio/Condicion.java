package com.ada.dominio;

/** Condition of a unit (RN02, RN17): new units have 0 km, used units more than 0 km. Stored in {@code unidad.condicion}. */
public enum Condicion implements Descriptible {

    NUEVA("Nueva"),
    USADA("Usada");

    private final String descripcion;

    Condicion(String descripcion) {
        this.descripcion = descripcion;
    }

    @Override
    public String getDescripcion() {
        return descripcion;
    }
}
