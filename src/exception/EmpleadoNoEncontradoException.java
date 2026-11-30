// Paquete de las excepciones propias de la concesionaria.
package exception;

// Importa la excepción base (es del mismo paquete, el import es redundante pero válido).
import exception.ExcepcionNegocio;

/**
 * Ningún empleado tiene el legajo buscado.
 *
 * <p>[Excepción propia] [Herencia] extiende {@link ExcepcionNegocio} (excepción verificada).
 */
// [Herencia] subclase de ExcepcionNegocio.
public class EmpleadoNoEncontradoException extends ExcepcionNegocio {

    // Versión de serialización de la excepción.
    private static final long serialVersionUID = 1L;

    /**
     * Crea la excepción con un mensaje que incluye el legajo buscado.
     *
     * @param legajo legajo que no se encontró
     */
    // Constructor que recibe el legajo que no se encontró.
    public EmpleadoNoEncontradoException(String legajo) {
        // [Herencia] arma el mensaje con el legajo y lo pasa a ExcepcionNegocio.
        super("No existe un empleado con legajo " + legajo + ".");
    }
}
