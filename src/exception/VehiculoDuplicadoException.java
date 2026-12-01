// Paquete de las excepciones propias de la concesionaria.
package exception;

/**
 * Otro vehículo ya tiene ese número de serie (RN01).
 *
 * <p>[Excepción propia] [Herencia] extiende {@link ExcepcionNegocio} (excepción verificada).
 */
// [Herencia] subclase de ExcepcionNegocio.
public class VehiculoDuplicadoException extends ExcepcionNegocio {

    // Versión de serialización de la excepción.
    private static final long serialVersionUID = 1L;

    /** Número de serie repetido. */
    // Número de serie repetido; final: no cambia una vez creado.
    private final String numeroSerie;

    /**
     * Crea la excepción con un mensaje que incluye el número de serie repetido.
     *
     * @param numeroSerie número de serie que ya existe
     */
    // Constructor que recibe el número de serie duplicado.
    public VehiculoDuplicadoException(String numeroSerie) {
        // [Herencia] arma el mensaje para el usuario y lo pasa a ExcepcionNegocio.
        super("Ya existe un vehículo con número de serie " + numeroSerie + ".");
        // Guarda el número de serie repetido.
        this.numeroSerie = numeroSerie;
    }

    /**
     * Devuelve el número de serie que provocó el duplicado.
     *
     * @return número de serie repetido
     */
    // Devuelve el número de serie que provocó el duplicado.
    public String getNumeroSerie() {
        // Retorna el valor guardado en el constructor.
        return numeroSerie;
    }
}
