package com.ada.persistencia;

import java.util.Objects;

/** A brand or model offered to choose from: its id and name. */
public final class ElementoCatalogo {

    private final int id;
    private final String nombre;

    public ElementoCatalogo(int id, String nombre) {
        this.id = id;
        this.nombre = nombre;
    }

    public int getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    @Override
    public boolean equals(Object otro) {
        if (this == otro) {
            return true;
        }
        if (!(otro instanceof ElementoCatalogo elemento)) {
            return false;
        }
        return id == elemento.id && Objects.equals(nombre, elemento.nombre);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, nombre);
    }

    @Override
    public String toString() {
        return nombre;
    }
}
