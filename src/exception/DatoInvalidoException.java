// Paquete de las excepciones propias de la concesionaria.
package exception;

/**
 * Un valor del vehículo rompe una regla; {@link #getCampo()} indica el atributo con error.
 *
 * <p>[Excepción propia] [Herencia] extiende {@link ExcepcionNegocio}, por lo tanto es una
 * excepción verificada (checked). La lanzan los métodos de validación de
 * {@link modelo.Vehiculo} y sus subclases.
 */
// [Herencia] subclase de ExcepcionNegocio.
public class DatoInvalidoException extends ExcepcionNegocio {

    // Versión de serialización de la excepción.
    private static final long serialVersionUID = 1L;

    /** Nombre del atributo que falló la validación. */
    // Nombre del atributo que falló la validación; final: no cambia una vez creado.
    private final String campo;

    /**
     * Crea la excepción con el campo que falló y el mensaje para el usuario.
     *
     * @param campo nombre del atributo que falló la validación
     * @param mensaje mensaje legible para el usuario
     */
    // Constructor: recibe el campo con error y el mensaje para el usuario.
    public DatoInvalidoException(String campo, String mensaje) {
        // [Herencia] pasa el mensaje al constructor de ExcepcionNegocio.
        super(mensaje);
        // Guarda el nombre del campo con error.
        this.campo = campo;
    }

    /**
     * Nombre del atributo que falló, por ejemplo "precio".
     *
     * @return nombre del atributo con error
     */
    public String getCampo() {
        // Devuelve el campo guardado en el constructor.
        return campo;
    }
}
