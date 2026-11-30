package catalogo;

import java.util.List;
import java.util.Optional;

/**
 * Consultas de solo lectura del frontoffice público (S2, S6, L6). Ninguna requiere sesión, por
 * eso los resultados nunca incluyen marcas deshabilitadas o dadas de baja, unidades que no estén
 * DISPONIBLE, unidades dadas de baja ni ningún id interno de unidad.
 *
 * <p>[Interfaz] define el contrato que usa {@link web.ManejadorApiPublico}; la implementación
 * concreta es {@link CatalogoPublicoJdbc}. Así la capa web no depende de JDBC y en las pruebas se
 * puede reemplazar por un doble en memoria.
 *
 * <p>[Patrón de diseño: Repository/DAO] oculta detrás de métodos con nombres del dominio cómo se
 * leen los datos.
 */
public interface CatalogoPublico {

    /**
     * Lista las marcas habilitadas (habilitada, sin baja y con logo), ordenadas por nombre.
     *
     * @return las marcas visibles en el frontoffice; vacía si no hay ninguna
     */
    List<MarcaPublica> listarMarcasHabilitadas();

    /**
     * Busca una marca solo si está habilitada.
     *
     * @param id id de catálogo de la marca
     * @return la marca, o {@link Optional#empty()} si no existe o no está habilitada
     */
    Optional<MarcaPublica> buscarMarcaHabilitada(int id);

    /**
     * Lista las unidades de una marca habilitada con estado DISPONIBLE y sin baja, ordenadas por
     * modelo y año (las más nuevas primero). Devuelve una lista vacía para una marca desconocida o
     * deshabilitada.
     *
     * @param marcaId id de catálogo de la marca
     * @return las unidades a la venta de esa marca
     */
    List<VehiculoPublico> listarVehiculosDisponibles(int marcaId);

    /**
     * Devuelve el catálogo completo (L6): las unidades con estado DISPONIBLE y sin baja de todas
     * las marcas habilitadas, ordenadas por marca, modelo y año (las más nuevas primero).
     *
     * @return todas las unidades a la venta
     */
    List<VehiculoPublico> listarCatalogoDisponible();
}
