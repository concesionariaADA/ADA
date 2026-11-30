package com.ada.servicio;

import com.ada.dominio.Condicion;
import com.ada.dominio.DatoInvalidoException;
import com.ada.dominio.EstadoUnidad;
import com.ada.dominio.ExcepcionNegocio;
import com.ada.dominio.TipoVehiculo;
import com.ada.dominio.Vehiculo;
import com.ada.dominio.VehiculoDuplicadoException;
import com.ada.dominio.VehiculoNoEncontradoException;
import com.ada.persistencia.CatalogoVehiculos;
import com.ada.persistencia.ElementoCatalogo;
import com.ada.persistencia.RepositorioVehiculos;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Business layer of the stock: every stock operation of the console menu goes through here,
 * so the presentation layer only reads input and prints results ("Diseño vs. Negocio").
 *
 * <p>Rule violations are reported with the dealership's own exceptions, whose messages are
 * ready to show to the user.
 */
public class ServicioStock {

    private final RepositorioVehiculos repositorio;
    private final CatalogoVehiculos catalogo;

    public ServicioStock(RepositorioVehiculos repositorio, CatalogoVehiculos catalogo) {
        this.repositorio = repositorio;
        this.catalogo = catalogo;
    }

    /** Every active vehicle, by id. */
    public List<Vehiculo> listarStock() {
        return repositorio.listarTodos();
    }

    /**
     * Active vehicles of one type, in the same order as {@link #listarStock()}; feeds the
     * read-only lists of the {@code /admin} (S11), so the web shows what the console loads.
     *
     * @throws NullPointerException if the type is null
     */
    public List<Vehiculo> listarPorTipo(TipoVehiculo tipo) {
        Objects.requireNonNull(tipo, "tipo");
        return repositorio.listarTodos().stream()
                .filter(vehiculo -> vehiculo.getTipo() == tipo)
                .toList();
    }

    /**
     * Returns the active vehicle with that id.
     *
     * @throws VehiculoNoEncontradoException if there is none
     */
    public Vehiculo buscarPorId(Long id) throws VehiculoNoEncontradoException {
        return repositorio.buscarPorId(id).orElseThrow(() -> new VehiculoNoEncontradoException(id));
    }

    /**
     * Returns the active vehicle with the serial number (VIN or frame number), the identifier
     * the user knows (S10); the id stays internal. Blanks around it and case are ignored.
     *
     * @throws DatoInvalidoException         if the serial number is blank
     * @throws VehiculoNoEncontradoException if no active vehicle has it
     */
    public Vehiculo buscarPorNumeroSerie(String numeroSerie)
            throws DatoInvalidoException, VehiculoNoEncontradoException {
        if (numeroSerie == null || numeroSerie.isBlank()) {
            throw new DatoInvalidoException("numeroSerie", "El número de serie es obligatorio.");
        }
        String normalizado = numeroSerie.trim().toUpperCase();
        return repositorio.buscarPorNumeroSerie(normalizado)
                .orElseThrow(() -> new VehiculoNoEncontradoException(normalizado));
    }

    /**
     * Active vehicles whose brand contains the text, ignoring case.
     *
     * @throws DatoInvalidoException if the text is blank
     */
    public List<Vehiculo> buscarPorMarca(String texto) throws DatoInvalidoException {
        if (texto == null || texto.isBlank()) {
            throw new DatoInvalidoException("marca", "Ingrese parte del nombre de la marca.");
        }
        return repositorio.buscarPorMarca(texto.trim());
    }

    /**
     * Registers a new vehicle: normalizes its text, checks the rules and the unique serial
     * number (RN01), then saves it.
     *
     * @return the saved vehicle with its id
     * @throws ExcepcionNegocio if a rule is broken; nothing is saved
     */
    public Vehiculo registrar(Vehiculo vehiculo) throws ExcepcionNegocio {
        if (vehiculo.getId() != null) {
            throw new DatoInvalidoException("id", "Un vehículo nuevo no tiene id.");
        }
        normalizar(vehiculo);
        vehiculo.validar();
        verificarNumeroSerieDisponible(vehiculo.getNumeroSerie(), null);
        return repositorio.guardar(vehiculo);
    }

    /**
     * Saves the changes of an existing vehicle after checking the same rules as
     * {@link #registrar(Vehiculo)}.
     *
     * @throws ExcepcionNegocio if it does not exist or a rule is broken; nothing is saved
     */
    public Vehiculo modificar(Vehiculo vehiculo) throws ExcepcionNegocio {
        buscarPorId(vehiculo.getId());
        normalizar(vehiculo);
        vehiculo.validar();
        verificarNumeroSerieDisponible(vehiculo.getNumeroSerie(), vehiculo.getId());
        return repositorio.guardar(vehiculo);
    }

