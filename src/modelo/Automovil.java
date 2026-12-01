// Paquete de las clases del dominio.
package modelo;

// Importa la excepción propia que se lanza cuando un dato no cumple una regla.
import exception.DatoInvalidoException;

/**
 * Un automóvil (RN16): agrega su carrocería.
 *
 * <p>[Herencia] extiende la clase abstracta {@link Vehiculo}: hereda todos los datos comunes
 * (número de serie, marca, modelo, año, precio, etc.) y solo agrega {@code carroceria}.
 *
 * <p>[JavaBean] atributo privado, constructor público sin argumentos, getter/setter y
 * {@link java.io.Serializable} (heredado de {@code Vehiculo}). Es también un [POJO]: no
 * depende de ningún framework.
 *
 * <p>[Polimorfismo] [Sobreescritura] implementa los métodos abstractos {@link #getTipo()},
 * {@link #getDetalleTipo()} y {@link #validarDatosPropios()}, y sobreescribe
 * {@link #validarFormatoNumeroSerie(String)} para exigir un VIN.
 *
 * <p>[Patrón de diseño: Template Method] {@link Vehiculo#validar()} es el método plantilla;
 * esta clase completa el paso variable {@code validarDatosPropios()}.
 */
// [Herencia] Automovil "es un" Vehiculo.
public class Automovil extends Vehiculo {

    // Versión de serialización (Vehiculo implementa Serializable).
    private static final long serialVersionUID = 1L;

    /** Carrocería del automóvil. */
    // Carrocería del auto (sedán, hatchback o coupé); atributo propio de esta subclase.
    private TipoCarroceria carroceria;

    /** Constructor JavaBean (público y sin argumentos). */
    public Automovil() {
    }

    // [Polimorfismo] @Override: implementa el método abstracto getTipo() de Vehiculo.
    @Override
    public TipoVehiculo getTipo() {
        // Este vehículo es siempre de tipo AUTOMOVIL.
        return TipoVehiculo.AUTOMOVIL;
    }

    // [Polimorfismo] @Override: implementa el método abstracto getDetalleTipo() de Vehiculo.
    @Override
    public String getDetalleTipo() {
        // Arma el detalle propio del auto; describir() devuelve "-" si la carrocería es null.
        return "Carrocería: " + describir(carroceria);
    }

    /** Un automóvil se identifica por su número de chasis (VIN, D12). */
    // [Polimorfismo] @Override: sobreescribe el método de Vehiculo que por defecto acepta cualquier texto.
    @Override
    protected void validarFormatoNumeroSerie(String numeroSerie) throws DatoInvalidoException {
        // Exige el formato VIN usando el método protegido heredado de Vehiculo.
        validarVin(numeroSerie);
    }

    // [Polimorfismo] [Patrón de diseño: Template Method] implementa el paso abstracto que llama validar().
    @Override
    protected void validarDatosPropios() throws DatoInvalidoException {
        // Valida que el número de serie (heredado, leído con su getter) tenga formato VIN.
        validarFormatoNumeroSerie(getNumeroSerie());
        // La carrocería es obligatoria.
        if (carroceria == null) {
            // Si falta, lanza la excepción indicando el campo "carroceria".
            throw new DatoInvalidoException("carroceria", "La carrocería es obligatoria.");
        }
    }

    /**
     * Devuelve la carrocería del automóvil.
     *
     * @return la carrocería, o {@code null} si no se cargó
     */
    // [JavaBean] getter de la carrocería.
    public TipoCarroceria getCarroceria() {
        // Devuelve la carrocería.
        return carroceria;
    }

    /**
     * Asigna la carrocería sin validarla; la valida {@link #validar()}.
     *
     * @param carroceria carrocería a asignar
     */
    // [JavaBean] setter de la carrocería (no valida; valida la capa de negocio con validar()).
    public void setCarroceria(TipoCarroceria carroceria) {
        // Asigna la carrocería recibida al atributo.
        this.carroceria = carroceria;
    }
}
