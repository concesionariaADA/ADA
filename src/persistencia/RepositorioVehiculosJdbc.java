package persistencia;

import exception.PersistenciaException;

import modelo.Automovil;
import modelo.Camioneta;
import modelo.Condicion;
import modelo.EstadoUnidad;
import modelo.EstiloMotocicleta;
import modelo.Motocicleta;
import modelo.TipoCabina;
import modelo.TipoCarroceria;
import modelo.TipoVehiculo;
import modelo.Traccion;
import modelo.Transmision;
import modelo.Vehiculo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Implementación de {@link RepositorioVehiculos} con JDBC puro. Un vehículo es una fila de
 * {@code unidad} más la fila de la tabla de su subtipo ({@code automovil}, {@code camioneta} o
 * {@code motocicleta}, RN16); las dos se escriben en una misma transacción.
 *
 * <p>[Capa de datos] [Persistencia: PostgreSQL/JDBC] {@link PreparedStatement} con parámetros,
 * try-with-resources para cerrar conexiones, sentencias y resultados, y transacciones manuales
 * con {@code commit}/{@code rollback}.
 *
 * <p>[Patrón de diseño: Repository/DAO] oculta el SQL del stock detrás de
 * {@link RepositorioVehiculos}. [Patrón de diseño: Inyección de dependencias] recibe la
 * {@link FuenteConexiones} por el constructor.
 *
 * <p>[Polimorfismo] [Herencia] al leer ({@link #mapear(ResultSet)}) crea la subclase de
 * {@link Vehiculo} que corresponde al tipo de la fila; al escribir
 * ({@code escribirSubtipo}) elige la tabla según la subclase real del objeto.
 *
 * <p>[Genéricos] {@link #enumONulo(Class, String)} es un método genérico que sirve para
 * cualquier enum. [Colecciones] los listados se arman en un {@link ArrayList}.
 *
 * <p>[Excepciones] toda {@link SQLException} se informa como {@link PersistenciaException}.
 */
public final class RepositorioVehiculosJdbc implements RepositorioVehiculos {

    // Consulta base del stock: la unidad con su modelo y marca, y las columnas de las tres tablas
    // de subtipo. Se usan LEFT JOIN porque cada unidad tiene fila en una sola de ellas (las otras
    // columnas quedan en NULL). Los alias a_/c_/m_ distinguen la transmisión de cada subtipo.
    // Solo trae unidades activas (baja lógica, RN24).
    private static final String SELECCION = "SELECT u.id, u.numero_serie, u.modelo_id,"
            + " u.tipo_vehiculo_id, u.anio, u.color, u.kilometraje, u.precio, u.condicion, u.estado,"
            + " mo.nombre AS modelo, ma.nombre AS marca,"
            + " a.transmision AS a_transmision, a.carroceria,"
            + " c.transmision AS c_transmision, c.cabina, c.traccion,"
            + " m.transmision AS m_transmision, m.categoria_uso, m.cilindrada"
            + " FROM unidad u"
            + " JOIN modelo mo ON mo.id = u.modelo_id"
            + " JOIN marca ma ON ma.id = mo.marca_id"
            + " LEFT JOIN automovil a ON a.unidad_id = u.id"
            + " LEFT JOIN camioneta c ON c.unidad_id = u.id"
            + " LEFT JOIN motocicleta m ON m.unidad_id = u.id"
            + " WHERE NOT u.baja";

    // Orden de los listados: por id (orden de alta).
    private static final String ORDEN = " ORDER BY u.id";

    // Alta de la fila común; RETURNING id devuelve el id generado por la base.
    private static final String INSERTAR_UNIDAD = "INSERT INTO unidad (numero_serie, modelo_id,"
            + " tipo_vehiculo_id, anio, color, kilometraje, precio, condicion, estado)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id";

    // Modificación de la fila común; solo si la unidad sigue activa (no dada de baja).
    private static final String ACTUALIZAR_UNIDAD = "UPDATE unidad SET numero_serie = ?, modelo_id = ?,"
            + " tipo_vehiculo_id = ?, anio = ?, color = ?, kilometraje = ?, precio = ?, condicion = ?,"
            + " estado = ? WHERE id = ? AND NOT baja";

    /** Origen de las conexiones JDBC (inyectado por el constructor). */
    private final FuenteConexiones fuente;

    /**
     * Crea el repositorio con la fuente de conexiones indicada.
     *
     * @param fuente de dónde obtener las conexiones (en los tests, una transacción que se deshace)
     */
    public RepositorioVehiculosJdbc(FuenteConexiones fuente) {
        this.fuente = fuente;
    }

    /** Crea el repositorio usando la base de datos configurada en {@code .env}. */
    public RepositorioVehiculosJdbc() {
        this(ConexionBaseDatos::obtenerConexion);
    }

    /**
     * {@inheritDoc}
     *
     * <p>La fila de {@code unidad} y la de su subtipo se escriben en una sola transacción: o se
     * guardan las dos, o ninguna.
     *
     * @throws PersistenciaException si falla la base de datos o, en una modificación, no existe
     *                               un vehículo activo con ese id
     */
    @Override
    public Vehiculo guardar(Vehiculo vehiculo) {
        try (Connection conexion = fuente.abrir()) {
            // Transacción manual: nada se confirma hasta commit().
            conexion.setAutoCommit(false);
            try {
                // Sin id todavía es un alta; con id, una modificación.
                if (vehiculo.getId() == null) {
                    insertar(conexion, vehiculo);
                } else {
                    actualizar(conexion, vehiculo);
                }
                conexion.commit();
                return vehiculo;
            } catch (SQLException | RuntimeException e) {
                // Cualquier error deshace lo escrito en las dos tablas y se relanza.
                conexion.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Could not save the vehicle", e);
        }
    }

    /**
     * Inserta la fila de {@code unidad}, asigna al vehículo el id generado y luego inserta la
     * fila del subtipo.
     *
     * @param conexion conexión de la transacción en curso
     * @param vehiculo vehículo a insertar (recibe su id)
     * @throws SQLException si falla alguna sentencia
     */
    private static void insertar(Connection conexion, Vehiculo vehiculo) throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(INSERTAR_UNIDAD)) {
            cargarUnidad(sentencia, vehiculo);
            // El INSERT ... RETURNING devuelve una fila con el id nuevo.
            try (ResultSet fila = sentencia.executeQuery()) {
                fila.next();
                vehiculo.setId(fila.getLong(1));
            }
        }
        escribirSubtipo(conexion, vehiculo, true);
    }

    /**
     * Actualiza la fila de {@code unidad} y la de su subtipo.
     *
     * @param conexion conexión de la transacción en curso
     * @param vehiculo vehículo con los datos nuevos
     * @throws SQLException si no hay un vehículo activo con ese id o falla una sentencia
     */
    private static void actualizar(Connection conexion, Vehiculo vehiculo) throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(ACTUALIZAR_UNIDAD)) {
            cargarUnidad(sentencia, vehiculo);
            // El parámetro 10 es el id del WHERE.
            sentencia.setLong(10, vehiculo.getId());
            // Debe modificarse exactamente una fila; si no, el vehículo no existe o está dado de baja.
            if (sentencia.executeUpdate() != 1) {
                throw new SQLException("No active vehicle with id " + vehiculo.getId());
            }
        }
        escribirSubtipo(conexion, vehiculo, false);
    }

    /**
     * Carga los nueve parámetros comunes de {@code unidad}, en el mismo orden del INSERT y del
     * UPDATE. Los enums se guardan por su nombre ({@code name()}).
     *
     * @param sentencia sentencia a completar
     * @param vehiculo  vehículo de donde se toman los valores
     * @throws SQLException si falla la carga de un parámetro
     */
    private static void cargarUnidad(PreparedStatement sentencia, Vehiculo vehiculo) throws SQLException {
        sentencia.setString(1, vehiculo.getNumeroSerie());
        // [Wrapper] los getters numéricos devuelven Integer; setInt los desenvuelve (unboxing).
        sentencia.setInt(2, vehiculo.getModeloId());
        sentencia.setInt(3, vehiculo.getTipo().getId());
        sentencia.setInt(4, vehiculo.getAnio());
        sentencia.setString(5, vehiculo.getColor());
        sentencia.setInt(6, vehiculo.getKilometraje());
        sentencia.setBigDecimal(7, vehiculo.getPrecio());
        sentencia.setString(8, vehiculo.getCondicion().name());
        sentencia.setString(9, vehiculo.getEstado().name());
    }

    /**
     * Inserta o actualiza la fila del subtipo; la transmisión se guarda allí (RN10).
     *
     * @param conexion conexión de la transacción en curso
     * @param vehiculo vehículo ya con id
     * @param nuevo    {@code true} para INSERT, {@code false} para UPDATE
     * @throws SQLException si falla la sentencia
     */
    private static void escribirSubtipo(Connection conexion, Vehiculo vehiculo, boolean nuevo)
            throws SQLException {
        // [Polimorfismo] elige la tabla según la subclase real del vehículo. En los dos casos el
        // id de la unidad es el último parámetro, para cargar los valores con el mismo código.
        String sql;
        if (vehiculo instanceof Automovil) {
            sql = nuevo ? "INSERT INTO automovil (transmision, carroceria, unidad_id) VALUES (?, ?, ?)"
                    : "UPDATE automovil SET transmision = ?, carroceria = ? WHERE unidad_id = ?";
        } else if (vehiculo instanceof Camioneta) {
            sql = nuevo ? "INSERT INTO camioneta (transmision, cabina, traccion, unidad_id) VALUES (?, ?, ?, ?)"
                    : "UPDATE camioneta SET transmision = ?, cabina = ?, traccion = ? WHERE unidad_id = ?";
        } else {
            sql = nuevo ? "INSERT INTO motocicleta (transmision, categoria_uso, cilindrada, unidad_id)"
                    + " VALUES (?, ?, ?, ?)"
                    : "UPDATE motocicleta SET transmision = ?, categoria_uso = ?, cilindrada = ?"
                    + " WHERE unidad_id = ?";
        }
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.setString(1, vehiculo.getTransmision().name());
            // Índice del próximo parámetro: depende de cuántas columnas propias tiene el subtipo.
            int siguiente = 2;
            if (vehiculo instanceof Automovil auto) {
                sentencia.setString(siguiente++, nombre(auto.getCarroceria()));
            } else if (vehiculo instanceof Camioneta camioneta) {
                sentencia.setString(siguiente++, nombre(camioneta.getCabina()));
                sentencia.setString(siguiente++, camioneta.getTraccion().getValorBase());
            } else {
                // Casteo (downcasting): si no es automóvil ni camioneta, es motocicleta.
                Motocicleta moto = (Motocicleta) vehiculo;
                sentencia.setString(siguiente++, nombre(moto.getEstilo()));
                sentencia.setInt(siguiente++, moto.getCilindrada());
            }
            sentencia.setLong(siguiente, vehiculo.getId());
            sentencia.executeUpdate();
        }
    }

    /**
     * {@inheritDoc}
     *
     * @throws PersistenciaException si falla la consulta
     */
    @Override
    public Optional<Vehiculo> buscarPorId(Long id) {
        // La lambda implementa Parametros: carga el id en el único "?" de la consulta.
        List<Vehiculo> encontrados = consultar(SELECCION + " AND u.id = ?", sentencia -> sentencia.setLong(1, id));
        return encontrados.stream().findFirst();
    }

    /**
     * {@inheritDoc}
     *
     * @throws PersistenciaException si falla la consulta
     */
    @Override
    public List<Vehiculo> listarTodos() {
        // Sin parámetros: la lambda no carga nada.
        return consultar(SELECCION + ORDEN, sentencia -> { });
    }

    /**
     * {@inheritDoc}
     *
     * @throws PersistenciaException si falla la consulta
     */
    @Override
    public List<Vehiculo> buscarPorMarca(String texto) {
        // ILIKE sin distinguir mayúsculas; el texto se escapa para buscarlo literalmente.
        return consultar(SELECCION + " AND ma.nombre ILIKE ?" + ORDEN,
                sentencia -> sentencia.setString(1, "%" + CatalogoVehiculosJdbc.escaparLike(texto) + "%"));
    }

    /**
     * {@inheritDoc}
     *
     * @throws PersistenciaException si falla la consulta
     */
    @Override
    public Optional<Vehiculo> buscarPorNumeroSerie(String numeroSerie) {
        // upper() en los dos lados: comparación exacta sin distinguir mayúsculas.
        List<Vehiculo> encontrados = consultar(SELECCION + " AND upper(u.numero_serie) = upper(?)",
                sentencia -> sentencia.setString(1, numeroSerie.trim()));
        return encontrados.stream().findFirst();
    }

    /**
     * {@inheritDoc}
     *
     * @throws PersistenciaException si falla la base de datos
     */
    @Override
    public boolean eliminar(Long id) {
        // Baja lógica (RN24): marca la unidad con baja = true en lugar de borrar la fila.
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(
                     "UPDATE unidad SET baja = true WHERE id = ? AND NOT baja")) {
            sentencia.setLong(1, id);
            return sentencia.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new PersistenciaException("Could not delete the vehicle", e);
        }
    }

    /**
     * {@inheritDoc}
     *
     * @throws PersistenciaException si falla la consulta
     */
    @Override
    public boolean existeNumeroSerie(String numeroSerie, Long excluirId) {
        // Busca en todas las unidades, también las dadas de baja (RN01). IS DISTINCT FROM trata
        // bien el NULL: si excluirId es null, ninguna fila se excluye.
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(
                     "SELECT 1 FROM unidad WHERE upper(numero_serie) = upper(?) AND id IS DISTINCT FROM ?")) {
            sentencia.setString(1, numeroSerie.trim());
            // [Wrapper] un Long null no se puede pasar a setLong: se usa setNull con el tipo SQL.
            if (excluirId == null) {
                sentencia.setNull(2, Types.BIGINT);
            } else {
                sentencia.setLong(2, excluirId);
            }
            try (ResultSet fila = sentencia.executeQuery()) {
                return fila.next();
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Could not check the serial number", e);
        }
    }

    /**
     * Carga los parámetros de una consulta.
     *
     * <p>[Interfaz] interfaz funcional privada: se implementa con lambdas en cada búsqueda. Se
     * define aquí porque {@code Consumer} no permite lanzar {@link SQLException}.
     */
    @FunctionalInterface
    private interface Parametros {
        /**
         * Asigna los valores de los {@code ?} de la sentencia.
         *
         * @param sentencia sentencia a completar
         * @throws SQLException si falla la carga de un parámetro
         */
        void cargar(PreparedStatement sentencia) throws SQLException;
    }

    /**
     * Ejecuta una consulta de vehículos y convierte cada fila en un {@link Vehiculo}.
     *
     * @param sql        consulta (basada en {@code SELECCION})
     * @param parametros carga los valores de sus parámetros
     * @return vehículos leídos (lista vacía si no hay)
     * @throws PersistenciaException si falla la consulta
     */
    private List<Vehiculo> consultar(String sql, Parametros parametros) {
        List<Vehiculo> vehiculos = new ArrayList<>();
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            parametros.cargar(sentencia);
            try (ResultSet fila = sentencia.executeQuery()) {
                while (fila.next()) {
                    vehiculos.add(mapear(fila));
                }
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Could not read the stock", e);
        }
        return vehiculos;
    }

    /**
     * Construye la subclase que corresponde al tipo de vehículo de la fila (lectura polimórfica)
     * y completa sus datos comunes y propios.
     *
     * @param fila fila actual del {@link ResultSet}
     * @return automóvil, camioneta o motocicleta, según la fila
     * @throws SQLException si falla la lectura de una columna
     */
    private static Vehiculo mapear(ResultSet fila) throws SQLException {
        TipoVehiculo tipo = TipoVehiculo.desdeId(fila.getInt("tipo_vehiculo_id"));
        Vehiculo vehiculo;
        String transmision;
        // switch con flechas sobre el enum: cada caso crea su subclase y lee sus columnas propias.
        switch (tipo) {
            case AUTOMOVIL -> {
                Automovil auto = new Automovil();
                auto.setCarroceria(enumONulo(TipoCarroceria.class, fila.getString("carroceria")));
                transmision = fila.getString("a_transmision");
                vehiculo = auto;
            }
            case CAMIONETA -> {
                Camioneta camioneta = new Camioneta();
                camioneta.setCabina(enumONulo(TipoCabina.class, fila.getString("cabina")));
                String traccion = fila.getString("traccion");
                camioneta.setTraccion(traccion == null ? null : Traccion.desdeValorBase(traccion));
                transmision = fila.getString("c_transmision");
                vehiculo = camioneta;
            }
            default -> {
                Motocicleta moto = new Motocicleta();
                moto.setEstilo(enumONulo(EstiloMotocicleta.class, fila.getString("categoria_uso")));
                // [Wrapper] getInt devuelve 0 si la columna es NULL; wasNull() lo distingue y se
                // guarda null en el Integer en lugar de 0.
                int cilindrada = fila.getInt("cilindrada");
                moto.setCilindrada(fila.wasNull() ? null : Integer.valueOf(cilindrada));
                transmision = fila.getString("m_transmision");
                vehiculo = moto;
            }
        }
        // Datos comunes a todos los tipos (heredados de Vehiculo).
        vehiculo.setId(fila.getLong("id"));
        vehiculo.setNumeroSerie(fila.getString("numero_serie"));
        vehiculo.setModeloId(fila.getInt("modelo_id"));
        vehiculo.setMarca(fila.getString("marca"));
        vehiculo.setModelo(fila.getString("modelo"));
        vehiculo.setAnio(fila.getInt("anio"));
        vehiculo.setColor(fila.getString("color"));
        vehiculo.setKilometraje(fila.getInt("kilometraje"));
        vehiculo.setPrecio(fila.getBigDecimal("precio"));
        vehiculo.setCondicion(Condicion.valueOf(fila.getString("condicion")));
        vehiculo.setEstado(EstadoUnidad.valueOf(fila.getString("estado")));
        vehiculo.setTransmision(enumONulo(Transmision.class, transmision));
        return vehiculo;
    }

    /**
     * Conversión genérica del nombre guardado a su constante de enum; {@code null} o un valor
     * desconocido (filas cargadas antes de que existieran las listas de D11) devuelve
     * {@code null}.
     *
     * <p>[Genéricos] {@code <E extends Enum<E>>} acepta cualquier tipo enum; el parámetro
     * {@code Class<E>} indica cuál.
     *
     * @param <E>   tipo enum de destino
     * @param tipo  clase del enum (por ejemplo {@code Transmision.class})
     * @param valor nombre guardado en la base, o {@code null}
     * @return la constante, o {@code null} si el valor es nulo o desconocido
     */
    static <E extends Enum<E>> E enumONulo(Class<E> tipo, String valor) {
        if (valor == null) {
            return null;
        }
        try {
            return Enum.valueOf(tipo, valor);
        } catch (IllegalArgumentException e) {
            // valueOf lanza IllegalArgumentException si el nombre no es una constante del enum.
            return null;
        }
    }

    /**
     * Devuelve el nombre de la constante, o {@code null} si el valor es {@code null}.
     *
     * @param valor constante de cualquier enum, o {@code null}
     * @return su nombre, o {@code null}
     */
    private static String nombre(Enum<?> valor) {
        return valor == null ? null : valor.name();
    }
}
