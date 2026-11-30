package persistencia;

import exception.PersistenciaException;

import java.util.List;
import java.util.Optional;

/**
 * Generic repository: the basic operations any entity needs, parameterized by the entity
 * type {@code T} and its id type {@code ID}. Concrete repositories extend it and add their
 * own queries.
 *
 * <p>Database failures are reported as the unchecked {@link PersistenciaException}.
 *
 * @param <T>  entity type
 * @param <ID> id type
 */
public interface RepositorioGenerico<T, ID> {

    /**
     * Inserts the entity when it has no id yet, otherwise updates it.
     *
     * @return the same entity, with its id set after an insert
     */
    T guardar(T entidad);

    /** Returns the active entity with that id, or empty when it does not exist or was deleted. */
    Optional<T> buscarPorId(ID id);

    /** Returns every active entity. */
    List<T> listarTodos();

    /**
     * Deletes the entity (logically, RN24).
     *
     * @return whether an active entity with that id existed
     */
    boolean eliminar(ID id);
}
