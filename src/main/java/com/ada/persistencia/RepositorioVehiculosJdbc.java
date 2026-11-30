package com.ada.persistencia;

import com.ada.dominio.Automovil;
import com.ada.dominio.Camioneta;
import com.ada.dominio.Condicion;
import com.ada.dominio.EstadoUnidad;
import com.ada.dominio.EstiloMotocicleta;
import com.ada.dominio.Motocicleta;
import com.ada.dominio.TipoCabina;
import com.ada.dominio.TipoCarroceria;
import com.ada.dominio.TipoVehiculo;
import com.ada.dominio.Traccion;
import com.ada.dominio.Transmision;
import com.ada.dominio.Vehiculo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * {@link RepositorioVehiculos} with plain JDBC. A vehicle is one {@code unidad} row plus the
 * row of its subtype table ({@code automovil}, {@code camioneta} or {@code motocicleta},
 * RN16); both are written in one transaction.
 */
public final class RepositorioVehiculosJdbc implements RepositorioVehiculos {

    private static final String SELECCION = "SELECT u.id, u.numero_serie, u.modelo_id,"
            + " u.tipo_vehiculo_id, u.anio, u.color, u.kilometraje, u.precio, u.condicion, u.estado,"
            + " mo.nombre AS modelo, ma.nombre AS marca,"
            + " a.transmision AS a_transmision, a.carroceria,"
            + " c.transmision AS c_transmision, c.cabina, c.traccion,"
            + " m.transmision AS m_transmision, m.categoria_uso, m.cilindrada"
            + " FROM unidad u"
            + " JOIN modelo mo ON mo.id = u.modelo_id"
            + " JOIN marca ma ON ma.id = mo.marca_id"
            + " LEFT JOIN automovil a ON a.unidad_id = u.id"
            + " LEFT JOIN camioneta c ON c.unidad_id = u.id"
            + " LEFT JOIN motocicleta m ON m.unidad_id = u.id"
            + " WHERE NOT u.baja";

    private static final String ORDEN = " ORDER BY u.id";

    private static final String INSERTAR_UNIDAD = "INSERT INTO unidad (numero_serie, modelo_id,"
            + " tipo_vehiculo_id, anio, color, kilometraje, precio, condicion, estado)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id";

    private static final String ACTUALIZAR_UNIDAD = "UPDATE unidad SET numero_serie = ?, modelo_id = ?,"
            + " tipo_vehiculo_id = ?, anio = ?, color = ?, kilometraje = ?, precio = ?, condicion = ?,"
            + " estado = ? WHERE id = ? AND NOT baja";

    private final FuenteConexiones fuente;

    public RepositorioVehiculosJdbc(FuenteConexiones fuente) {
        this.fuente = fuente;
    }

    /** Uses the database configured in {@code .env}. */
    public RepositorioVehiculosJdbc() {
        this(ConexionBaseDatos::obtenerConexion);
    }

