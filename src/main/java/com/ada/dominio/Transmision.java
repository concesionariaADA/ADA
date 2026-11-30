package com.ada.dominio;

/** Transmission of any vehicle (RN10). */
public enum Transmision implements Descriptible {

    AUTOMATICA("Automática"),
    MECANICA("Mecánica");

    private final String descripcion;

    Transmision(String descripcion) {
        this.descripcion = descripcion;
    }

    @Override
    public String getDescripcion() {
        return descripcion;
    }
}
