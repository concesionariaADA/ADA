package servicio;

import modelo.Condicion;
import exception.DatoInvalidoException;
import modelo.EstadoUnidad;
import exception.ExcepcionNegocio;
import modelo.TipoVehiculo;
import modelo.Vehiculo;
import exception.VehiculoDuplicadoException;
import exception.VehiculoNoEncontradoException;
import persistencia.CatalogoVehiculos;
import persistencia.ElementoCatalogo;
import persistencia.RepositorioVehiculos;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Capa de negocio del stock: todas las operaciones de stock del menú de consola pasan por aquí,
 * así la capa de presentación solo lee datos y muestra resultados ("Diseño vs. Negocio").
 *
 * <p>[Capa de negocio] "Diseño vs. Negocio": esta clase no lee del teclado ni imprime nada.
 * Normaliza los datos, aplica las reglas (RN01 número de serie único, RN24 baja lógica) y
 * delega el guardado en el repositorio. La consola ({@code MenuConsola}) y el {@code /admin}
 * usan los mismos métodos, así las dos interfaces respetan las mismas reglas.
 *
 * <p>[Patrón de diseño: Inyección de dependencias] recibe el {@link RepositorioVehiculos} y el
 * {@link CatalogoVehiculos} por constructor; depende de interfaces, no de las clases JDBC.
 *
 * <p>[Excepciones] las violaciones de reglas se informan con las excepciones propias de la
 * concesionaria ({@link DatoInvalidoException}, {@link VehiculoDuplicadoException},
 * {@link VehiculoNoEncontradoException}, todas {@link ExcepcionNegocio}), cuyos mensajes están
 * listos para mostrarle al usuario.
 *
 * <p>[Colecciones] los conteos devuelven un {@link EnumMap} (un {@link Map} cuyas claves son las
 * constantes de un enum, en el orden en que están declaradas); los listados, {@link List}.
 *
 * <p>[Wrapper] los conteos usan {@link Long} como valor del mapa (las colecciones no admiten
 * tipos primitivos) y el id del vehículo es un {@link Long}.
 */
public class ServicioStock {

    /** Acceso a los vehículos del stock (inyectado por el constructor). */
    private final RepositorioVehiculos repositorio;
    /** Acceso a las marcas y modelos (inyectado por el constructor). */
    private final CatalogoVehiculos catalogo;

    /**
     * Crea el servicio con sus dependencias.
     *
     * @param repositorio acceso a los vehículos
     * @param catalogo    acceso a las marcas y modelos
     */
    public ServicioStock(RepositorioVehiculos repositorio, CatalogoVehiculos catalogo) {
        this.repositorio = repositorio;
        this.catalogo = catalogo;
    }

    /**
     * Devuelve todos los vehículos activos, ordenados por id.
     *
     * @return vehículos activos
     */
    public List<Vehiculo> listarStock() {
        return repositorio.listarTodos();
    }

    /**
     * Devuelve los vehículos activos de un tipo, en el mismo orden que {@link #listarStock()};
     * alimenta los listados de solo lectura del {@code /admin} (S11), así la web muestra lo que
     * carga la consola.
     *
     * @param tipo tipo de vehículo
     * @return vehículos activos de ese tipo
     * @throws NullPointerException si el tipo es {@code null}
     */
    public List<Vehiculo> listarPorTipo(TipoVehiculo tipo) {
        Objects.requireNonNull(tipo, "tipo");
        // Stream: recorre el stock, se queda con los del tipo pedido y arma una lista inmodificable.
        return repositorio.listarTodos().stream()
                .filter(vehiculo -> vehiculo.getTipo() == tipo)
                .toList();
    }

    /**
     * Devuelve el vehículo activo con ese id.
     *
     * @param id id interno del vehículo
     * @return el vehículo
     * @throws VehiculoNoEncontradoException si no existe
     */
    public Vehiculo buscarPorId(Long id) throws VehiculoNoEncontradoException {
        return repositorio.buscarPorId(id).orElseThrow(() -> new VehiculoNoEncontradoException(id));
    }

