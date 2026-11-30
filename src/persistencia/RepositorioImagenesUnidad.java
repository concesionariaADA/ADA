package persistencia;

import java.util.Optional;

/**
 * La imagen web de una unidad del stock (tabla {@code imagen_unidad}, D27, S7): una imagen por
 * unidad, la fila con {@code orden} 1, que usa solo el frontoffice. El archivo de la imagen se
 * guarda en {@code frontend/img/vehiculos/}; esta tabla guarda su ruta pública.
 *
 * <p>[Interfaz] contrato de acceso a datos; la implementación es
 * {@link RepositorioImagenesUnidadJdbc}.
 */
public interface RepositorioImagenesUnidad {

    /**
     * Busca la ruta pública de la imagen web de la unidad.
     *
     * @param unidadId id de la unidad
     * @return la ruta ({@code /img/vehiculos/<uuid>.<ext>}), o vacío si no tiene imagen
     */
    Optional<String> buscarImagenWeb(long unidadId);

    /**
     * Define la imagen web de la unidad: reemplaza la ruta de su fila con {@code orden} 1, o
     * inserta esa fila cuando no la tiene. El archivo anterior no se borra.
     *
     * @param unidadId id de la unidad
     * @param ruta     ruta pública de la nueva imagen
     */
    void guardarImagenWeb(long unidadId, String ruta);
}
