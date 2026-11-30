// Paquete de las clases del dominio.
package modelo;

// Importa la excepción propia que se lanza cuando un dato no cumple una regla.
import exception.DatoInvalidoException;

/**
 * Una camioneta (RN16): agrega su cabina y su tracción.
 *
 * <p>[Herencia] extiende la clase abstracta {@link Vehiculo}: hereda los datos comunes y
 * agrega {@code cabina} y {@code traccion}.
 *
 * <p>[JavaBean] atributos privados, constructor público sin argumentos, getters/setters y
 * {@link java.io.Serializable} (heredado). Es también un [POJO]: no depende de ningún framework.
 *
 * <p>[Polimorfismo] [Sobreescritura] implementa {@link #getTipo()}, {@link #getDetalleTipo()} y
 * {@link #validarDatosPropios()}, y sobreescribe {@link #validarFormatoNumeroSerie(String)} para
 * exigir un VIN.
 *
 * <p>[Patrón de diseño: Template Method] completa el paso variable {@code validarDatosPropios()}
 * del método plantilla {@link Vehiculo#validar()}.
 */
// [Herencia] Camioneta "es un" Vehiculo.
public class Camioneta extends Vehiculo {

    // Versión de serialización (Vehiculo implementa Serializable).
    private static final long serialVersionUID = 1L;

    /** Cabina de la camioneta. */
    // Cabina de la camioneta (simple o doble); atributo propio.
    private TipoCabina cabina;
    /** Tracción de la camioneta. */
    // Tracción de la camioneta (4x2 o 4x4); atributo propio.
    private Traccion traccion;

    /** Constructor JavaBean (público y sin argumentos). */
    public Camioneta() {
    }

    // [Polimorfismo] @Override: implementa el método abstracto getTipo() de Vehiculo.
    @Override
    public TipoVehiculo getTipo() {
        // Este vehículo es siempre de tipo CAMIONETA.
        return TipoVehiculo.CAMIONETA;
    }

    // [Polimorfismo] @Override: implementa el método abstracto getDetalleTipo() de Vehiculo.
    @Override
    public String getDetalleTipo() {
        // Arma el detalle con cabina y tracción; describir() devuelve "-" si alguno es null.
        return "Cabina: " + describir(cabina) + ", tracción " + describir(traccion);
    }

    /** Una camioneta se identifica por su número de chasis (VIN, D12). */
    // [Polimorfismo] @Override: sobreescribe el método de Vehiculo que por defecto acepta cualquier texto.
    @Override
    protected void validarFormatoNumeroSerie(String numeroSerie) throws DatoInvalidoException {
        // Exige el formato VIN usando el método protegido heredado de Vehiculo.
        validarVin(numeroSerie);
    }

    // [Polimorfismo] [Patrón de diseño: Template Method] implementa el paso abstracto que llama validar().
    @Override
    protected void validarDatosPropios() throws DatoInvalidoException {
        // Valida que el número de serie heredado tenga formato VIN.
        validarFormatoNumeroSerie(getNumeroSerie());
        // La cabina es obligatoria.
        if (cabina == null) {
            // Si falta, lanza la excepción indicando el campo "cabina".
            throw new DatoInvalidoException("cabina", "La cabina es obligatoria.");
        }
        // La tracción es obligatoria.
        if (traccion == null) {
            // Si falta, lanza la excepción indicando el campo "traccion".
            throw new DatoInvalidoException("traccion", "La tracción es obligatoria.");
        }
    }

    /**
     * Devuelve la cabina de la camioneta.
     *
     * @return la cabina, o {@code null} si no se cargó
     */
    // [JavaBean] getter de la cabina.
    public TipoCabina getCabina() {
        // Devuelve la cabina.
        return cabina;
    }

    /**
     * Asigna la cabina sin validarla.
     *
     * @param cabina cabina a asignar
     */
    // [JavaBean] setter de la cabina.
    public void setCabina(TipoCabina cabina) {
        // Asigna la cabina recibida al atributo.
        this.cabina = cabina;
    }

    /**
     * Devuelve la tracción de la camioneta.
     *
     * @return la tracción, o {@code null} si no se cargó
     */
    // [JavaBean] getter de la tracción.
    public Traccion getTraccion() {
        // Devuelve la tracción.
        return traccion;
    }

    /**
     * Asigna la tracción sin validarla.
     *
     * @param traccion tracción a asignar
     */
    // [JavaBean] setter de la tracción.
    public void setTraccion(Traccion traccion) {
        // Asigna la tracción recibida al atributo.
        this.traccion = traccion;
    }
}
