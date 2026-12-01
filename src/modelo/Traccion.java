// Paquete de las clases del dominio.
package modelo;

/**
 * Tracción de una camioneta (RN16). La base de datos guarda "4x2" / "4x4", que no son
 * identificadores válidos en Java, por eso cada constante conserva su valor guardado.
 *
 * <p>[Enum] [Interfaz] [Polimorfismo] implementa {@link Descriptible}; lo usa {@link Camioneta}.
 *
 * <p>[Patrón de diseño: Factory Method estático] {@link #desdeValorBase(String)} obtiene la
 * constante a partir del texto guardado en la base de datos.
 */
// [Enum] [Interfaz] enum que implementa Descriptible.
public enum Traccion implements Descriptible {

    /** Tracción simple, guardada como "4x2". */
    // Tracción simple, guardada como "4x2".
    T4X2("4x2"),
    /** Tracción integral, guardada como "4x4". */
    // Tracción integral, guardada como "4x4".
    T4X4("4x4");

    // Texto que se guarda en la base de datos; final: no cambia.
    private final String valorBase;

    // Constructor del enum (implícitamente privado): recibe el valor de la base.
    Traccion(String valorBase) {
        // Guarda el valor de la base de datos.
        this.valorBase = valorBase;
    }

    /**
     * Valor que se guarda en {@code camioneta.traccion}.
     *
     * @return texto guardado en la base, "4x2" o "4x4"
     */
    public String getValorBase() {
        // Devuelve el texto guardado en la base.
        return valorBase;
    }

    // [Polimorfismo] @Override: implementa Descriptible; la etiqueta es el mismo valor "4x2"/"4x4".
    @Override
    public String getDescripcion() {
        // Usa el valor de la base como etiqueta legible.
        return valorBase;
    }

    /**
     * Devuelve la tracción guardada con el valor indicado.
     *
     * @param valor texto guardado en la base de datos
     * @return la tracción cuyo valor guardado es igual a {@code valor}
     * @throws IllegalArgumentException si el valor no es "4x2" ni "4x4"
     */
    // [Patrón de diseño: Factory Method estático] convierte el texto guardado en la constante del enum.
    public static Traccion desdeValorBase(String valor) {
        // Recorre el arreglo con todas las constantes (values()) con un for-each.
        for (Traccion traccion : values()) {
            // Compara el texto con equals (no con ==, porque son objetos String).
            if (traccion.valorBase.equals(valor)) {
                // Encontró la constante: la devuelve.
                return traccion;
            }
        }
        // Ninguna constante coincide: valor inválido.
        throw new IllegalArgumentException("Unknown drive: " + valor);
    }
}