    @Override
    public Vehiculo guardar(Vehiculo vehiculo) {
        try (Connection conexion = fuente.abrir()) {
            conexion.setAutoCommit(false);
            try {
                if (vehiculo.getId() == null) {
                    insertar(conexion, vehiculo);
                } else {
                    actualizar(conexion, vehiculo);
                }
                conexion.commit();
                return vehiculo;
            } catch (SQLException | RuntimeException e) {
                conexion.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Could not save the vehicle", e);
        }
    }

    private static void insertar(Connection conexion, Vehiculo vehiculo) throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(INSERTAR_UNIDAD)) {
            cargarUnidad(sentencia, vehiculo);
            try (ResultSet fila = sentencia.executeQuery()) {
                fila.next();
                vehiculo.setId(fila.getLong(1));
            }
        }
        escribirSubtipo(conexion, vehiculo, true);
    }

    private static void actualizar(Connection conexion, Vehiculo vehiculo) throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(ACTUALIZAR_UNIDAD)) {
            cargarUnidad(sentencia, vehiculo);
            sentencia.setLong(10, vehiculo.getId());
            if (sentencia.executeUpdate() != 1) {
                throw new SQLException("No active vehicle with id " + vehiculo.getId());
            }
        }
        escribirSubtipo(conexion, vehiculo, false);
    }

    private static void cargarUnidad(PreparedStatement sentencia, Vehiculo vehiculo) throws SQLException {
        sentencia.setString(1, vehiculo.getNumeroSerie());
        sentencia.setInt(2, vehiculo.getModeloId());
        sentencia.setInt(3, vehiculo.getTipo().getId());
        sentencia.setInt(4, vehiculo.getAnio());
        sentencia.setString(5, vehiculo.getColor());
        sentencia.setInt(6, vehiculo.getKilometraje());
        sentencia.setBigDecimal(7, vehiculo.getPrecio());
        sentencia.setString(8, vehiculo.getCondicion().name());
        sentencia.setString(9, vehiculo.getEstado().name());
    }

    /** Inserts or updates the subtype row; the transmission lives there (RN10). */
    private static void escribirSubtipo(Connection conexion, Vehiculo vehiculo, boolean nuevo)
            throws SQLException {
        String sql;
        if (vehiculo instanceof Automovil) {
            sql = nuevo ? "INSERT INTO automovil (transmision, carroceria, unidad_id) VALUES (?, ?, ?)"
                    : "UPDATE automovil SET transmision = ?, carroceria = ? WHERE unidad_id = ?";
        } else if (vehiculo instanceof Camioneta) {
            sql = nuevo ? "INSERT INTO camioneta (transmision, cabina, traccion, unidad_id) VALUES (?, ?, ?, ?)"
                    : "UPDATE camioneta SET transmision = ?, cabina = ?, traccion = ? WHERE unidad_id = ?";
        } else {
            sql = nuevo ? "INSERT INTO motocicleta (transmision, categoria_uso, cilindrada, unidad_id)"
                    + " VALUES (?, ?, ?, ?)"
                    : "UPDATE motocicleta SET transmision = ?, categoria_uso = ?, cilindrada = ?"
                    + " WHERE unidad_id = ?";
        }
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.setString(1, vehiculo.getTransmision().name());
            int siguiente = 2;
            if (vehiculo instanceof Automovil auto) {
                sentencia.setString(siguiente++, nombre(auto.getCarroceria()));
            } else if (vehiculo instanceof Camioneta camioneta) {
                sentencia.setString(siguiente++, nombre(camioneta.getCabina()));
                sentencia.setString(siguiente++, camioneta.getTraccion().getValorBase());
            } else {
                Motocicleta moto = (Motocicleta) vehiculo;
                sentencia.setString(siguiente++, nombre(moto.getEstilo()));
                sentencia.setInt(siguiente++, moto.getCilindrada());
            }
            sentencia.setLong(siguiente, vehiculo.getId());
            sentencia.executeUpdate();
        }
    }

    @Override
    public Optional<Vehiculo> buscarPorId(Long id) {
        List<Vehiculo> encontrados = consultar(SELECCION + " AND u.id = ?", sentencia -> sentencia.setLong(1, id));
        return encontrados.stream().findFirst();
    }

    @Override
    public List<Vehiculo> listarTodos() {
        return consultar(SELECCION + ORDEN, sentencia -> { });
    }

    @Override
    public List<Vehiculo> buscarPorMarca(String texto) {
        return consultar(SELECCION + " AND ma.nombre ILIKE ?" + ORDEN,
                sentencia -> sentencia.setString(1, "%" + CatalogoVehiculosJdbc.escaparLike(texto) + "%"));
    }

    @Override
    public Optional<Vehiculo> buscarPorNumeroSerie(String numeroSerie) {
        List<Vehiculo> encontrados = consultar(SELECCION + " AND upper(u.numero_serie) = upper(?)",
                sentencia -> sentencia.setString(1, numeroSerie.trim()));
        return encontrados.stream().findFirst();
    }

    @Override
    public boolean eliminar(Long id) {
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(
                     "UPDATE unidad SET baja = true WHERE id = ? AND NOT baja")) {
            sentencia.setLong(1, id);
            return sentencia.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new PersistenciaException("Could not delete the vehicle", e);
        }
    }

    @Override
    public boolean existeNumeroSerie(String numeroSerie, Long excluirId) {
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(
                     "SELECT 1 FROM unidad WHERE upper(numero_serie) = upper(?) AND id IS DISTINCT FROM ?")) {
            sentencia.setString(1, numeroSerie.trim());
            if (excluirId == null) {
                sentencia.setNull(2, Types.BIGINT);
            } else {
                sentencia.setLong(2, excluirId);
            }
            try (ResultSet fila = sentencia.executeQuery()) {
                return fila.next();
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Could not check the serial number", e);
        }
    }

    /** Sets the parameters of a query. */
    @FunctionalInterface
    private interface Parametros {
        void cargar(PreparedStatement sentencia) throws SQLException;
    }

    private List<Vehiculo> consultar(String sql, Parametros parametros) {
        List<Vehiculo> vehiculos = new ArrayList<>();
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            parametros.cargar(sentencia);
            try (ResultSet fila = sentencia.executeQuery()) {
                while (fila.next()) {
                    vehiculos.add(mapear(fila));
                }
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Could not read the stock", e);
        }
        return vehiculos;
    }

    /** Builds the subclass matching the row's vehicle type (polymorphic read). */
    private static Vehiculo mapear(ResultSet fila) throws SQLException {
        TipoVehiculo tipo = TipoVehiculo.desdeId(fila.getInt("tipo_vehiculo_id"));
        Vehiculo vehiculo;
        String transmision;
        switch (tipo) {
            case AUTOMOVIL -> {
                Automovil auto = new Automovil();
                auto.setCarroceria(enumONulo(TipoCarroceria.class, fila.getString("carroceria")));
                transmision = fila.getString("a_transmision");
                vehiculo = auto;
            }
            case CAMIONETA -> {
                Camioneta camioneta = new Camioneta();
                camioneta.setCabina(enumONulo(TipoCabina.class, fila.getString("cabina")));
                String traccion = fila.getString("traccion");
                camioneta.setTraccion(traccion == null ? null : Traccion.desdeValorBase(traccion));
                transmision = fila.getString("c_transmision");
                vehiculo = camioneta;
            }
            default -> {
                Motocicleta moto = new Motocicleta();
                moto.setEstilo(enumONulo(EstiloMotocicleta.class, fila.getString("categoria_uso")));
                int cilindrada = fila.getInt("cilindrada");
                moto.setCilindrada(fila.wasNull() ? null : Integer.valueOf(cilindrada));
                transmision = fila.getString("m_transmision");
                vehiculo = moto;
            }
        }
        vehiculo.setId(fila.getLong("id"));
        vehiculo.setNumeroSerie(fila.getString("numero_serie"));
        vehiculo.setModeloId(fila.getInt("modelo_id"));
        vehiculo.setMarca(fila.getString("marca"));
        vehiculo.setModelo(fila.getString("modelo"));
        vehiculo.setAnio(fila.getInt("anio"));
        vehiculo.setColor(fila.getString("color"));
        vehiculo.setKilometraje(fila.getInt("kilometraje"));
        vehiculo.setPrecio(fila.getBigDecimal("precio"));
        vehiculo.setCondicion(Condicion.valueOf(fila.getString("condicion")));
        vehiculo.setEstado(EstadoUnidad.valueOf(fila.getString("estado")));
        vehiculo.setTransmision(enumONulo(Transmision.class, transmision));
        return vehiculo;
    }

    /**
     * Generic conversion of a stored name to its enum constant; null or an unknown value
     * (rows loaded before the D11 lists existed) gives null.
     */
    static <E extends Enum<E>> E enumONulo(Class<E> tipo, String valor) {
        if (valor == null) {
            return null;
        }
        try {
            return Enum.valueOf(tipo, valor);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String nombre(Enum<?> valor) {
        return valor == null ? null : valor.name();
    }
}
