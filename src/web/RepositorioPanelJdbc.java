package web;

import persistencia.ConexionBaseDatos;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Implementación de {@link RepositorioPanel} con JDBC puro: todos los contadores salen de una única
 * consulta.
 *
 * <p>[Capa de datos] [Persistencia: PostgreSQL/JDBC] [Polimorfismo] implementa la [Interfaz]
 * {@link RepositorioPanel}.
 */
public final class RepositorioPanelJdbc implements RepositorioPanel {

    /** Crea el repositorio; la conexión se abre en cada operación. */
    public RepositorioPanelJdbc() {
    }

    /**
     * Un único {@code SELECT} sin {@code FROM} que devuelve una fila con seis subconsultas
     * {@code count(*)}, una por contador; las unidades, clientes y empleados excluyen las bajas
     * lógicas.
     */
    private static final String CONSULTA = "SELECT"
            + " (SELECT count(*) FROM unidad WHERE estado = 'DISPONIBLE' AND baja = false) AS unidades_disponibles,"
            + " (SELECT count(*) FROM unidad WHERE estado = 'RESERVADA' AND baja = false) AS unidades_reservadas,"
            + " (SELECT count(*) FROM unidad WHERE estado = 'VENDIDA' AND baja = false) AS unidades_vendidas,"
            + " (SELECT count(*) FROM venta WHERE estado = 'CONFIRMADA') AS ventas_confirmadas,"
            + " (SELECT count(*) FROM cliente WHERE baja = false) AS clientes,"
            + " (SELECT count(*) FROM empleado WHERE baja = false) AS empleados";

    /**
     * {@inheritDoc}
     *
     * @throws SQLException si falla la consulta o, en un caso anómalo, no devuelve ninguna fila
     */
    @Override
    public ResumenPanel obtenerResumen() throws SQLException {
        try (Connection conexion = ConexionBaseDatos.obtenerConexion();
             PreparedStatement sentencia = conexion.prepareStatement(CONSULTA);
             ResultSet fila = sentencia.executeQuery()) {
            // Un SELECT de solo agregados siempre devuelve una fila; si no, es un error.
            if (!fila.next()) {
                throw new SQLException("Dashboard query returned no row.");
            }
            return new ResumenPanel(
                    fila.getLong("unidades_disponibles"),
                    fila.getLong("unidades_reservadas"),
                    fila.getLong("unidades_vendidas"),
                    fila.getLong("ventas_confirmadas"),
                    fila.getLong("clientes"),
                    fila.getLong("empleados"));
        }
    }
}
