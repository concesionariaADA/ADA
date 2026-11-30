package catalogo;

import java.sql.SQLException;

/**
 * Permite elegir desde {@code /admin} qué marcas muestra el frontoffice (S3, S4, RN23, RN29). Una
 * marca se habilita de a una, siempre con su logo; deshabilitarla la oculta del frontoffice pero
 * conserva la marca y su logo en la base y nunca marca {@code baja}. Una marca dada de baja
 * ({@code baja}) nunca se modifica.
 *
 * <p>[Interfaz] la implementa {@link HabilitacionMarcasJdbc}; la usa {@link web.AbmMarcasAdmin}.
 */
public interface HabilitacionMarcas {

    /**
     * Habilita la marca con el logo indicado (puede estar ya habilitada: en ese caso se reemplaza
     * el logo).
     *
     * @param marcaId  id de la marca
     * @param logoRuta ruta pública del logo ya guardado
     * @return false cuando no existe una marca con ese id que no esté dada de baja
     * @throws SQLException si falla la actualización en la base
     */
    boolean habilitar(int marcaId, String logoRuta) throws SQLException;

    /**
     * Deshabilita la marca y conserva su logo.
     *
     * @param marcaId id de la marca
     * @return false cuando no existe una marca con ese id que no esté dada de baja
     * @throws SQLException si falla la actualización en la base
     */
    boolean deshabilitar(int marcaId) throws SQLException;

    /**
     * Reemplaza el logo de una marca habilitada.
     *
     * @param marcaId  id de la marca
     * @param logoRuta ruta pública del nuevo logo
     * @return false cuando no existe una marca habilitada con ese id que no esté dada de baja
     * @throws SQLException si falla la actualización en la base
     */
    boolean cambiarLogo(int marcaId, String logoRuta) throws SQLException;
}
