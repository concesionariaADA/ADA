// Paquete de las clases del dominio.
package modelo;

/**
 * Cabina de una camioneta (decisión D11, lista reducida). Se guarda en {@code camioneta.cabina}.
 *
 * <p>[Enum] conjunto cerrado de cabinas. [Interfaz] [Polimorfismo] implementa
 * {@link Descriptible}; lo usa {@link Camioneta}.
 */
// [Enum] [Interfaz] enum que implementa Descriptible.
public enum TipoCabina implements Descriptible {

    /** Cabina simple (una fila de asientos). */
    // Cabina simple (una fila de asientos).
    SIMPLE("Simple"),
    /** Cabina doble (dos filas de asientos). */
    // Cabina doble (dos filas de asientos).
    DOBLE("Doble");

    // Etiqueta legible de la cabina; final: se fija en el constructor.
    private final String descripcion;

    // Constructor del enum (implícitamente privado): lo invoca cada constante.
    TipoCabina(String descripcion) {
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
