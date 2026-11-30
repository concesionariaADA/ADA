package modelo;

import exception.DatoInvalidoException;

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

    /** A pickup is identified by its chassis number (VIN, D12). */
    @Override
    protected void validarFormatoNumeroSerie(String numeroSerie) throws DatoInvalidoException {
        validarVin(numeroSerie);
    }

    @Override
    protected void validarDatosPropios() throws DatoInvalidoException {
        validarFormatoNumeroSerie(getNumeroSerie());
        if (cabina == null) {
            throw new DatoInvalidoException("cabina", "La cabina es obligatoria.");
        }
        if (traccion == null) {
            throw new DatoInvalidoException("traccion", "La tracción es obligatoria.");
        }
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
