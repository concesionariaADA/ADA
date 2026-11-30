package com.ada.catalogo;

import com.ada.dominio.Condicion;
import com.ada.dominio.EstiloMotocicleta;
import com.ada.dominio.TipoCabina;
import com.ada.dominio.TipoCarroceria;
import com.ada.dominio.TipoVehiculo;
import com.ada.dominio.Traccion;
import com.ada.dominio.Transmision;
import com.ada.persistencia.ConexionBaseDatos;
import com.ada.persistencia.FuenteConexiones;
import com.ada.persistencia.PersistenciaException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** {@link CatalogoPublico} with plain JDBC; every query is a read-only SELECT. */
public final class CatalogoPublicoJdbc implements CatalogoPublico {

    /** RN23, RN29: the front office shows only enabled brands, never baja ones. */
    private static final String MARCA_VISIBLE = "ma.habilitada AND NOT ma.baja AND ma.logo_ruta IS NOT NULL";

    private static final String MARCAS = "SELECT ma.id, ma.nombre, ma.logo_ruta FROM marca ma"
            + " WHERE " + MARCA_VISIBLE;

    /** Available units of enabled brands; each query appends its own filter and order. */
    private static final String VEHICULOS = "SELECT ma.id AS marca_id, ma.nombre AS marca,"
            + " u.tipo_vehiculo_id, u.anio, u.color, u.kilometraje, u.precio, u.condicion, mo.nombre AS modelo,"
            + " a.transmision AS a_transmision, a.carroceria,"
            + " c.transmision AS c_transmision, c.cabina, c.traccion,"
            + " m.transmision AS m_transmision, m.categoria_uso, m.cilindrada,"
            // Web image (S7, D27): the latest row with orden 1, like RepositorioImagenesUnidadJdbc.
            + " (SELECT i.ruta FROM imagen_unidad i WHERE i.unidad_id = u.id AND i.orden = 1"
            + " ORDER BY i.id DESC LIMIT 1) AS imagen"
            + " FROM unidad u"
            + " JOIN modelo mo ON mo.id = u.modelo_id"
            + " JOIN marca ma ON ma.id = mo.marca_id"
            + " LEFT JOIN automovil a ON a.unidad_id = u.id"
            + " LEFT JOIN camioneta c ON c.unidad_id = u.id"
            + " LEFT JOIN motocicleta m ON m.unidad_id = u.id"
            + " WHERE " + MARCA_VISIBLE
            + " AND NOT u.baja AND u.estado = 'DISPONIBLE'";

    private static final String VEHICULOS_DE_MARCA = VEHICULOS + " AND ma.id = ?"
            + " ORDER BY mo.nombre, u.anio DESC, u.id";

    private static final String CATALOGO = VEHICULOS + " ORDER BY ma.nombre, ma.id, mo.nombre, u.anio DESC, u.id";

    private final FuenteConexiones fuente;

    public CatalogoPublicoJdbc(FuenteConexiones fuente) {
        this.fuente = fuente;
    }

    /** Uses the database configured in {@code .env}. */
    public CatalogoPublicoJdbc() {
        this(ConexionBaseDatos::obtenerConexion);
    }

    @Override
    public List<MarcaPublica> listarMarcasHabilitadas() {
        return consultar(MARCAS + " ORDER BY ma.nombre, ma.id", sentencia -> { }, CatalogoPublicoJdbc::marca);
    }

    @Override
    public Optional<MarcaPublica> buscarMarcaHabilitada(int id) {
        return consultar(MARCAS + " AND ma.id = ?", sentencia -> sentencia.setInt(1, id),
                CatalogoPublicoJdbc::marca).stream().findFirst();
    }

    @Override
    public List<VehiculoPublico> listarVehiculosDisponibles(int marcaId) {
        return consultar(VEHICULOS_DE_MARCA, sentencia -> sentencia.setInt(1, marcaId),
                CatalogoPublicoJdbc::vehiculo);
    }

    @Override
    public List<VehiculoPublico> listarCatalogoDisponible() {
        return consultar(CATALOGO, sentencia -> { }, CatalogoPublicoJdbc::vehiculo);
    }

    /** Sets the parameters of a query. */
    @FunctionalInterface
    private interface Parametros {
        void cargar(PreparedStatement sentencia) throws SQLException;
    }

    /** Turns the current row into a value. */
    @FunctionalInterface
    private interface Mapeo<T> {
        T mapear(ResultSet fila) throws SQLException;
    }

    private <T> List<T> consultar(String sql, Parametros parametros, Mapeo<T> mapeo) {
        List<T> resultado = new ArrayList<>();
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            parametros.cargar(sentencia);
            try (ResultSet fila = sentencia.executeQuery()) {
                while (fila.next()) {
                    resultado.add(mapeo.mapear(fila));
                }
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Could not read the public catalog", e);
        }
        return resultado;
    }

    private static MarcaPublica marca(ResultSet fila) throws SQLException {
        return new MarcaPublica(fila.getInt("id"), fila.getString("nombre"), fila.getString("logo_ruta"));
    }

    private static VehiculoPublico vehiculo(ResultSet fila) throws SQLException {
        TipoVehiculo tipo = TipoVehiculo.desdeId(fila.getInt("tipo_vehiculo_id"));
        String transmision = switch (tipo) {
            case AUTOMOVIL -> fila.getString("a_transmision");
            case CAMIONETA -> fila.getString("c_transmision");
            case MOTOCICLETA -> fila.getString("m_transmision");
        };
        int cilindrada = fila.getInt("cilindrada");
        Integer cilindradaONula = fila.wasNull() ? null : cilindrada;
        return new VehiculoPublico(fila.getInt("marca_id"), fila.getString("marca"), tipo,
                fila.getString("modelo"), fila.getInt("anio"), fila.getString("color"),
                Condicion.valueOf(fila.getString("condicion")), fila.getInt("kilometraje"),
                fila.getBigDecimal("precio"), enumONulo(Transmision.class, transmision),
                enumONulo(TipoCarroceria.class, fila.getString("carroceria")),
                enumONulo(TipoCabina.class, fila.getString("cabina")),
                traccionONula(fila.getString("traccion")),
                enumONulo(EstiloMotocicleta.class, fila.getString("categoria_uso")),
                cilindradaONula, fila.getString("imagen"));
    }

    private static Traccion traccionONula(String valorBase) {
        if (valorBase == null) {
            return null;
        }
        try {
            return Traccion.desdeValorBase(valorBase);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Stored name to enum constant; null or an unknown value (rows older than D11) gives null. */
    private static <E extends Enum<E>> E enumONulo(Class<E> tipo, String valor) {
        if (valor == null) {
            return null;
        }
        try {
            return Enum.valueOf(tipo, valor);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
