package com.ada.dominio;

/**
 * Pickup drive (RN16). The database stores "4x2" / "4x4", which are not valid Java
 * identifiers, so each constant keeps its stored value.
 */
public enum Traccion implements Descriptible {

    T4X2("4x2"),
    T4X4("4x4");

    private final String valorBase;

    Traccion(String valorBase) {
        this.valorBase = valorBase;
    }

    /** Value stored in {@code camioneta.traccion}. */
    public String getValorBase() {
        return valorBase;
    }

    @Override
    public String getDescripcion() {
        return valorBase;
    }

    /**
     * Returns the drive stored as the given value.
     *
     * @throws IllegalArgumentException if the value is not "4x2" or "4x4"
     */
    public static Traccion desdeValorBase(String valor) {
        for (Traccion traccion : values()) {
            if (traccion.valorBase.equals(valor)) {
                return traccion;
            }
        }
        throw new IllegalArgumentException("Unknown drive: " + valor);
    }
}