    /**
     * Checks that no other vehicle, active or deleted, has the serial number (RN01), so the
     * console can reject a repeated one as soon as it is typed. Blanks around it and case are
     * ignored. A blank serial number is not checked here: {@link Vehiculo#validarNumeroSerie}
     * reports it.
     *
     * @param numeroSerie serial number to check
     * @param excluirId   id of the vehicle being modified, whose own serial number is allowed;
     *                    null for a new vehicle
     * @throws VehiculoDuplicadoException if another vehicle already has it
     */
    public void verificarNumeroSerieDisponible(String numeroSerie, Long excluirId)
            throws VehiculoDuplicadoException {
        if (numeroSerie == null || numeroSerie.isBlank()) {
            return;
        }
        String normalizado = numeroSerie.trim().toUpperCase();
        if (repositorio.existeNumeroSerie(normalizado, excluirId)) {
            throw new VehiculoDuplicadoException(normalizado);
        }
    }

    /**
     * Logically deletes the vehicle (RN24); its serial number stays taken (RN01).
     *
     * @throws VehiculoNoEncontradoException if there is no active vehicle with that id
     */
    public void darDeBaja(Long id) throws VehiculoNoEncontradoException {
        if (!repositorio.eliminar(id)) {
            throw new VehiculoNoEncontradoException(id);
        }
    }

    /** Number of active vehicles per type, with every type present (0 when none), in type order. */
    public Map<TipoVehiculo, Long> contarPorTipo() {
        Map<TipoVehiculo, Long> conteo = new EnumMap<>(TipoVehiculo.class);
        for (TipoVehiculo tipo : TipoVehiculo.values()) {
            conteo.put(tipo, 0L);
        }
        for (Vehiculo vehiculo : repositorio.listarTodos()) {
            conteo.merge(vehiculo.getTipo(), 1L, Long::sum);
        }
        return conteo;
    }

    /**
     * Number of active vehicles per condition, with every condition present (0 when none), in
     * condition order; feeds the "Tipos de condición" page of the {@code /admin} (S12).
     */
    public Map<Condicion, Long> contarPorCondicion() {
        Map<Condicion, Long> conteo = new EnumMap<>(Condicion.class);
        for (Condicion condicion : Condicion.values()) {
            conteo.put(condicion, 0L);
        }
        for (Vehiculo vehiculo : repositorio.listarTodos()) {
            conteo.merge(vehiculo.getCondicion(), 1L, Long::sum);
        }
        return conteo;
    }

    /**
     * Number of active vehicles per state, with every state present (0 when none), in state
     * order; feeds the "Tipos de estado" page of the {@code /admin} (S13).
     */
    public Map<EstadoUnidad, Long> contarPorEstado() {
        Map<EstadoUnidad, Long> conteo = new EnumMap<>(EstadoUnidad.class);
        for (EstadoUnidad estado : EstadoUnidad.values()) {
            conteo.put(estado, 0L);
        }
        for (Vehiculo vehiculo : repositorio.listarTodos()) {
            conteo.merge(vehiculo.getEstado(), 1L, Long::sum);
        }
        return conteo;
    }

    /** Brands offered in the type whose name contains the text. */
    public List<ElementoCatalogo> buscarMarcas(TipoVehiculo tipo, String texto) {
        return catalogo.buscarMarcas(tipo, texto);
    }

    /** Models of the brand in the type. */
    public List<ElementoCatalogo> listarModelos(int marcaId, TipoVehiculo tipo) {
        return catalogo.listarModelos(marcaId, tipo);
    }

    /**
     * Adds a model to the brand in the type, for brands with no suitable model loaded.
     *
     * @return id of the new model
     * @throws DatoInvalidoException if the name is blank
     */
    public int crearModelo(int marcaId, TipoVehiculo tipo, String nombre) throws DatoInvalidoException {
        if (nombre == null || nombre.isBlank()) {
            throw new DatoInvalidoException("modelo", "El nombre del modelo es obligatorio.");
        }
        return catalogo.crearModelo(marcaId, tipo, nombre.trim());
    }

    /** Trims the texts and stores the serial number in upper case, so RN01 ignores case. */
    private static void normalizar(Vehiculo vehiculo) {
        if (vehiculo.getNumeroSerie() != null) {
            vehiculo.setNumeroSerie(vehiculo.getNumeroSerie().trim().toUpperCase());
        }
        if (vehiculo.getColor() != null) {
            vehiculo.setColor(vehiculo.getColor().trim());
        }
    }
}
