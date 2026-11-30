package com.ada.persistencia;

import java.util.Optional;

/**
 * The web image of a stock unit ({@code imagen_unidad}, D27, S7): one image per unit, the row
 * with {@code orden} 1, used only by the front office. The image file itself lives under
 * {@code frontend/img/vehiculos/}; this table keeps its public path.
 */
public interface RepositorioImagenesUnidad {

    /** Public path of the unit's web image ({@code /img/vehiculos/<uuid>.<ext>}), or empty. */
    Optional<String> buscarImagenWeb(long unidadId);

    /**
     * Sets the unit's web image: replaces the path of its {@code orden} 1 row, or inserts that row
     * when it has none. The previous file is not deleted.
     */
    void guardarImagenWeb(long unidadId, String ruta);
}
