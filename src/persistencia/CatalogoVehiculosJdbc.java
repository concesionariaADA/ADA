package persistencia;

import exception.PersistenciaException;

import modelo.TipoVehiculo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** {@link CatalogoVehiculos} with plain JDBC over the marca and modelo tables. */
public final class CatalogoVehiculosJdbc implements CatalogoVehiculos {

    private static final String CONSULTA_MARCAS = "SELECT m.id, m.nombre FROM marca m"
            + " JOIN marca_tipo_vehiculo mt ON mt.marca_id = m.id"
            + " WHERE mt.tipo_vehiculo_id = ? AND NOT m.baja AND m.nombre ILIKE ?"
            + " ORDER BY m.nombre, m.id";

    private static final String CONSULTA_MODELOS = "SELECT id, nombre FROM modelo"
            + " WHERE marca_id = ? AND tipo_vehiculo_id = ? AND NOT baja"
            + " ORDER BY nombre, id";

    private static final String INSERTAR_MODELO =
            "INSERT INTO modelo (nombre, marca_id, tipo_vehiculo_id) VALUES (?, ?, ?) RETURNING id";

    private final FuenteConexiones fuente;

    public CatalogoVehiculosJdbc(FuenteConexiones fuente) {
        this.fuente = fuente;
    }

    /** Uses the database configured in {@code .env}. */
    public CatalogoVehiculosJdbc() {
        this(ConexionBaseDatos::obtenerConexion);
    }

    @Override
    public List<ElementoCatalogo> buscarMarcas(TipoVehiculo tipo, String texto) {
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(CONSULTA_MARCAS)) {
            sentencia.setInt(1, tipo.getId());
            sentencia.setString(2, "%" + escaparLike(texto) + "%");
            return leer(sentencia);
        } catch (SQLException e) {
            throw new PersistenciaException("Could not search brands", e);
        }
    }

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

    @Override
    public int crearModelo(int marcaId, TipoVehiculo tipo, String nombre) {
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(INSERTAR_MODELO)) {
            sentencia.setString(1, nombre.trim());
            sentencia.setInt(2, marcaId);
            sentencia.setInt(3, tipo.getId());
            try (ResultSet fila = sentencia.executeQuery()) {
                fila.next();
                return fila.getInt(1);
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Could not create the model", e);
        }
    }

    private static List<ElementoCatalogo> leer(PreparedStatement sentencia) throws SQLException {
        List<ElementoCatalogo> elementos = new ArrayList<>();
        try (ResultSet fila = sentencia.executeQuery()) {
            while (fila.next()) {
                elementos.add(new ElementoCatalogo(fila.getInt("id"), fila.getString("nombre")));
            }
        }
        return elementos;
    }

    /** Escapes the LIKE wildcards so the user's text is matched literally. */
    static String escaparLike(String texto) {
        return (texto == null ? "" : texto.trim())
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