    /**
     * Devuelve el vehículo activo con el número de serie (VIN o número de cuadro), el
     * identificador que conoce el usuario (S10); el id queda interno. Se ignoran los espacios
     * alrededor y las mayúsculas.
     *
     * @param numeroSerie número de serie ingresado
     * @return el vehículo
     * @throws DatoInvalidoException         si el número de serie está vacío
     * @throws VehiculoNoEncontradoException si ningún vehículo activo lo tiene
     */
    public Vehiculo buscarPorNumeroSerie(String numeroSerie)
            throws DatoInvalidoException, VehiculoNoEncontradoException {
        if (numeroSerie == null || numeroSerie.isBlank()) {
            throw new DatoInvalidoException("numeroSerie", "El número de serie es obligatorio.");
        }
        // Se guarda en mayúsculas (ver normalizar), por eso se busca igual.
        String normalizado = numeroSerie.trim().toUpperCase();
        return repositorio.buscarPorNumeroSerie(normalizado)
                .orElseThrow(() -> new VehiculoNoEncontradoException(normalizado));
    }

    /**
     * Devuelve los vehículos activos cuya marca contiene el texto, sin distinguir mayúsculas.
     *
     * @param texto parte del nombre de la marca
     * @return vehículos encontrados (lista vacía si no hay)
     * @throws DatoInvalidoException si el texto está vacío
     */
    public List<Vehiculo> buscarPorMarca(String texto) throws DatoInvalidoException {
        if (texto == null || texto.isBlank()) {
            throw new DatoInvalidoException("marca", "Ingrese parte del nombre de la marca.");
        }
        return repositorio.buscarPorMarca(texto.trim());
    }

    /**
     * Registra un vehículo nuevo: normaliza sus textos, comprueba las reglas y que el número de
     * serie no esté repetido (RN01), y después lo guarda.
     *
     * @param vehiculo vehículo nuevo (sin id)
     * @return el vehículo guardado, con su id
     * @throws ExcepcionNegocio si no cumple una regla; en ese caso no se guarda nada
     */
    public Vehiculo registrar(Vehiculo vehiculo) throws ExcepcionNegocio {
        if (vehiculo.getId() != null) {
            throw new DatoInvalidoException("id", "Un vehículo nuevo no tiene id.");
        }
        // Orden: normalizar, validar (Template Method de Vehiculo), controlar duplicado y guardar.
        normalizar(vehiculo);
        vehiculo.validar();
        verificarNumeroSerieDisponible(vehiculo.getNumeroSerie(), null);
        return repositorio.guardar(vehiculo);
    }

    /**
     * Guarda los cambios de un vehículo existente después de comprobar las mismas reglas que
     * {@link #registrar(Vehiculo)}.
     *
     * @param vehiculo vehículo con su id y los datos nuevos
     * @return el vehículo guardado
     * @throws ExcepcionNegocio si no existe o no cumple una regla; en ese caso no se guarda nada
     */
    public Vehiculo modificar(Vehiculo vehiculo) throws ExcepcionNegocio {
        // Solo controla que exista (lanza VehiculoNoEncontradoException si no); el resultado no se usa.
        buscarPorId(vehiculo.getId());
        normalizar(vehiculo);
        vehiculo.validar();
        // Se excluye su propio id: conservar su número de serie no es un duplicado.
        verificarNumeroSerieDisponible(vehiculo.getNumeroSerie(), vehiculo.getId());
        return repositorio.guardar(vehiculo);
    }

