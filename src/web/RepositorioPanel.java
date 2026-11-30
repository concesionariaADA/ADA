package web;

import java.sql.SQLException;

/**
 * Lee los contadores del panel de inicio de {@code /admin}.
 *
 * <p>[Interfaz] funcional ({@code @FunctionalInterface}: un solo método abstracto), por eso las
 * pruebas pueden pasar una lambda en lugar de la base real. La implementación real es
 * {@link RepositorioPanelJdbc}.
 */
@FunctionalInterface
public interface RepositorioPanel {

    /**
     * Devuelve los contadores actuales; es de solo lectura, nunca modifica datos.
     *
     * @return el resumen del panel
     * @throws SQLException si falla la consulta a la base
     */
    ResumenPanel obtenerResumen() throws SQLException;
}
