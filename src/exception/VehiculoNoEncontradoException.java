// Paquete de las excepciones propias de la concesionaria.
package exception;

/**
 * Ningún vehículo activo tiene el id o el número de serie pedido.
 *
 * <p>[Excepción propia] [Herencia] extiende {@link ExcepcionNegocio} (excepción verificada).
 *
 * <p>[Sobrecarga] tiene dos constructores con la misma cantidad de parámetros pero de distinto
 * tipo ({@link Long} y {@link String}); el compilador elige cuál usar según el argumento.
 * [Wrapper] el id es {@link Long} (no {@code long}) para poder valer {@code null}.
 */
// [Herencia] subclase de ExcepcionNegocio.
public class VehiculoNoEncontradoException extends ExcepcionNegocio {

    // Versión de serialización de la excepción.
    private static final long serialVersionUID = 1L;

    /** Id buscado; {@code null} cuando la búsqueda fue por número de serie. */
    // [Wrapper] id buscado; Long admite null cuando la búsqueda fue por número de serie.
    private final Long id;
    /** Número de serie buscado; {@code null} cuando la búsqueda fue por id. */
    // Número de serie buscado; null cuando la búsqueda fue por id.
    private final String numeroSerie;

    /**
     * Ningún vehículo activo tiene ese id interno.
     *
     * @param id id interno buscado
     */
    // [Sobrecarga] constructor para la búsqueda por id.
    public VehiculoNoEncontradoException(Long id) {
        // [Herencia] arma el mensaje con el id y lo pasa a ExcepcionNegocio.
        super("No existe un vehículo con id " + id + ".");
        // Guarda el id buscado.
        this.id = id;
        // No hubo número de serie en esta búsqueda.
        this.numeroSerie = null;
    }

    /**
     * Ningún vehículo activo tiene el número de serie (VIN o número de cuadro) que escribió el usuario.
     *
     * @param numeroSerie número de serie buscado
     */
    // [Sobrecarga] constructor para la búsqueda por número de serie.
    public VehiculoNoEncontradoException(String numeroSerie) {
        // [Herencia] arma el mensaje con el número de serie y lo pasa a ExcepcionNegocio.
        super("No existe un vehículo con número de serie " + numeroSerie + ".");
        // No hubo id en esta búsqueda.
        this.id = null;
        // Guarda el número de serie buscado.
        this.numeroSerie = numeroSerie;
    }

    /**
     * Id buscado, o null cuando la búsqueda fue por número de serie.
     *
     * @return id buscado, o {@code null}
     */
    public Long getId() {
        // Devuelve el id guardado (puede ser null).
        return id;
    }

    /**
     * Número de serie buscado, o null cuando la búsqueda fue por id.
     *
     * @return número de serie buscado, o {@code null}
     */
    public String getNumeroSerie() {
        // Devuelve el número de serie guardado (puede ser null).
        return numeroSerie;
    }
}
