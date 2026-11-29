package com.ada.dominio;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Year;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A stock unit of the dealership (RN16): the common data of cars, pickups and motorcycles.
 *
 * <p>JavaBean: private attributes, public no-argument constructor in each subclass and
 * getters/setters. Values are checked by the business layer, not by the setters, so the
 * console and the web can build a vehicle step by step. Numeric attributes use wrapper
 * types so that "not loaded yet" is {@code null}.
 *
 * <p>Two vehicles are equal when they have the same type and serial number (RN01: the
 * serial number is unique).
 */
public abstract class Vehiculo implements Comercializable, Serializable {

    private static final long serialVersionUID = 1L;

    /** 17 letters and digits without I, O or Q (ISO 3779). */
    private static final Pattern VIN = Pattern.compile("[A-HJ-NPR-Z0-9]{17}");

    private Long id;
    private String numeroSerie;
    private Integer modeloId;
    private String marca;
    private String modelo;
    private Integer anio;
    private String color;
    private Integer kilometraje;
    private BigDecimal precio;
    private Condicion condicion;
    private EstadoUnidad estado;
    private Transmision transmision;

    /** Type of the vehicle; each subclass returns its own. */
    public abstract TipoVehiculo getTipo();

    /**
     * Type-specific data shown after the common data, e.g. "Carrocería: Sedán".
     * Each subclass describes its own attributes.
     */
    public abstract String getDetalleTipo();

    /**
     * Checks the business rules of the vehicle: first the common data, then the data of
     * its type through {@link #validarDatosPropios()}.
     *
     * @throws DatoInvalidoException with the first value that breaks a rule
     */
    public final void validar() throws DatoInvalidoException {
        if (estaVacio(numeroSerie)) {
            throw new DatoInvalidoException("numeroSerie", "El número de serie es obligatorio.");
        }
        if (modeloId == null) {
            throw new DatoInvalidoException("modelo", "El modelo es obligatorio.");
        }
        int anioMaximo = Year.now().getValue() + 1;
        if (anio == null || anio < 1900 || anio > anioMaximo) {
            throw new DatoInvalidoException("anio", "El año debe estar entre 1900 y " + anioMaximo + ".");
        }
        if (estaVacio(color)) {
            throw new DatoInvalidoException("color", "El color es obligatorio.");
        }
        if (condicion == null) {
            throw new DatoInvalidoException("condicion", "La condición es obligatoria.");
        }
        if (kilometraje == null) {
            throw new DatoInvalidoException("kilometraje", "El kilometraje es obligatorio.");
        }
        if (condicion == Condicion.NUEVA && kilometraje != 0) {
            throw new DatoInvalidoException("kilometraje", "Una unidad nueva tiene 0 km.");
        }
        if (condicion == Condicion.USADA && kilometraje <= 0) {
            throw new DatoInvalidoException("kilometraje", "Una unidad usada tiene más de 0 km.");
        }
        if (precio == null || precio.signum() <= 0) {
            throw new DatoInvalidoException("precio", "El precio debe ser mayor a cero.");
        }
        if (estado == null) {
            throw new DatoInvalidoException("estado", "El estado es obligatorio.");
        }
        if (transmision == null) {
            throw new DatoInvalidoException("transmision", "La transmisión es obligatoria.");
        }
        validarDatosPropios();
    }

    /**
     * Checks the attributes of the concrete type. Called by {@link #validar()} once the
     * common data is valid.
     *
     * @throws DatoInvalidoException with the first value that breaks a rule
     */
    protected abstract void validarDatosPropios() throws DatoInvalidoException;

    /**
     * Checks that the serial number is a chassis number (VIN), the identifier of cars and
     * pickups (D12). Case is ignored.
     */
    protected final void validarVin() throws DatoInvalidoException {
        if (!VIN.matcher(numeroSerie.trim().toUpperCase()).matches()) {
            throw new DatoInvalidoException("numeroSerie",
                    "El número de chasis (VIN) debe tener 17 caracteres, letras y números, sin I, O ni Q.");
        }
    }

    /** Whether a text is null or only blanks. */
    protected static boolean estaVacio(String texto) {
        return texto == null || texto.isBlank();
    }

    /** A vehicle is on sale only while it is available (RN02). */
    @Override
    public boolean estaALaVenta() {
        return estado == EstadoUnidad.DISPONIBLE;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    /** Chassis number (VIN) for cars and pickups (D12), frame number for motorcycles (RN22). */
    public String getNumeroSerie() {
        return numeroSerie;
    }

    public void setNumeroSerie(String numeroSerie) {
        this.numeroSerie = numeroSerie;
    }

    /** Id of the catalog model ({@code modelo.id}). */
    public Integer getModeloId() {
        return modeloId;
    }

    public void setModeloId(Integer modeloId) {
        this.modeloId = modeloId;
    }

    public String getMarca() {
        return marca;
    }

    public void setMarca(String marca) {
        this.marca = marca;
    }

    public String getModelo() {
        return modelo;
    }

    public void setModelo(String modelo) {
        this.modelo = modelo;
    }

    public Integer getAnio() {
        return anio;
    }

    public void setAnio(Integer anio) {
        this.anio = anio;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public Integer getKilometraje() {
        return kilometraje;
    }

    public void setKilometraje(Integer kilometraje) {
        this.kilometraje = kilometraje;
    }

    @Override
    public BigDecimal getPrecio() {
        return precio;
    }

    public void setPrecio(BigDecimal precio) {
        this.precio = precio;
    }

    public Condicion getCondicion() {
        return condicion;
    }

    public void setCondicion(Condicion condicion) {
        this.condicion = condicion;
    }

    public EstadoUnidad getEstado() {
        return estado;
    }

    public void setEstado(EstadoUnidad estado) {
        this.estado = estado;
    }

    public Transmision getTransmision() {
        return transmision;
    }

    public void setTransmision(Transmision transmision) {
        this.transmision = transmision;
    }

    @Override
    public boolean equals(Object otro) {
        if (this == otro) {
            return true;
        }
        if (otro == null || getClass() != otro.getClass()) {
            return false;
        }
        return Objects.equals(numeroSerie, ((Vehiculo) otro).numeroSerie);
    }

    @Override
    public int hashCode() {
        return Objects.hash(getClass(), numeroSerie);
    }

    /** One line with the TFI data, e.g. "#3 Automóvil Toyota Corolla 2024, Blanco, Nueva 0 km, ...". */
    @Override
    public String toString() {
        return "#" + id + " " + getTipo().getDescripcion() + " " + marca + " " + modelo + " " + anio
                + ", " + color + ", " + (condicion == null ? "-" : condicion.getDescripcion())
                + " " + kilometraje + " km, $ " + (precio == null ? "-" : precio.toPlainString())
                + " [" + (estado == null ? "-" : estado.getDescripcion()) + "] - " + getDetalleTipo();
    }

    /** Label of an optional enum value, "-" when it is not set. */
    protected static String describir(Descriptible valor) {
        return valor == null ? "-" : valor.getDescripcion();
    }
}
