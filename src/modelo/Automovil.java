package modelo;

import exception.DatoInvalidoException;

/** A car (RN16): adds its body style. */
public class Automovil extends Vehiculo {

    private static final long serialVersionUID = 1L;

    private TipoCarroceria carroceria;

    /** JavaBean constructor. */
    public Automovil() {
    }

    @Override
    public TipoVehiculo getTipo() {
        return TipoVehiculo.AUTOMOVIL;
    }

    @Override
    public String getDetalleTipo() {
        return "Carrocería: " + describir(carroceria);
    }

    /** A car is identified by its chassis number (VIN, D12). */
    @Override
    protected void validarFormatoNumeroSerie(String numeroSerie) throws DatoInvalidoException {
        validarVin(numeroSerie);
    }

    @Override
    protected void validarDatosPropios() throws DatoInvalidoException {
        validarFormatoNumeroSerie(getNumeroSerie());
        if (carroceria == null) {
            throw new DatoInvalidoException("carroceria", "La carrocería es obligatoria.");
        }
    }

    public TipoCarroceria getCarroceria() {
        return carroceria;
    }

    public void setCarroceria(TipoCarroceria carroceria) {
        this.carroceria = carroceria;
    }
}
