package com.ada.catalogo;

import java.util.List;
import java.util.Optional;

/**
 * Read-only queries of the public front office (S2, S6, L6). Nothing here needs a session, so the
 * results never include disabled or baja brands, units that are not DISPONIBLE, units that are
 * baja, or any internal unit id.
 */
public interface CatalogoPublico {

    /** Enabled brands (habilitada, not baja, with logo), ordered by name. */
    List<MarcaPublica> listarMarcasHabilitadas();

    /** The brand with the given id only when it is enabled, else empty. */
    Optional<MarcaPublica> buscarMarcaHabilitada(int id);

    /**
     * Units of an enabled brand with estado DISPONIBLE that are not baja, ordered by model and
     * year (newest first). Empty for an unknown or disabled brand.
     */
    List<VehiculoPublico> listarVehiculosDisponibles(int marcaId);

    /**
     * The full catalog (L6): units with estado DISPONIBLE that are not baja of every enabled
     * brand, ordered by brand, model and year (newest first).
     */
    List<VehiculoPublico> listarCatalogoDisponible();
}
