package persistencia;

import exception.PersistenciaException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;

/**
 * {@link RepositorioImagenesUnidad} with plain JDBC. The table has no unique key on
 * {@code (unidad_id, orden)}, so the replacement locks the unit row first: two uploads for the
 * same unit cannot both insert an {@code orden} 1 row.
 */
public final class RepositorioImagenesUnidadJdbc implements RepositorioImagenesUnidad {

    /** Orden of the web image (D27). */
    static final int ORDEN_WEB = 1;

    private static final String BUSCAR = "SELECT ruta FROM imagen_unidad"
            + " WHERE unidad_id = ? AND orden = " + ORDEN_WEB + " ORDER BY id DESC LIMIT 1";
    private static final String BLOQUEAR_UNIDAD = "SELECT id FROM unidad WHERE id = ? FOR UPDATE";
    private static final String ACTUALIZAR = "UPDATE imagen_unidad SET ruta = ?"
            + " WHERE unidad_id = ? AND orden = " + ORDEN_WEB;
    private static final String INSERTAR = "INSERT INTO imagen_unidad (unidad_id, ruta, orden)"
            + " VALUES (?, ?, " + ORDEN_WEB + ")";

    private final FuenteConexiones fuente;

    public RepositorioImagenesUnidadJdbc(FuenteConexiones fuente) {
        this.fuente = fuente;
    }

    /** Uses the database configured in {@code .env}. */
    public RepositorioImagenesUnidadJdbc() {
        this(ConexionBaseDatos::obtenerConexion);
    }

    @Override
    public Optional<String> buscarImagenWeb(long unidadId) {
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(BUSCAR)) {
            sentencia.setLong(1, unidadId);
            try (ResultSet fila = sentencia.executeQuery()) {
                return fila.next() ? Optional.of(fila.getString("ruta")) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Could not read the vehicle image", e);
        }
    }

    @Override
    public void guardarImagenWeb(long unidadId, String ruta) {
        Objects.requireNonNull(ruta);
        try (Connection conexion = fuente.abrir()) {
            conexion.setAutoCommit(false);
            try {
                try (PreparedStatement bloqueo = conexion.prepareStatement(BLOQUEAR_UNIDAD)) {
                    bloqueo.setLong(1, unidadId);
                    try (ResultSet fila = bloqueo.executeQuery()) {
                        if (!fila.next()) {
                            throw new SQLException("No vehicle with id " + unidadId);
                        }
                    }
                }
                int actualizadas;
                try (PreparedStatement sentencia = conexion.prepareStatement(ACTUALIZAR)) {
                    sentencia.setString(1, ruta);
                    sentencia.setLong(2, unidadId);
                    actualizadas = sentencia.executeUpdate();
                }
                if (actualizadas == 0) {
                    try (PreparedStatement sentencia = conexion.prepareStatement(INSERTAR)) {
                        sentencia.setLong(1, unidadId);
                        sentencia.setString(2, ruta);
                        sentencia.executeUpdate();
                    }
                }
                conexion.commit();
            } catch (SQLException | RuntimeException e) {
                conexion.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Could not save the vehicle image", e);
        }
    }
}
