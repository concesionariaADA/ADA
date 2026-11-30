package persistencia;

import exception.PersistenciaException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;

/**
 * Implementación de {@link RepositorioImagenesUnidad} con JDBC puro. La tabla no tiene una clave
 * única sobre {@code (unidad_id, orden)}, por eso el reemplazo primero bloquea la fila de la
 * unidad: dos subidas simultáneas para la misma unidad no pueden insertar las dos una fila con
 * {@code orden} 1.
 *
 * <p>[Capa de datos] [Persistencia: PostgreSQL/JDBC] usa {@link PreparedStatement},
 * try-with-resources y una transacción manual ({@code setAutoCommit(false)}, {@code commit} y
 * {@code rollback}) con bloqueo {@code SELECT ... FOR UPDATE}.
 *
 * <p>[Polimorfismo] implementa los métodos de la interfaz {@link RepositorioImagenesUnidad}.
 *
 * <p>[Patrón de diseño: Repository/DAO] [Patrón de diseño: Inyección de dependencias] recibe
 * la {@link FuenteConexiones} por el constructor.
 *
 * <p>[Excepciones] convierte la {@link SQLException} en {@link PersistenciaException}.
 */
public final class RepositorioImagenesUnidadJdbc implements RepositorioImagenesUnidad {

    /** Valor de {@code orden} de la imagen web (D27). */
    static final int ORDEN_WEB = 1;

    // Ruta de la imagen web; si hubiera filas repetidas toma la más reciente (id mayor).
    private static final String BUSCAR = "SELECT ruta FROM imagen_unidad"
            + " WHERE unidad_id = ? AND orden = " + ORDEN_WEB + " ORDER BY id DESC LIMIT 1";
    // Bloquea la fila de la unidad hasta el fin de la transacción: otra subida para la misma
    // unidad espera en este punto. Además comprueba que la unidad exista.
    private static final String BLOQUEAR_UNIDAD = "SELECT id FROM unidad WHERE id = ? FOR UPDATE";
    // Reemplaza la ruta de la imagen web existente.
    private static final String ACTUALIZAR = "UPDATE imagen_unidad SET ruta = ?"
            + " WHERE unidad_id = ? AND orden = " + ORDEN_WEB;
    // Crea la fila de la imagen web cuando la unidad todavía no tiene una.
    private static final String INSERTAR = "INSERT INTO imagen_unidad (unidad_id, ruta, orden)"
            + " VALUES (?, ?, " + ORDEN_WEB + ")";

    /** Origen de las conexiones JDBC (inyectado por el constructor). */
    private final FuenteConexiones fuente;

    /**
     * Crea el repositorio con la fuente de conexiones indicada.
     *
     * @param fuente de dónde obtener las conexiones
     */
    public RepositorioImagenesUnidadJdbc(FuenteConexiones fuente) {
        this.fuente = fuente;
    }

    /** Crea el repositorio usando la base de datos configurada en {@code .env}. */
    public RepositorioImagenesUnidadJdbc() {
        this(ConexionBaseDatos::obtenerConexion);
    }

    /**
     * {@inheritDoc}
     *
     * @throws PersistenciaException si falla la consulta
     */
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

    /**
     * {@inheritDoc}
     *
     * <p>Todo ocurre en una sola transacción: bloquear la unidad, intentar el {@code UPDATE} y,
     * si no modificó ninguna fila, hacer el {@code INSERT}. Ante cualquier error se deshace.
     *
     * @throws NullPointerException  si {@code ruta} es {@code null}
     * @throws PersistenciaException si la unidad no existe o falla la base de datos
     */
    @Override
    public void guardarImagenWeb(long unidadId, String ruta) {
        Objects.requireNonNull(ruta);
        try (Connection conexion = fuente.abrir()) {
            // Transacción manual: los cambios se confirman juntos con commit() o se deshacen todos.
            conexion.setAutoCommit(false);
            try {
                // 1) Bloqueo de la unidad (FOR UPDATE); si no hay fila, la unidad no existe.
                try (PreparedStatement bloqueo = conexion.prepareStatement(BLOQUEAR_UNIDAD)) {
                    bloqueo.setLong(1, unidadId);
                    try (ResultSet fila = bloqueo.executeQuery()) {
                        if (!fila.next()) {
                            throw new SQLException("No vehicle with id " + unidadId);
                        }
                    }
                }
                // 2) Intenta reemplazar la ruta; executeUpdate devuelve cuántas filas cambió.
                int actualizadas;
                try (PreparedStatement sentencia = conexion.prepareStatement(ACTUALIZAR)) {
                    sentencia.setString(1, ruta);
                    sentencia.setLong(2, unidadId);
                    actualizadas = sentencia.executeUpdate();
                }
                // 3) Si no había imagen web, inserta la fila con orden 1.
                if (actualizadas == 0) {
                    try (PreparedStatement sentencia = conexion.prepareStatement(INSERTAR)) {
                        sentencia.setLong(1, unidadId);
                        sentencia.setString(2, ruta);
                        sentencia.executeUpdate();
                    }
                }
                conexion.commit();
            } catch (SQLException | RuntimeException e) {
                // Multi-catch: ante cualquier error se deshace la transacción y se relanza.
                conexion.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Could not save the vehicle image", e);
        }
    }
}
