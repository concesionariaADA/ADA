package com.ada.dominio;

/** Car body style (decision D11, reduced list). Stored in {@code automovil.carroceria}. */
public enum TipoCarroceria implements Descriptible {

    SEDAN("Sedán"),
    HATCHBACK("Hatchback"),
    COUPE("Coupé");

    private final String descripcion;

    TipoCarroceria(String descripcion) {
        this.descripcion = descripcion;
    }

    @Override
    public String getDescripcion() {
        return descripcion;
    }
}
