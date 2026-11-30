package com.ada.catalogo;

import java.sql.SQLException;

/**
 * Chooses from {@code /admin} which brands the front office shows (S3, S4, RN23, RN29). A brand
 * is enabled one at a time, always with its logo; disabling hides it from the front office but
 * keeps the brand and its logo in the database and never sets {@code baja}. A brand that is
 * {@code baja} is never changed.
 */
public interface HabilitacionMarcas {

    /**
     * Enables the brand with the given logo (it may already be enabled: the logo is replaced).
     *
     * @return false when there is no brand with that id that is not {@code baja}
     */
    boolean habilitar(int marcaId, String logoRuta) throws SQLException;

    /**
     * Disables the brand and keeps its logo.
     *
     * @return false when there is no brand with that id that is not {@code baja}
     */
    boolean deshabilitar(int marcaId) throws SQLException;

    /**
     * Replaces the logo of an enabled brand.
     *
     * @return false when there is no enabled brand with that id that is not {@code baja}
     */
    boolean cambiarLogo(int marcaId, String logoRuta) throws SQLException;
}
