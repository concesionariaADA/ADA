package com.ada.dominio;

/**
 * Vehicle types sold by the dealership (RN16). The id matches {@code tipo_vehiculo.id}.
 */
public enum TipoVehiculo implements Descriptible {

    AUTOMOVIL(1, "Automóvil"),
    CAMIONETA(2, "Camioneta"),
    MOTOCICLETA(3, "Motocicleta");

    private final int id;
    private final String descripcion;

    TipoVehiculo(int id, String descripcion) {
        this.id = id;
        this.descripcion = descripcion;
    }

    /** Id of the type in the {@code tipo_vehiculo} table. */
    public int getId() {
        return id;
    }

    @Override
    public String getDescripcion() {
        return descripcion;
    }

    /**
     * Returns the type with the given database id.
     *
     * @throws IllegalArgumentException if no type has that id
     */
    public static TipoVehiculo desdeId(int id) {
        for (TipoVehiculo tipo : values()) {
            if (tipo.id == id) {
                return tipo;
            }
        }
        throw new IllegalArgumentException("Unknown vehicle type id: " + id);
    }
}
