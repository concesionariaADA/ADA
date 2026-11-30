package catalogo;

import java.sql.SQLException;
import java.util.List;

/**
 * Lee el catálogo local (marcas, tipos de vehículo y modelos) para los módulos de
 * {@code /admin}. Todos los métodos son de solo lectura: nunca modifican datos.
 *
 * <p>[Interfaz] la implementa {@link RepositorioCatalogoJdbc}. [Patrón de diseño: Repository/DAO]
 * aísla el SQL del resto de la aplicación.
 */
public interface RepositorioCatalogo {

    /**
     * Lista todas las marcas con sus tipos de vehículo, ordenadas por nombre.
     *
     * @return las marcas, incluidas las deshabilitadas y las dadas de baja
     * @throws SQLException si falla la consulta a la base
     */
    List<Marca> listarMarcas() throws SQLException;

    /**
     * Lista los tipos de vehículo con sus cantidades de marcas y modelos, ordenados por id.
     *
     * @return los tipos de vehículo
     * @throws SQLException si falla la consulta a la base
     */
    List<TipoVehiculo> listarTiposVehiculo() throws SQLException;

    /**
     * Lista todos los modelos con su marca y tipo, ordenados por marca, nombre de modelo y tipo.
     *
     * @return los modelos, incluidos los dados de baja
     * @throws SQLException si falla la consulta a la base
     */
    List<Modelo> listarModelos() throws SQLException;
}
