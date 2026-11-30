// Paquete de las clases del dominio.
package modelo;

/**
 * Transmisión de cualquier vehículo (RN10).
 *
 * <p>[Enum] conjunto cerrado de transmisiones. [Interfaz] [Polimorfismo] implementa
 * {@link Descriptible}; es un atributo común de {@link Vehiculo}.
 */
// [Enum] [Interfaz] enum que implementa Descriptible.
public enum Transmision implements Descriptible {

    /** Caja automática. */
    // Caja automática.
    AUTOMATICA("Automática"),
    /** Caja manual (mecánica). */
    // Caja manual (mecánica).
    MECANICA("Mecánica");

    // Etiqueta legible de la transmisión; final: se fija en el constructor.
    private final String descripcion;

    // Constructor del enum (implícitamente privado): lo invoca cada constante.
    Transmision(String descripcion) {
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
