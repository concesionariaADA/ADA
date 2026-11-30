package persistencia;

import exception.PersistenciaException;

import modelo.TipoVehiculo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementación de {@link CatalogoVehiculos} con JDBC puro sobre las tablas {@code marca},
 * {@code marca_tipo_vehiculo} y {@code modelo}.
 *
 * <p>[Capa de datos] [Persistencia: PostgreSQL/JDBC] cada operación abre una conexión con
 * {@link FuenteConexiones}, usa {@link PreparedStatement} con parámetros {@code ?} (evita la
 * inyección SQL) y cierra todo con try-with-resources.
 *
 * <p>[Polimorfismo] implementa y sobrescribe los métodos de la interfaz {@link CatalogoVehiculos}.
 *
 * <p>[Patrón de diseño: Repository/DAO] encapsula el SQL del catálogo detrás de una interfaz.
 *
 * <p>[Patrón de diseño: Inyección de dependencias] recibe la {@link FuenteConexiones} por el
 * constructor; los tests le pasan una conexión dentro de una transacción que se deshace.
 *
 * <p>[Excepciones] convierte la {@link SQLException} verificada en la excepción propia no
 * verificada {@link PersistenciaException}.
 *
 * <p>[Colecciones] arma un {@link ArrayList} con las filas leídas.
 */
public final class CatalogoVehiculosJdbc implements CatalogoVehiculos {

    // Marcas activas ofrecidas en el tipo (tabla puente marca_tipo_vehiculo) cuyo nombre coincide
    // con el patrón; ILIKE compara sin distinguir mayúsculas. Se ordena también por id para que el
    // orden sea estable entre nombres repetidos.
    private static final String CONSULTA_MARCAS = "SELECT m.id, m.nombre FROM marca m"
            + " JOIN marca_tipo_vehiculo mt ON mt.marca_id = m.id"
            + " WHERE mt.tipo_vehiculo_id = ? AND NOT m.baja AND m.nombre ILIKE ?"
            + " ORDER BY m.nombre, m.id";

    // Modelos activos (no dados de baja) de una marca para un tipo de vehículo.
    private static final String CONSULTA_MODELOS = "SELECT id, nombre FROM modelo"
            + " WHERE marca_id = ? AND tipo_vehiculo_id = ? AND NOT baja"
            + " ORDER BY nombre, id";

    // Inserta el modelo y, con RETURNING, devuelve en la misma sentencia el id generado.
    private static final String INSERTAR_MODELO =
            "INSERT INTO modelo (nombre, marca_id, tipo_vehiculo_id) VALUES (?, ?, ?) RETURNING id";

    /** Origen de las conexiones JDBC (inyectado por el constructor). */
    private final FuenteConexiones fuente;

    /**
     * Crea el catálogo con la fuente de conexiones indicada.
     *
     * @param fuente de dónde obtener las conexiones (en los tests, una transacción que se deshace)
     */
    public CatalogoVehiculosJdbc(FuenteConexiones fuente) {
        this.fuente = fuente;
    }

    /** Crea el catálogo usando la base de datos configurada en {@code .env}. */
    public CatalogoVehiculosJdbc() {
        // Referencia a método: ConexionBaseDatos::obtenerConexion implementa la interfaz funcional.
        this(ConexionBaseDatos::obtenerConexion);
    }

    /**
     * {@inheritDoc}
     *
     * @throws PersistenciaException si falla la consulta a la base de datos
     */
    @Override
    public List<ElementoCatalogo> buscarMarcas(TipoVehiculo tipo, String texto) {
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(CONSULTA_MARCAS)) {
            sentencia.setInt(1, tipo.getId());
            // "%texto%" busca el texto en cualquier parte del nombre; antes se escapan los comodines.
            sentencia.setString(2, "%" + escaparLike(texto) + "%");
            return leer(sentencia);
        } catch (SQLException e) {
            throw new PersistenciaException("Could not search brands", e);
        }
    }

    /**
     * {@inheritDoc}
     *
     * @throws PersistenciaException si falla la consulta a la base de datos
     */
    @Override
    public List<ElementoCatalogo> listarModelos(int marcaId, TipoVehiculo tipo) {
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(CONSULTA_MODELOS)) {
            sentencia.setInt(1, marcaId);
            sentencia.setInt(2, tipo.getId());
            return leer(sentencia);
        } catch (SQLException e) {
            throw new PersistenciaException("Could not list models", e);
        }
    }

    /**
     * {@inheritDoc}
     *
     * @throws PersistenciaException si falla el alta (por ejemplo, la marca no se ofrece en ese
     *                               tipo y la base rechaza la fila)
     */
    @Override
    public int crearModelo(int marcaId, TipoVehiculo tipo, String nombre) {
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(INSERTAR_MODELO)) {
            sentencia.setString(1, nombre.trim());
            sentencia.setInt(2, marcaId);
            sentencia.setInt(3, tipo.getId());
            // Por el RETURNING id, el INSERT devuelve una fila: se ejecuta como consulta.
            try (ResultSet fila = sentencia.executeQuery()) {
                fila.next();
                return fila.getInt(1);
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Could not create the model", e);
        }
    }

    /**
     * Ejecuta la consulta y convierte cada fila ({@code id}, {@code nombre}) en un
     * {@link ElementoCatalogo}.
     *
     * @param sentencia consulta ya preparada con sus parámetros
     * @return elementos leídos, en el orden de la consulta
     * @throws SQLException si falla la consulta
     */
    private static List<ElementoCatalogo> leer(PreparedStatement sentencia) throws SQLException {
        List<ElementoCatalogo> elementos = new ArrayList<>();
        try (ResultSet fila = sentencia.executeQuery()) {
            // Recorre el ResultSet fila por fila hasta que no queden más.
            while (fila.next()) {
                elementos.add(new ElementoCatalogo(fila.getInt("id"), fila.getString("nombre")));
            }
        }
        return elementos;
    }

    /**
     * Escapa los comodines de LIKE ({@code %}, {@code _} y la barra invertida) para que el texto
     * del usuario se busque literalmente.
     *
     * @param texto texto ingresado; {@code null} se trata como vacío
     * @return texto recortado y escapado
     */
    static String escaparLike(String texto) {
        // Primero se escapa la barra invertida, porque es el carácter de escape de los otros dos.
        return (texto == null ? "" : texto.trim())
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
