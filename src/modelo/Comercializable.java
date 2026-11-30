// Paquete "modelo": clases del dominio de la concesionaria.
package modelo;

// [Wrapper] BigDecimal: número decimal exacto, adecuado para importes de dinero.
import java.math.BigDecimal;

/**
 * Comportamiento común de todo lo que la concesionaria puede vender: tiene un precio y puede
 * estar o no a la venta en este momento.
 *
 * <p>[Interfaz] define un contrato (qué se puede hacer) sin implementación. La implementa la
 * clase abstracta {@link Vehiculo} y, por herencia, {@link Automovil}, {@link Camioneta} y
 * {@link Motocicleta}.
 *
 * <p>[Polimorfismo] una variable de tipo {@code Comercializable} puede referenciar a cualquier
 * vehículo concreto y llamar a {@link #getPrecio()} o {@link #estaALaVenta()} sin conocer su clase.
 */
// [Interfaz] declaración de la interfaz pública.
public interface Comercializable {

    /**
     * Precio de venta (RN15: mayor a cero).
     *
     * @return precio de venta
     */
    // Método abstracto (implícitamente public abstract): cada implementación devuelve su precio.
    BigDecimal getPrecio();

    /**
     * Indica si se puede vender ahora.
     *
     * @return {@code true} si se puede vender ahora
     */
    // Método abstracto: cada implementación decide si está a la venta.
    boolean estaALaVenta();
}
