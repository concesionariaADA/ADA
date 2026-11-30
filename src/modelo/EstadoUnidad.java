// Paquete de las clases del dominio.
package modelo;

/**
 * Estado comercial de una unidad (RN02). Se guarda en {@code unidad.estado}.
 *
 * <p>[Enum] conjunto cerrado de estados. [Interfaz] [Polimorfismo] implementa
 * {@link Descriptible}. {@link Vehiculo#estaALaVenta()} lo usa: solo {@link #DISPONIBLE}
 * está a la venta.
 */
// [Enum] [Interfaz] enum que implementa Descriptible.
public enum EstadoUnidad implements Descriptible {

    /** En stock y a la venta. */
    // La unidad está en stock y se puede vender.
    DISPONIBLE("Disponible"),
    /** Reservada por un cliente. */
    // La unidad está reservada por un cliente.
    RESERVADA("Reservada"),
    /** Ya vendida. */
    // La unidad ya fue vendida.
    VENDIDA("Vendida"),
    /** No se muestra al público. */
    // La unidad no se muestra al público.
    FUERA_DE_EXHIBICION("Fuera de exhibición");

    // Etiqueta legible del estado; final: se fija en el constructor.
    private final String descripcion;

    // Constructor del enum (implícitamente privado): lo invoca cada constante.
    EstadoUnidad(String descripcion) {
        // Guarda la etiqueta recibida.
        this.descripcion = descripcion;
    }

    // [Polimorfismo] @Override: implementa el método abstracto de la interfaz Descriptible.
    @Override
    public String getDescripcion() {
        // Devuelve la etiqueta legible.
        return descripcion;
    }
}
