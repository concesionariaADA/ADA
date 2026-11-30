package persistencia;

import exception.PersistenciaException;

import java.util.List;
import java.util.Optional;

/**
 * Repositorio genérico: las operaciones básicas (alta/modificación, búsqueda por id, listado y
 * baja) que necesita cualquier entidad. Los repositorios concretos lo extienden y agregan sus
 * propias consultas (por ejemplo {@link RepositorioVehiculos}).
 *
 * <p>[Interfaz] [Genéricos] está parametrizada por el tipo de la entidad {@code T} y el tipo de
 * su id {@code ID}; así el mismo contrato sirve para vehículos ({@code <Vehiculo, Long>}) o para
 * cualquier otra entidad, y el compilador controla los tipos sin necesidad de casteos.
 *
 * <p>[Patrón de diseño: Repository/DAO] separa la lógica de negocio del acceso a los datos.
 *
 * <p>[Colecciones] devuelve {@link List}; [Wrapper/Optional] {@link Optional} representa "puede
 * no existir" sin usar {@code null}.
 *
 * <p>[Excepciones] los fallos de la base de datos se informan con la excepción propia no
 * verificada {@link PersistenciaException}.
 *
 * @param <T>  tipo de la entidad
 * @param <ID> tipo del id de la entidad
 */
public interface RepositorioGenerico<T, ID> {

    /**
     * Inserta la entidad cuando todavía no tiene id; si ya lo tiene, la actualiza.
     *
     * @param entidad entidad a guardar
     * @return la misma entidad, con su id asignado después de un alta
     */
    T guardar(T entidad);

    /**
     * Busca la entidad activa con ese id.
     *
     * @param id id de la entidad
     * @return la entidad, o vacío si no existe o fue dada de baja
     */
    Optional<T> buscarPorId(ID id);

    /**
     * Devuelve todas las entidades activas.
     *
     * @return entidades activas (lista vacía si no hay)
     */
    List<T> listarTodos();

    /**
     * Da de baja la entidad (baja lógica, RN24: la fila queda marcada, no se borra).
     *
     * @param id id de la entidad
     * @return si existía una entidad activa con ese id
     */
    boolean eliminar(ID id);
}
