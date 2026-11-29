package com.ada.dominio;

/**
 * Domain constant with a human-readable label, used by the console menu to show the
 * options of any enum the same way.
 */
public interface Descriptible {

    /** Label shown to the user, e.g. "Sedán" for {@code TipoCarroceria.SEDAN}. */
    String getDescripcion();
}
