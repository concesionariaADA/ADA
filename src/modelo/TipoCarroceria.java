// Paquete de las clases del dominio.
package modelo;

/**
 * Carrocería de un automóvil (decisión D11, lista reducida). Se guarda en
 * {@code automovil.carroceria}.
 *
 * <p>[Enum] conjunto cerrado de carrocerías. [Interfaz] [Polimorfismo] implementa
 * {@link Descriptible}; lo usa {@link Automovil}.
 */
// [Enum] [Interfaz] enum que implementa Descriptible.
public enum TipoCarroceria implements Descriptible {

    /** Carrocería sedán (con baúl separado). */
    // Carrocería sedán (con baúl separado).
    SEDAN("Sedán"),
    /** Carrocería hatchback (con portón trasero). */
    // Carrocería hatchback (con portón trasero).
    HATCHBACK("Hatchback"),
    /** Carrocería coupé (dos puertas). */
    // Carrocería coupé (dos puertas).
    COUPE("Coupé");

    // Etiqueta legible de la carrocería; final: se fija en el constructor.
    private final String descripcion;

    // Constructor del enum (implícitamente privado): lo invoca cada constante.
    TipoCarroceria(String descripcion) {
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