    /**
     * Comprueba que ningún otro vehículo, activo o dado de baja, tenga el número de serie (RN01),
     * así la consola puede rechazar uno repetido apenas se escribe. Se ignoran los espacios
     * alrededor y las mayúsculas. Un número de serie vacío no se controla aquí: lo informa
     * {@link Vehiculo#validarNumeroSerie}.
     *
     * @param numeroSerie número de serie a controlar
     * @param excluirId   id del vehículo que se modifica, cuyo propio número de serie se permite;
     *                    {@code null} para un vehículo nuevo
     * @throws VehiculoDuplicadoException si otro vehículo ya lo tiene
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
     * Da de baja el vehículo en forma lógica (RN24); su número de serie sigue ocupado (RN01).
     *
     * @param id id del vehículo
     * @throws VehiculoNoEncontradoException si no hay un vehículo activo con ese id
     */
    public void darDeBaja(Long id) throws VehiculoNoEncontradoException {
        if (!repositorio.eliminar(id)) {
            throw new VehiculoNoEncontradoException(id);
        }
    }

    /**
     * Cuenta los vehículos activos por tipo, con todos los tipos presentes (0 si no hay) y en el
     * orden de los tipos.
     *
     * @return cantidad de vehículos por tipo
     */
    public Map<TipoVehiculo, Long> contarPorTipo() {
        Map<TipoVehiculo, Long> conteo = new EnumMap<>(TipoVehiculo.class);
        // Primero todos los tipos en 0, así aparecen también los que no tienen vehículos.
        for (TipoVehiculo tipo : TipoVehiculo.values()) {
            conteo.put(tipo, 0L);
        }
        // merge suma 1 al valor actual de la clave (Long::sum); 1L es un long que se convierte a Long.
        for (Vehiculo vehiculo : repositorio.listarTodos()) {
            conteo.merge(vehiculo.getTipo(), 1L, Long::sum);
        }
        return conteo;
    }

    /**
     * Cuenta los vehículos activos por condición, con todas las condiciones presentes (0 si no
     * hay) y en el orden de las condiciones; alimenta la página "Tipos de condición" del
     * {@code /admin} (S12).
     *
     * @return cantidad de vehículos por condición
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
     * Cuenta los vehículos activos por estado, con todos los estados presentes (0 si no hay) y en
     * el orden de los estados; alimenta la página "Tipos de estado" del {@code /admin} (S13).
     *
     * @return cantidad de vehículos por estado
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

    /**
     * Busca las marcas ofrecidas en el tipo cuyo nombre contiene el texto.
     *
     * @param tipo  tipo de vehículo
     * @param texto parte del nombre de la marca
     * @return marcas encontradas
     */
    public List<ElementoCatalogo> buscarMarcas(TipoVehiculo tipo, String texto) {
        return catalogo.buscarMarcas(tipo, texto);
    }

    /**
     * Lista los modelos de la marca en el tipo.
     *
     * @param marcaId id de la marca
     * @param tipo    tipo de vehículo
     * @return modelos de la marca
     */
    public List<ElementoCatalogo> listarModelos(int marcaId, TipoVehiculo tipo) {
        return catalogo.listarModelos(marcaId, tipo);
    }

    /**
     * Agrega un modelo a la marca en el tipo, para las marcas que no tienen cargado un modelo
     * adecuado.
     *
     * @param marcaId id de la marca
     * @param tipo    tipo de vehículo
     * @param nombre  nombre del modelo
     * @return id del modelo creado
     * @throws DatoInvalidoException si el nombre está vacío
     */
    public int crearModelo(int marcaId, TipoVehiculo tipo, String nombre) throws DatoInvalidoException {
        if (nombre == null || nombre.isBlank()) {
            throw new DatoInvalidoException("modelo", "El nombre del modelo es obligatorio.");
        }
        return catalogo.crearModelo(marcaId, tipo, nombre.trim());
    }

    /**
     * Recorta los textos y guarda el número de serie en mayúsculas, así RN01 no distingue
     * mayúsculas.
     *
     * @param vehiculo vehículo a normalizar (se modifica)
     */
    private static void normalizar(Vehiculo vehiculo) {
        if (vehiculo.getNumeroSerie() != null) {
            vehiculo.setNumeroSerie(vehiculo.getNumeroSerie().trim().toUpperCase());
        }
        if (vehiculo.getColor() != null) {
            vehiculo.setColor(vehiculo.getColor().trim());
        }
    }
}
