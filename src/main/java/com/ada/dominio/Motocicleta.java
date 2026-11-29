package com.ada.dominio;

/** A motorcycle (RN16, RN22): adds its style and engine size. */
public class Motocicleta extends Vehiculo {

    private static final long serialVersionUID = 1L;

    private EstiloMotocicleta estilo;
    private Integer cilindrada;

    /** JavaBean constructor. */
    public Motocicleta() {
    }

    @Override
    public TipoVehiculo getTipo() {
        return TipoVehiculo.MOTOCICLETA;
    }

    @Override
    public String getDetalleTipo() {
        return "Estilo: " + describir(estilo) + ", " + (cilindrada == null ? "-" : cilindrada) + " cc";
    }

    public EstiloMotocicleta getEstilo() {
        return estilo;
    }

    public void setEstilo(EstiloMotocicleta estilo) {
        this.estilo = estilo;
    }

    /** Engine size in cc (RN22: positive integer). */
    public Integer getCilindrada() {
        return cilindrada;
    }

    public void setCilindrada(Integer cilindrada) {
        this.cilindrada = cilindrada;
    }
}
