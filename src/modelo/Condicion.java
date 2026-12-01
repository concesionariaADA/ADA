// Paquete de las clases del dominio.
package modelo;

/**
 * Condición de una unidad (RN02, RN17): las unidades nuevas tienen 0 km y las usadas más de
 * 0 km. Se guarda en {@code unidad.condicion}.
 *
 * <p>[Enum] conjunto cerrado de constantes con tipo seguro (no se pueden crear otras).
 * [Interfaz] [Polimorfismo] implementa {@link Descriptible}, así el menú y
 * {@link Vehiculo#toString()} la muestran igual que a cualquier otro enum.
 */
// [Enum] [Interfaz] enum que implementa Descriptible.
public enum Condicion implements Descriptible {

    /** Unidad 0 km. */
    // Constante para una unidad 0 km, con su etiqueta "Nueva".
    NUEVA("Nueva"),
    /** Unidad usada (más de 0 km). */
    // Constante para una unidad usada, con su etiqueta "Usada".
    USADA("Usada");

    // Etiqueta legible de la constante; final: se fija en el constructor.
    private final String descripcion;

    // Constructor del enum (implícitamente privado): lo invoca cada constante.
    Condicion(String descripcion) {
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
