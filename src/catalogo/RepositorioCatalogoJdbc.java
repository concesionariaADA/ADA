package catalogo;

import persistencia.ConexionBaseDatos;
import persistencia.FuenteConexiones;

import java.sql.Array;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementación de {@link RepositorioCatalogo} con JDBC puro: cada lista sale de una única
 * consulta.
 *
 * <p>[Capa de datos] [Persistencia: PostgreSQL/JDBC] [Polimorfismo] implementa la [Interfaz]
 * {@link RepositorioCatalogo}. [Patrón de diseño: Inyección de dependencias] recibe la
 * {@link FuenteConexiones} por constructor.
 */
public final class RepositorioCatalogoJdbc implements RepositorioCatalogo {

    /**
     * Marcas con sus tipos. {@code array_agg} junta en un arreglo de PostgreSQL los nombres de los
     * tipos de cada marca; {@code FILTER} descarta el null del LEFT JOIN y {@code COALESCE} deja un
     * arreglo vacío para una marca sin tipos.
     */
    private static final String CONSULTA_MARCAS = "SELECT m.id, m.make_id_vpic, m.nombre, m.habilitada, m.baja,"
            + " m.logo_ruta,"
            + " COALESCE(array_agg(t.nombre ORDER BY t.id) FILTER (WHERE t.id IS NOT NULL),"
            + " ARRAY[]::varchar[]) AS tipos"
            + " FROM marca m"
            + " LEFT JOIN marca_tipo_vehiculo mt ON mt.marca_id = m.id"
            + " LEFT JOIN tipo_vehiculo t ON t.id = mt.tipo_vehiculo_id"
            + " GROUP BY m.id"
            + " ORDER BY m.nombre, m.id";

    /** Tipos de vehículo con dos subconsultas que cuentan sus marcas y modelos sin baja. */
    private static final String CONSULTA_TIPOS = "SELECT t.id, t.nombre, t.tipo_vpic,"
            + " (SELECT count(*) FROM marca_tipo_vehiculo mt JOIN marca m ON m.id = mt.marca_id"
            + "   WHERE mt.tipo_vehiculo_id = t.id AND NOT m.baja) AS marcas,"
            + " (SELECT count(*) FROM modelo mo WHERE mo.tipo_vehiculo_id = t.id AND NOT mo.baja) AS modelos"
            + " FROM tipo_vehiculo t"
            + " ORDER BY t.id";

    /** Modelos con el nombre de su marca y de su tipo. */
    private static final String CONSULTA_MODELOS = "SELECT mo.id, mo.model_id_vpic, mo.nombre, mo.baja,"
            + " m.nombre AS marca, t.nombre AS tipo"
            + " FROM modelo mo"
            + " JOIN marca m ON m.id = mo.marca_id"
            + " JOIN tipo_vehiculo t ON t.id = mo.tipo_vehiculo_id"
            + " ORDER BY m.nombre, mo.nombre, t.id, mo.id";

    /** Origen de las conexiones a la base. */
    private final FuenteConexiones fuente;

    /** Crea el repositorio sobre la base configurada en {@code .env}. */
    public RepositorioCatalogoJdbc() {
        this(ConexionBaseDatos::obtenerConexion);
    }

    /**
     * Crea el repositorio sobre las conexiones indicadas.
     *
     * @param fuente origen de las conexiones (las pruebas pasan una dentro de una transacción que
     *               luego se revierte)
     */
    public RepositorioCatalogoJdbc(FuenteConexiones fuente) {
        this.fuente = fuente;
    }

    /** {@inheritDoc} */
    @Override
    public List<Marca> listarMarcas() throws SQLException {
        List<Marca> marcas = new ArrayList<>();
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(CONSULTA_MARCAS);
             ResultSet fila = sentencia.executeQuery()) {
            while (fila.next()) {
                Integer makeIdVpic = enteroONulo(fila, "make_id_vpic");
                // La columna "tipos" es un arreglo SQL: se convierte a String[] y luego se libera.
                Array tipos = fila.getArray("tipos");
                List<String> nombresTipos;
                try {
                    nombresTipos = List.of((String[]) tipos.getArray());
                } finally {
                    tipos.free();
                }
                marcas.add(new Marca(fila.getInt("id"), makeIdVpic, fila.getString("nombre"),
                        nombresTipos, fila.getBoolean("habilitada"), fila.getBoolean("baja"),
                        fila.getString("logo_ruta")));
            }
        }
        return marcas;
    }

    /** {@inheritDoc} */
    @Override
    public List<TipoVehiculo> listarTiposVehiculo() throws SQLException {
        List<TipoVehiculo> tipos = new ArrayList<>();
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(CONSULTA_TIPOS);
             ResultSet fila = sentencia.executeQuery()) {
            while (fila.next()) {
                tipos.add(new TipoVehiculo(fila.getInt("id"), fila.getString("nombre"),
                        fila.getString("tipo_vpic"), fila.getLong("marcas"), fila.getLong("modelos")));
            }
        }
        return tipos;
    }

    /** {@inheritDoc} */
    @Override
    public List<Modelo> listarModelos() throws SQLException {
        List<Modelo> modelos = new ArrayList<>();
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(CONSULTA_MODELOS);
             ResultSet fila = sentencia.executeQuery()) {
            while (fila.next()) {
                modelos.add(new Modelo(fila.getInt("id"), enteroONulo(fila, "model_id_vpic"),
                        fila.getString("nombre"), fila.getString("marca"), fila.getString("tipo"),
                        fila.getBoolean("baja")));
            }
        }
        return modelos;
    }

    /**
     * Lee una columna entera que admite NULL.
     *
     * <p>[Wrapper] devuelve {@link Integer} porque {@code getInt} da 0 para un NULL de SQL;
     * {@code wasNull()} permite devolver null en ese caso.
     *
     * @param fila    fila actual
     * @param columna nombre de la columna
     * @return el valor, o null si la columna es NULL
     * @throws SQLException si falla la lectura
     */
    private static Integer enteroONulo(ResultSet fila, String columna) throws SQLException {
        int valor = fila.getInt(columna);
        return fila.wasNull() ? null : valor;
    }
}
