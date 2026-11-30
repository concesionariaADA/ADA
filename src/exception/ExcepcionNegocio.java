// Paquete "exception": agrupa las excepciones propias de la concesionaria.
package exception;

/**
 * Base de las excepciones verificadas (checked) propias de la concesionaria: no se cumplió
 * una regla de negocio. El mensaje está escrito para el usuario, así la consola y la web
 * pueden mostrarlo tal cual.
 *
 * <p>[Excepción propia] [Herencia] extiende {@link Exception}, por eso es una excepción
 * verificada: el compilador obliga a declararla con {@code throws} o a capturarla.
 *
 * <p>Es la raíz de la jerarquía de excepciones de negocio: {@link DatoInvalidoException},
 * {@link VehiculoDuplicadoException}, {@link VehiculoNoEncontradoException} y
 * {@link EmpleadoNoEncontradoException} heredan de ella.
 *
 * <p>[Polimorfismo] quien captura {@code ExcepcionNegocio} atrapa cualquiera de sus
 * subclases con un solo {@code catch} y muestra su mensaje sin conocer el tipo concreto.
 */
// [Herencia] hereda de Exception (excepción verificada de Java).
public class ExcepcionNegocio extends Exception {

    // Versión de serialización: Exception implementa Serializable.
    private static final long serialVersionUID = 1L;

    /**
     * Crea la excepción con el mensaje legible para el usuario.
     *
     * @param mensaje mensaje para el usuario
     */
    // Constructor que recibe el mensaje legible para el usuario.
    public ExcepcionNegocio(String mensaje) {
        // [Herencia] delega en el constructor de Exception, que guarda el mensaje (getMessage()).
        super(mensaje);
    }
}
