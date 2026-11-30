package modelo;

import exception.DatoInvalidoException;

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

    /** The serial number is the frame number (RN22), so it has no VIN format. */
    @Override
    protected void validarDatosPropios() throws DatoInvalidoException {
        if (estilo == null) {
            throw new DatoInvalidoException("estilo", "El estilo es obligatorio.");
        }
        validarCilindrada(cilindrada);
    }

    /**
     * Checks the engine size: a positive integer (RN22).
     *
     * @throws DatoInvalidoException if it is missing or not positive
     */
    public static void validarCilindrada(Integer cilindrada) throws DatoInvalidoException {
        if (cilindrada == null || cilindrada <= 0) {
            throw new DatoInvalidoException("cilindrada", "La cilindrada debe ser un entero positivo.");
        }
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
