package persistencia;

import modelo.TipoVehiculo;

import java.util.List;

/**
 * Catálogo de marcas y modelos con los que se puede dar de alta un vehículo.
 *
 * <p>[Interfaz] define el contrato que usa la capa de negocio ({@code ServicioStock}) sin
 * depender de cómo se guardan los datos; la implementación real es
 * {@link CatalogoVehiculosJdbc}.
 *
 * <p>[Colecciones] las búsquedas devuelven {@link List} de {@link ElementoCatalogo}.
 */
public interface CatalogoVehiculos {

    /**
     * Busca las marcas activas que se ofrecen en el tipo de vehículo y cuyo nombre contiene el
     * texto, sin distinguir mayúsculas de minúsculas, ordenadas por nombre.
     *
     * @param tipo  tipo de vehículo (automóvil, camioneta o motocicleta)
     * @param texto parte del nombre de la marca a buscar; vacío o {@code null} trae todas
     * @return marcas encontradas (lista vacía si no hay ninguna)
     */
    List<ElementoCatalogo> buscarMarcas(TipoVehiculo tipo, String texto);

    /**
     * Lista los modelos activos de la marca para el tipo de vehículo, ordenados por nombre.
     *
     * @param marcaId id de la marca
     * @param tipo    tipo de vehículo
     * @return modelos de la marca (lista vacía si no tiene)
     */
    List<ElementoCatalogo> listarModelos(int marcaId, TipoVehiculo tipo);

    /**
     * Agrega un modelo nuevo a la marca en el tipo de vehículo; la marca debe ofrecerse en ese
     * tipo (RN03 c).
     *
     * @param marcaId id de la marca
     * @param tipo    tipo de vehículo del modelo
     * @param nombre  nombre del modelo
     * @return id del modelo creado
     */
    int crearModelo(int marcaId, TipoVehiculo tipo, String nombre);
}
