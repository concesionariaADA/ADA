package com.ada.dominio;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Objects;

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
