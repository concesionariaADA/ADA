package com.ada.dominio;

/** Pickup cab (decision D11, reduced list). Stored in {@code camioneta.cabina}. */
public enum TipoCabina implements Descriptible {

    SIMPLE("Simple"),
    DOBLE("Doble");

    private final String descripcion;

    TipoCabina(String descripcion) {
        this.descripcion = descripcion;
    }

    @Override
    public String getDescripcion() {
        return descripcion;
    }
}
