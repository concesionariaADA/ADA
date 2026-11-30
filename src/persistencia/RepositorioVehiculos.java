package persistencia;

import modelo.Vehiculo;

import java.util.List;
import java.util.Optional;

/**
 * Repositorio del stock: las operaciones genéricas para vehículos más las consultas propias del
 * stock.
 *
 * <p>[Interfaz] [Herencia] extiende {@link RepositorioGenerico}; [Genéricos] fija sus parámetros
 * de tipo en {@code <Vehiculo, Long>}: la entidad es {@link Vehiculo} y su id un {@link Long}
 * ([Wrapper] de {@code long}, puede ser {@code null} mientras el vehículo no se guardó).
 *
 * <p>[Polimorfismo] trabaja con {@link Vehiculo}, la superclase abstracta: los métodos devuelven
 * automóviles, camionetas o motocicletas según el tipo real de cada fila.
 */
public interface RepositorioVehiculos extends RepositorioGenerico<Vehiculo, Long> {

    /**
     * Busca los vehículos activos cuyo nombre de marca contiene el texto, sin distinguir
     * mayúsculas de minúsculas.
     *
     * @param texto parte del nombre de la marca
     * @return vehículos encontrados (lista vacía si no hay)
     */
    List<Vehiculo> buscarPorMarca(String texto);

    /**
     * Busca el vehículo activo con el número de serie (VIN o número de cuadro), sin distinguir
     * mayúsculas y sin tener en cuenta los espacios alrededor; coincidencia exacta, sin
     * comodines.
     *
     * @param numeroSerie número de serie a buscar
     * @return el vehículo, o vacío si no existe o fue dado de baja
     */
    Optional<Vehiculo> buscarPorNumeroSerie(String numeroSerie);

    /**
     * Indica si algún vehículo, incluso uno dado de baja, ya usa el número de serie (RN01), sin
     * distinguir mayúsculas.
     *
     * @param numeroSerie número de serie a comprobar
     * @param excluirId   id a ignorar (el vehículo que se está modificando), o {@code null}
     * @return {@code true} si el número de serie ya está en uso
     */
    boolean existeNumeroSerie(String numeroSerie, Long excluirId);
}
