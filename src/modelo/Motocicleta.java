// Paquete de las clases del dominio.
package modelo;

// Importa la excepción propia que se lanza cuando un dato no cumple una regla.
import exception.DatoInvalidoException;

/**
 * Una motocicleta (RN16, RN22): agrega su estilo y su cilindrada.
 *
 * <p>[Herencia] extiende la clase abstracta {@link Vehiculo}: hereda los datos comunes y
 * agrega {@code estilo} y {@code cilindrada}.
 *
 * <p>[JavaBean] atributos privados, constructor público sin argumentos, getters/setters y
 * {@link java.io.Serializable} (heredado). Es también un [POJO]: no depende de ningún framework.
 *
 * <p>[Polimorfismo] [Sobreescritura] implementa {@link #getTipo()}, {@link #getDetalleTipo()} y
 * {@link #validarDatosPropios()}. A diferencia de auto y camioneta, NO sobreescribe
 * {@code validarFormatoNumeroSerie}: usa la versión de {@code Vehiculo} que acepta cualquier
 * número de cuadro.
 *
 * <p>[Patrón de diseño: Template Method] completa el paso variable {@code validarDatosPropios()}
 * del método plantilla {@link Vehiculo#validar()}.
 *
 * <p>[Wrapper] la cilindrada es {@link Integer} (no {@code int}) para representar "todavía no
 * cargada" con {@code null}.
 */
// [Herencia] Motocicleta "es un" Vehiculo.
public class Motocicleta extends Vehiculo {

    // Versión de serialización (Vehiculo implementa Serializable).
    private static final long serialVersionUID = 1L;

    /** Estilo de la motocicleta. */
    // Estilo de la moto (calle, deportiva o scooter); atributo propio.
    private EstiloMotocicleta estilo;
    /** Cilindrada en cc; {@code null} mientras no se cargó. */
    // [Wrapper] cilindrada en cc; Integer admite null mientras no se cargó.
    private Integer cilindrada;

    /** Constructor JavaBean (público y sin argumentos). */
    public Motocicleta() {
    }

    // [Polimorfismo] @Override: implementa el método abstracto getTipo() de Vehiculo.
    @Override
    public TipoVehiculo getTipo() {
        // Este vehículo es siempre de tipo MOTOCICLETA.
        return TipoVehiculo.MOTOCICLETA;
    }

    // [Polimorfismo] @Override: implementa el método abstracto getDetalleTipo() de Vehiculo.
    @Override
    public String getDetalleTipo() {
        // Arma el detalle con estilo y cilindrada; el operador ternario muestra "-" si la cilindrada es null.
        return "Estilo: " + describir(estilo) + ", " + (cilindrada == null ? "-" : cilindrada) + " cc";
    }

    /** El número de serie es el número de cuadro (RN22), por eso no tiene formato VIN. */
    // [Polimorfismo] [Patrón de diseño: Template Method] implementa el paso abstracto que llama validar().
    @Override
    protected void validarDatosPropios() throws DatoInvalidoException {
        // El estilo es obligatorio.
        if (estilo == null) {
            // Si falta, lanza la excepción indicando el campo "estilo".
            throw new DatoInvalidoException("estilo", "El estilo es obligatorio.");
        }
        // Valida la cilindrada con el mismo método que usa la consola al tipearla.
        validarCilindrada(cilindrada);
    }

    /**
     * Valida la cilindrada: un entero positivo (RN22).
     *
     * @param cilindrada cilindrada en cc a validar
     * @throws DatoInvalidoException si falta o no es positiva
     */
    // Método estático: se puede usar sin tener una Motocicleta (por ejemplo, desde la consola).
    public static void validarCilindrada(Integer cilindrada) throws DatoInvalidoException {
        // [Wrapper] primero controla null; luego "cilindrada <= 0" hace unboxing de Integer a int.
        if (cilindrada == null || cilindrada <= 0) {
            // Falta o no es positiva: lanza la excepción indicando el campo "cilindrada".
            throw new DatoInvalidoException("cilindrada", "La cilindrada debe ser un entero positivo.");
        }
    }

    /**
     * Devuelve el estilo de la motocicleta.
     *
     * @return el estilo, o {@code null} si no se cargó
     */
    // [JavaBean] getter del estilo.
    public EstiloMotocicleta getEstilo() {
        // Devuelve el estilo.
        return estilo;
    }

    /**
     * Asigna el estilo sin validarlo.
     *
     * @param estilo estilo a asignar
     */
    // [JavaBean] setter del estilo.
    public void setEstilo(EstiloMotocicleta estilo) {
        // Asigna el estilo recibido al atributo.
        this.estilo = estilo;
    }

    /**
     * Cilindrada en cc (RN22: entero positivo).
     *
     * @return cilindrada en cc, o {@code null} si no se cargó
     */
    // [JavaBean] getter de la cilindrada.
    public Integer getCilindrada() {
        // Devuelve la cilindrada (puede ser null).
        return cilindrada;
    }

    /**
     * Asigna la cilindrada sin validarla.
     *
     * @param cilindrada cilindrada en cc a asignar
     */
    // [JavaBean] setter de la cilindrada.
    public void setCilindrada(Integer cilindrada) {
        // Asigna la cilindrada recibida al atributo.
        this.cilindrada = cilindrada;
    }
}
