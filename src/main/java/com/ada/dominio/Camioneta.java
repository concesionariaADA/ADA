package com.ada.dominio;

/** A pickup (RN16): adds its cab and drive. */
public class Camioneta extends Vehiculo {

    private static final long serialVersionUID = 1L;

    private TipoCabina cabina;
    private Traccion traccion;

    /** JavaBean constructor. */
    public Camioneta() {
    }

    @Override
    public TipoVehiculo getTipo() {
        return TipoVehiculo.CAMIONETA;
    }

    @Override
    public String getDetalleTipo() {
        return "Cabina: " + describir(cabina) + ", tracción " + describir(traccion);
    }

    public TipoCabina getCabina() {
        return cabina;
    }

    public void setCabina(TipoCabina cabina) {
        this.cabina = cabina;
    }

    public Traccion getTraccion() {
        return traccion;
    }

    public void setTraccion(Traccion traccion) {
        this.traccion = traccion;
    }
}
