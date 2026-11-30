// Paquete de las clases del dominio.
package modelo;

/**
 * Tipos de vehículo que vende la concesionaria (RN16). El id coincide con {@code tipo_vehiculo.id}.
 *
 * <p>[Enum] cada constante guarda su id de base de datos y su etiqueta. [Interfaz]
 * [Polimorfismo] implementa {@link Descriptible}. Cada subclase de {@link Vehiculo} devuelve su
 * constante en {@link Vehiculo#getTipo()}.
 *
 * <p>[Patrón de diseño: Factory Method estático] {@link #desdeId(int)} obtiene la constante a
 * partir del valor guardado en la base de datos.
 */
// [Enum] [Interfaz] enum que implementa Descriptible.
public enum TipoVehiculo implements Descriptible {

    /** Automóvil (id 1). */
    // Automóvil: id 1 en la tabla tipo_vehiculo.
    AUTOMOVIL(1, "Automóvil"),
    /** Camioneta (id 2). */
    // Camioneta: id 2 en la tabla tipo_vehiculo.
    CAMIONETA(2, "Camioneta"),
    /** Motocicleta (id 3). */
    // Motocicleta: id 3 en la tabla tipo_vehiculo.
    MOTOCICLETA(3, "Motocicleta");

    // Id del tipo en la base de datos; final: no cambia.
    private final int id;
    // Etiqueta legible del tipo; final: no cambia.
    private final String descripcion;

    // Constructor del enum (implícitamente privado): recibe id y etiqueta.
    TipoVehiculo(int id, String descripcion) {
        // Guarda el id de la base de datos.
        this.id = id;
        // Guarda la etiqueta legible.
        this.descripcion = descripcion;
    }

    /**
     * Id del tipo en la tabla {@code tipo_vehiculo}.
     *
     * @return id del tipo en la base de datos
     */
    public int getId() {
        // Devuelve el id guardado.
        return id;
    }

    // [Polimorfismo] @Override: implementa el método abstracto de la interfaz Descriptible.
    @Override
    public String getDescripcion() {
        // Devuelve la etiqueta legible.
        return descripcion;
    }

    /**
     * Devuelve el tipo que tiene el id de base de datos indicado.
     *
     * @param id id guardado en la tabla {@code tipo_vehiculo}
     * @return el tipo que tiene ese id
     * @throws IllegalArgumentException si ningún tipo tiene ese id
     */
    // [Patrón de diseño: Factory Method estático] convierte el id guardado en la constante del enum.
    public static TipoVehiculo desdeId(int id) {
        // Recorre el arreglo con todas las constantes (values()) con un for-each.
        for (TipoVehiculo tipo : values()) {
            // Compara el id de la constante con el buscado.
            if (tipo.id == id) {
                // Encontró la constante: la devuelve.
                return tipo;
            }
        }
        // Ninguna constante coincide: id inválido.
        throw new IllegalArgumentException("Unknown vehicle type id: " + id);
    }
}
