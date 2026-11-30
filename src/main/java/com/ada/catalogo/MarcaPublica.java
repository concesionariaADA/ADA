package com.ada.catalogo;

import java.util.Objects;

/**
 * A brand as the front office shows it (S2): only enabled brands that are not baja, always
 * with their logo. The id is the catalog id, already public through the admin lists.
 *
 * @param id     catalog id of the brand
 * @param nombre brand name
 * @param logo   server path of the logo, {@code /img/marcas/<uuid>.<ext>}
 */
public record MarcaPublica(int id, String nombre, String logo) {

    public MarcaPublica {
        Objects.requireNonNull(nombre);
        Objects.requireNonNull(logo);
    }
}
