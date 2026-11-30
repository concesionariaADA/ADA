// Paquete de las clases del dominio.
package modelo;

/**
 * Estilo de motocicleta (decisión D11, lista reducida). Se guarda en
 * {@code motocicleta.categoria_uso}.
 *
 * <p>[Enum] conjunto cerrado de estilos. [Interfaz] [Polimorfismo] implementa
 * {@link Descriptible}; lo usa {@link Motocicleta}.
 */
// [Enum] [Interfaz] enum que implementa Descriptible.
public enum EstiloMotocicleta implements Descriptible {

    /** Moto de uso urbano. */
    // Moto de uso urbano.
    CALLE("Calle"),
    /** Moto deportiva. */
    // Moto deportiva.
    DEPORTIVA("Deportiva"),
    /** Scooter. */
    // Scooter.
    SCOOTER("Scooter");

    // Etiqueta legible del estilo; final: se fija en el constructor.
    private final String descripcion;

    // Constructor del enum (implícitamente privado): lo invoca cada constante.
    EstiloMotocicleta(String descripcion) {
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
