package catalogo;

import persistencia.ConexionBaseDatos;
import persistencia.FuenteConexiones;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Objects;

/**
 * Implementación de {@link HabilitacionMarcas} con JDBC puro: cada cambio es un único
 * {@code UPDATE}.
 *
 * <p>[Capa de datos] [Persistencia: PostgreSQL/JDBC] [Polimorfismo] implementa la [Interfaz]
 * {@link HabilitacionMarcas}. Todas las sentencias incluyen {@code AND NOT baja}, así una marca
 * dada de baja nunca se modifica (RN24).
 *
 * <p>[Patrón de diseño: Inyección de dependencias] recibe la {@link FuenteConexiones} por
 * constructor.
 */
public final class HabilitacionMarcasJdbc implements HabilitacionMarcas {

    /** Habilita la marca y guarda su logo (parámetros: logo, id). */
    private static final String HABILITAR =
            "UPDATE marca SET habilitada = true, logo_ruta = ? WHERE id = ? AND NOT baja";
    /** Deshabilita la marca sin tocar su logo (parámetro: id). */
    private static final String DESHABILITAR = "UPDATE marca SET habilitada = false WHERE id = ? AND NOT baja";
    /** Cambia el logo solo de una marca habilitada (parámetros: logo, id). */
    private static final String CAMBIAR_LOGO =
            "UPDATE marca SET logo_ruta = ? WHERE id = ? AND habilitada AND NOT baja";

    /** Origen de las conexiones a la base. */
    private final FuenteConexiones fuente;

    /**
     * Crea el repositorio sobre las conexiones indicadas.
     *
     * @param fuente origen de las conexiones
     */
    public HabilitacionMarcasJdbc(FuenteConexiones fuente) {
        this.fuente = fuente;
    }

    /** Crea el repositorio sobre la base configurada en {@code .env}. */
    public HabilitacionMarcasJdbc() {
        this(ConexionBaseDatos::obtenerConexion);
    }

    /**
     * {@inheritDoc}
     *
     * @throws NullPointerException si {@code logoRuta} es null
     */
    @Override
    public boolean habilitar(int marcaId, String logoRuta) throws SQLException {
        return actualizar(HABILITAR, Objects.requireNonNull(logoRuta), marcaId);
    }

    /** {@inheritDoc} */
    @Override
    public boolean deshabilitar(int marcaId) throws SQLException {
        // Sin logo: actualizar() solo carga el id.
        return actualizar(DESHABILITAR, null, marcaId);
    }

    /**
     * {@inheritDoc}
     *
     * @throws NullPointerException si {@code logoRuta} es null
     */
    @Override
    public boolean cambiarLogo(int marcaId, String logoRuta) throws SQLException {
        return actualizar(CAMBIAR_LOGO, Objects.requireNonNull(logoRuta), marcaId);
    }

    /**
     * Ejecuta el {@code UPDATE} con el logo opcional primero y el id de la marca al final.
     *
     * @param sql      sentencia a ejecutar
     * @param logoRuta logo a guardar, o null si la sentencia no lo usa
     * @param marcaId  id de la marca
     * @return true cuando cambió alguna fila
     * @throws SQLException si falla la actualización
     */
    private boolean actualizar(String sql, String logoRuta, int marcaId) throws SQLException {
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            // El índice del id depende de si la sentencia tiene o no el parámetro del logo.
            int indice = 1;
            if (logoRuta != null) {
                sentencia.setString(indice++, logoRuta);
            }
            sentencia.setInt(indice, marcaId);
            // executeUpdate devuelve cuántas filas cambiaron: 0 si la marca no existe o está de baja.
            return sentencia.executeUpdate() > 0;
        }
    }
}
