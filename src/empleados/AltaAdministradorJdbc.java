package empleados;

import persistencia.ConexionBaseDatos;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * Implementación de {@link AltaAdministrador} sobre la tabla {@code empleado} con JDBC puro.
 *
 * <p>[Capa de datos] [Persistencia: PostgreSQL/JDBC] usa {@link PreparedStatement} y
 * try-with-resources; la conexión la abre {@link ConexionBaseDatos#obtenerConexion()}.
 *
 * <p>[Polimorfismo] implementa el método de la interfaz {@link AltaAdministrador}.
 *
 * <p>[Excepciones] deja pasar la {@link SQLException}: quien llama distingue los duplicados
 * por su SQLState.
 */
public final class AltaAdministradorJdbc implements AltaAdministrador {

    /** Crea el repositorio; la conexión se abre en cada operación. */
    public AltaAdministradorJdbc() {
    }

    // Inserta el empleado; la función queda fija en 'ADMINISTRATIVA' dentro del propio SQL.
    private static final String INSERCION = "INSERT INTO empleado"
            + " (legajo, nombre, apellido, funcion, nombre_usuario, hash_contrasena)"
            + " VALUES (?, ?, ?, 'ADMINISTRATIVA', ?, ?)";

    /**
     * {@inheritDoc}
     */
    @Override
    public void insertar(String legajo, String nombre, String apellido, String usuario, String hash)
            throws SQLException {
        try (Connection conexion = ConexionBaseDatos.obtenerConexion();
             PreparedStatement sentencia = conexion.prepareStatement(INSERCION)) {
            sentencia.setString(1, legajo);
            sentencia.setString(2, nombre);
            sentencia.setString(3, apellido);
            sentencia.setString(4, usuario);
            sentencia.setString(5, hash);
            sentencia.executeUpdate();
        }
    }
}
