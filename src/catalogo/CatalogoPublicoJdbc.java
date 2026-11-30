package catalogo;

import modelo.Condicion;
import modelo.EstiloMotocicleta;
import modelo.TipoCabina;
import modelo.TipoCarroceria;
import modelo.TipoVehiculo;
import modelo.Traccion;
import modelo.Transmision;
import persistencia.ConexionBaseDatos;
import persistencia.FuenteConexiones;
import exception.PersistenciaException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Implementación de {@link CatalogoPublico} con JDBC puro; cada consulta es un {@code SELECT} de
 * solo lectura.
 *
 * <p>[Capa de datos] [Persistencia: PostgreSQL/JDBC] arma las sentencias con
 * {@link PreparedStatement} (los parámetros nunca se concatenan en el SQL, lo que evita la
 * inyección SQL) y cierra conexión, sentencia y resultado con try-with-resources.
 *
 * <p>[Polimorfismo] implementa la [Interfaz] {@link CatalogoPublico} y sobrescribe sus métodos.
 *
 * <p>[Patrón de diseño: Inyección de dependencias] recibe por constructor la
 * {@link FuenteConexiones} de la que obtiene las conexiones; las pruebas le pasan una conexión
 * dentro de una transacción que luego se revierte.
 *
 * <p>[Genéricos] el método privado {@link #consultar(String, Parametros, Mapeo)} es genérico: el
 * mismo código recorre el resultado y produce una lista de marcas o de vehículos según el
 * {@link Mapeo} que recibe.
 *
 * <p>[Excepciones] un {@link SQLException} se envuelve en {@link PersistenciaException} (no
 * chequeada), así la interfaz pública no obliga a la capa web a declararlo.
 */
public final class CatalogoPublicoJdbc implements CatalogoPublico {

    /** Condición SQL de marca visible (RN23, RN29): el frontoffice solo muestra marcas habilitadas, nunca las dadas de baja. */
    private static final String MARCA_VISIBLE = "ma.habilitada AND NOT ma.baja AND ma.logo_ruta IS NOT NULL";

    /** Consulta base de las marcas visibles; cada uso agrega su orden o su filtro por id. */
    private static final String MARCAS = "SELECT ma.id, ma.nombre, ma.logo_ruta FROM marca ma"
            + " WHERE " + MARCA_VISIBLE;

    /** Unidades disponibles de marcas habilitadas; cada consulta agrega su propio filtro y orden. */
    private static final String VEHICULOS = "SELECT ma.id AS marca_id, ma.nombre AS marca,"
            + " u.tipo_vehiculo_id, u.anio, u.color, u.kilometraje, u.precio, u.condicion, mo.nombre AS modelo,"
            // Cada subtipo guarda su transmisión en su propia tabla: se leen las tres con alias distintos.
            + " a.transmision AS a_transmision, a.carroceria,"
            + " c.transmision AS c_transmision, c.cabina, c.traccion,"
            + " m.transmision AS m_transmision, m.categoria_uso, m.cilindrada,"
            // Imagen web (S7, D27): la fila más reciente con orden 1, igual que RepositorioImagenesUnidadJdbc.
            + " (SELECT i.ruta FROM imagen_unidad i WHERE i.unidad_id = u.id AND i.orden = 1"
            + " ORDER BY i.id DESC LIMIT 1) AS imagen"
            + " FROM unidad u"
            + " JOIN modelo mo ON mo.id = u.modelo_id"
            + " JOIN marca ma ON ma.id = mo.marca_id"
            // LEFT JOIN: solo una de las tres tablas de subtipo tiene fila para cada unidad.
            + " LEFT JOIN automovil a ON a.unidad_id = u.id"
            + " LEFT JOIN camioneta c ON c.unidad_id = u.id"
            + " LEFT JOIN motocicleta m ON m.unidad_id = u.id"
            + " WHERE " + MARCA_VISIBLE
            + " AND NOT u.baja AND u.estado = 'DISPONIBLE'";

    /** Unidades disponibles de una marca (parámetro: id de marca), por modelo y año descendente. */
    private static final String VEHICULOS_DE_MARCA = VEHICULOS + " AND ma.id = ?"
            + " ORDER BY mo.nombre, u.anio DESC, u.id";

    /** Catálogo completo (L6), ordenado por marca, modelo y año descendente. */
    private static final String CATALOGO = VEHICULOS + " ORDER BY ma.nombre, ma.id, mo.nombre, u.anio DESC, u.id";

    /** Origen de las conexiones a la base. */
    private final FuenteConexiones fuente;

    /**
     * Crea el catálogo sobre las conexiones indicadas.
     *
     * @param fuente origen de las conexiones (las pruebas pasan una dentro de una transacción
     *               revertida)
     */
    public CatalogoPublicoJdbc(FuenteConexiones fuente) {
        this.fuente = fuente;
    }

    /** Crea el catálogo sobre la base configurada en {@code .env}. */
    public CatalogoPublicoJdbc() {
        // Referencia a método: ConexionBaseDatos::obtenerConexion cumple la interfaz FuenteConexiones.
        this(ConexionBaseDatos::obtenerConexion);
    }

    /** {@inheritDoc} */
    @Override
    public List<MarcaPublica> listarMarcasHabilitadas() {
        // Sin parámetros: la lambda vacía no carga nada en la sentencia.
        return consultar(MARCAS + " ORDER BY ma.nombre, ma.id", sentencia -> { }, CatalogoPublicoJdbc::marca);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<MarcaPublica> buscarMarcaHabilitada(int id) {
        return consultar(MARCAS + " AND ma.id = ?", sentencia -> sentencia.setInt(1, id),
                CatalogoPublicoJdbc::marca).stream().findFirst();
    }

    /** {@inheritDoc} */
    @Override
    public List<VehiculoPublico> listarVehiculosDisponibles(int marcaId) {
        return consultar(VEHICULOS_DE_MARCA, sentencia -> sentencia.setInt(1, marcaId),
                CatalogoPublicoJdbc::vehiculo);
    }

    /** {@inheritDoc} */
    @Override
    public List<VehiculoPublico> listarCatalogoDisponible() {
        return consultar(CATALOGO, sentencia -> { }, CatalogoPublicoJdbc::vehiculo);
    }

    /**
     * Carga los parámetros de una consulta.
     *
     * <p>[Interfaz] funcional privada: se implementa con una lambda en cada llamada.
     */
    @FunctionalInterface
    private interface Parametros {
        /**
         * Asigna los valores de los {@code ?} de la sentencia.
         *
         * @param sentencia sentencia ya preparada
         * @throws SQLException si falla la asignación
         */
        void cargar(PreparedStatement sentencia) throws SQLException;
    }

    /**
     * Convierte la fila actual en un valor.
     *
     * <p>[Interfaz] funcional privada y [Genéricos]: {@code T} es el tipo que produce (marca o
     * vehículo).
     *
     * @param <T> tipo del valor que se arma con cada fila
     */
    @FunctionalInterface
    private interface Mapeo<T> {
        /**
         * Arma un valor con la fila actual del resultado.
         *
         * @param fila resultado posicionado en la fila a leer
         * @return el valor armado
         * @throws SQLException si falla la lectura de una columna
         */
        T mapear(ResultSet fila) throws SQLException;
    }

    /**
     * Ejecuta una consulta y convierte cada fila con {@code mapeo}.
     *
     * <p>[Genéricos] {@code <T>} se deduce del {@link Mapeo} recibido.
     *
     * @param <T>        tipo de cada elemento del resultado
     * @param sql        sentencia {@code SELECT}
     * @param parametros carga los parámetros de la sentencia
     * @param mapeo      convierte cada fila en un elemento
     * @return [Colecciones] la lista de elementos, en el orden de la consulta
     * @throws PersistenciaException si falla el acceso a la base
     */
    private <T> List<T> consultar(String sql, Parametros parametros, Mapeo<T> mapeo) {
        List<T> resultado = new ArrayList<>();
        // try-with-resources: cierra conexión, sentencia y resultado aunque ocurra un error.
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            parametros.cargar(sentencia);
            try (ResultSet fila = sentencia.executeQuery()) {
                while (fila.next()) {
                    resultado.add(mapeo.mapear(fila));
                }
            }
        } catch (SQLException e) {
            // Se envuelve en una excepción no chequeada propia, conservando la causa original.
            throw new PersistenciaException("Could not read the public catalog", e);
        }
        return resultado;
    }

    /**
     * Arma una {@link MarcaPublica} con la fila actual.
     *
     * @param fila fila de la consulta {@link #MARCAS}
     * @return la marca
     * @throws SQLException si falla la lectura de una columna
     */
    private static MarcaPublica marca(ResultSet fila) throws SQLException {
        return new MarcaPublica(fila.getInt("id"), fila.getString("nombre"), fila.getString("logo_ruta"));
    }

    /**
     * Arma un {@link VehiculoPublico} con la fila actual.
     *
     * @param fila fila de la consulta {@link #VEHICULOS}
     * @return la unidad, con null en los campos que no corresponden a su tipo
     * @throws SQLException si falla la lectura de una columna
     */
    private static VehiculoPublico vehiculo(ResultSet fila) throws SQLException {
        TipoVehiculo tipo = TipoVehiculo.desdeId(fila.getInt("tipo_vehiculo_id"));
        // Switch de expresión: toma la transmisión de la tabla del subtipo real de la unidad.
        String transmision = switch (tipo) {
            case AUTOMOVIL -> fila.getString("a_transmision");
            case CAMIONETA -> fila.getString("c_transmision");
            case MOTOCICLETA -> fila.getString("m_transmision");
        };
        // getInt devuelve 0 para un NULL de SQL; wasNull() permite distinguirlo y usar null.
        int cilindrada = fila.getInt("cilindrada");
        Integer cilindradaONula = fila.wasNull() ? null : cilindrada;
        return new VehiculoPublico(fila.getInt("marca_id"), fila.getString("marca"), tipo,
                fila.getString("modelo"), fila.getInt("anio"), fila.getString("color"),
                Condicion.valueOf(fila.getString("condicion")), fila.getInt("kilometraje"),
                fila.getBigDecimal("precio"), enumONulo(Transmision.class, transmision),
                enumONulo(TipoCarroceria.class, fila.getString("carroceria")),
                enumONulo(TipoCabina.class, fila.getString("cabina")),
                traccionONula(fila.getString("traccion")),
                enumONulo(EstiloMotocicleta.class, fila.getString("categoria_uso")),
                cilindradaONula, fila.getString("imagen"));
    }

    /**
     * Convierte el valor guardado de tracción en su constante.
     *
     * @param valorBase valor de la columna {@code traccion}, o null
     * @return la tracción, o null si el valor es null o desconocido (filas anteriores a D11)
     */
    private static Traccion traccionONula(String valorBase) {
        if (valorBase == null) {
            return null;
        }
        try {
            return Traccion.desdeValorBase(valorBase);
        } catch (IllegalArgumentException e) {
            // Valor que no corresponde a ninguna constante: se muestra como "sin dato".
            return null;
        }
    }

    /**
     * Convierte el nombre guardado en la constante del enum; un null o un valor desconocido (filas
     * anteriores a D11) da null.
     *
     * <p>[Genéricos] {@code <E extends Enum<E>>} limita {@code E} a tipos enum, así el mismo método
     * sirve para {@link Transmision}, {@link TipoCarroceria}, {@link TipoCabina} y
     * {@link EstiloMotocicleta}; {@code Class<E>} le dice a {@link Enum#valueOf} qué enum buscar.
     *
     * @param <E>   tipo del enum
     * @param tipo  clase del enum
     * @param valor nombre de la constante, o null
     * @return la constante, o null
     */
    private static <E extends Enum<E>> E enumONulo(Class<E> tipo, String valor) {
        if (valor == null) {
            return null;
        }
        try {
            return Enum.valueOf(tipo, valor);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
