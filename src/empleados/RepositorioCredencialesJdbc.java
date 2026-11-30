package empleados;

import persistencia.ConexionBaseDatos;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/**
 * Implementación de {@link RepositorioCredenciales} sobre la tabla {@code empleado} con JDBC
 * puro.
 *
 * <p>[Capa de datos] [Persistencia: PostgreSQL/JDBC] {@link PreparedStatement} y
 * try-with-resources. [Polimorfismo] implementa el método de la interfaz.
 */
public final class RepositorioCredencialesJdbc implements RepositorioCredenciales {

    /** Crea el repositorio; la conexión se abre en cada operación. */
    public RepositorioCredencialesJdbc() {
    }

    // Solo administradores activos con ese usuario exacto (comparación con "=", distingue mayúsculas).
    private static final String CONSULTA = "SELECT id, nombre_usuario, hash_contrasena FROM empleado"
            + " WHERE nombre_usuario = ? AND funcion = 'ADMINISTRATIVA' AND baja = false";

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<CredencialEmpleado> buscarAdministrativoActivo(String nombreUsuario) throws SQLException {
        try (Connection conexion = ConexionBaseDatos.obtenerConexion();
             PreparedStatement sentencia = conexion.prepareStatement(CONSULTA)) {
            sentencia.setString(1, nombreUsuario);
            try (ResultSet fila = sentencia.executeQuery()) {
                if (!fila.next()) {
                    return Optional.empty();
                }
                return Optional.of(new CredencialEmpleado(
                        fila.getInt("id"), fila.getString("nombre_usuario"), fila.getString("hash_contrasena")));
            }
        }
    }
}
