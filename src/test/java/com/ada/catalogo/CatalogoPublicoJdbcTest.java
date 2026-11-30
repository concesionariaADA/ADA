package com.ada.catalogo;

import com.ada.dominio.Condicion;
import com.ada.dominio.TipoCarroceria;
import com.ada.dominio.TipoVehiculo;
import com.ada.dominio.Transmision;
import com.ada.persistencia.ConexionBaseDatos;
import com.ada.persistencia.FuenteConexiones;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Runs the front office queries (S2, S6, L6) against the configured database inside one
 * transaction that is always rolled back. Skipped when the database is not reachable.
 */
class CatalogoPublicoJdbcTest {

    private static final String LOGO = "/img/marcas/00000000-0000-0000-0000-0000000000aa.png";
    private static final String IMAGEN = "/img/vehiculos/00000000-0000-0000-0000-0000000000bb.jpg";

    private Connection conexion;
    private CatalogoPublicoJdbc catalogo;

    @BeforeEach
    void abrirTransaccion() {
        try {
            conexion = ConexionBaseDatos.obtenerConexion();
        } catch (SQLException | IllegalStateException e) {
            assumeTrue(false, "database not reachable: test skipped");
        }
        try {
            conexion.setAutoCommit(false);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        FuenteConexiones compartida = () -> sinCerrar(conexion);
        catalogo = new CatalogoPublicoJdbc(compartida);
    }

    @AfterEach
    void deshacer() throws SQLException {
        if (conexion != null) {
            conexion.rollback();
            conexion.close();
        }
    }

    /** Wraps the test connection so the repository cannot close or commit it. */
    private static Connection sinCerrar(Connection real) {
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class}, (proxy, metodo, args) -> switch (metodo.getName()) {
                    case "close", "commit", "setAutoCommit" -> null;
                    default -> metodo.invoke(real, args);
                });
    }

    @Test
    void soloListaMarcasHabilitadasYNoDadasDeBaja() throws SQLException {
        int[] modeloYMarca = modeloDeAuto();
        int marca = modeloYMarca[1];
        ejecutar("UPDATE marca SET habilitada = true, logo_ruta = '" + LOGO + "' WHERE id = " + marca);
        assertTrue(catalogo.listarMarcasHabilitadas().contains(new MarcaPublica(marca, nombreDe(marca), LOGO)));
        assertEquals(LOGO, catalogo.buscarMarcaHabilitada(marca).orElseThrow().logo());

        ejecutar("UPDATE marca SET habilitada = false WHERE id = " + marca);
        assertTrue(catalogo.listarMarcasHabilitadas().stream().noneMatch(m -> m.id() == marca));
        assertTrue(catalogo.buscarMarcaHabilitada(marca).isEmpty());

        ejecutar("UPDATE marca SET habilitada = true, baja = true WHERE id = " + marca);
        assertTrue(catalogo.buscarMarcaHabilitada(marca).isEmpty(), "a baja brand is never public");
        assertTrue(catalogo.listarMarcasHabilitadas().stream().noneMatch(m -> m.id() == marca));
    }

    @Test
    void listaSoloUnidadesDisponiblesConSuImagenWeb() throws SQLException {
        int[] modeloYMarca = modeloDeAuto();
        int modelo = modeloYMarca[0];
        int marca = modeloYMarca[1];
        ejecutar("UPDATE marca SET habilitada = true, logo_ruta = '" + LOGO + "', baja = false WHERE id = " + marca);
        ejecutar("UPDATE unidad SET baja = true WHERE modelo_id IN (SELECT id FROM modelo WHERE marca_id = "
                + marca + ")");
        long disponible = unidad("PUBLICO-TEST-1", modelo, "DISPONIBLE", false);
        unidad("PUBLICO-TEST-2", modelo, "RESERVADA", false);
        unidad("PUBLICO-TEST-3", modelo, "DISPONIBLE", true);
        ejecutar("INSERT INTO imagen_unidad (unidad_id, ruta, orden) VALUES (" + disponible + ", '" + IMAGEN + "', 1)");

        List<VehiculoPublico> vehiculos = catalogo.listarVehiculosDisponibles(marca);
        assertEquals(1, vehiculos.size(), vehiculos.toString());
        VehiculoPublico vehiculo = vehiculos.get(0);
        assertEquals(TipoVehiculo.AUTOMOVIL, vehiculo.tipo());
        assertEquals(2024, vehiculo.anio());
        assertEquals("Gris", vehiculo.color());
        assertEquals(Condicion.NUEVA, vehiculo.condicion());
        assertEquals(0, vehiculo.kilometraje());
        assertEquals(new BigDecimal("25000000.50"), vehiculo.precio());
        assertEquals(Transmision.AUTOMATICA, vehiculo.transmision());
        assertEquals(TipoCarroceria.SEDAN, vehiculo.carroceria());
        assertNull(vehiculo.cabina());
        assertEquals(IMAGEN, vehiculo.imagen());

        ejecutar("UPDATE marca SET habilitada = false WHERE id = " + marca);
        assertTrue(catalogo.listarVehiculosDisponibles(marca).isEmpty(), "units of a disabled brand are never public");
    }

    @Test
    void elCatalogoCompletoTraeLasDisponiblesDeMarcasHabilitadasConSuMarca() throws SQLException {
        int[] modeloYMarca = modeloDeAuto();
        int modelo = modeloYMarca[0];
        int marca = modeloYMarca[1];
        ejecutar("UPDATE marca SET habilitada = true, logo_ruta = '" + LOGO + "', baja = false WHERE id = " + marca);
        ejecutar("UPDATE unidad SET baja = true WHERE modelo_id IN (SELECT id FROM modelo WHERE marca_id = "
                + marca + ")");
        unidad("PUBLICO-TEST-4", modelo, "DISPONIBLE", false);
        unidad("PUBLICO-TEST-5", modelo, "VENDIDA", false);
        unidad("PUBLICO-TEST-6", modelo, "DISPONIBLE", true);

        List<VehiculoPublico> deLaMarca = catalogo.listarCatalogoDisponible().stream()
                .filter(v -> v.marcaId() == marca).toList();
        assertEquals(1, deLaMarca.size(), deLaMarca.toString());
        assertEquals(nombreDe(marca), deLaMarca.get(0).marca());
        assertEquals(2024, deLaMarca.get(0).anio());
        assertEquals(catalogo.listarVehiculosDisponibles(marca), deLaMarca, "same rows as the brand page");

        List<String> marcasVisibles = catalogo.listarMarcasHabilitadas().stream().map(MarcaPublica::nombre).toList();
        assertTrue(catalogo.listarCatalogoDisponible().stream().allMatch(v -> marcasVisibles.contains(v.marca())),
                "only enabled brands");

        ejecutar("UPDATE marca SET habilitada = false WHERE id = " + marca);
        assertTrue(catalogo.listarCatalogoDisponible().stream().noneMatch(v -> v.marcaId() == marca),
                "units of a disabled brand are never public");
    }

    /** {modelo id, marca id} of a car model of a brand that is not baja. */
    private int[] modeloDeAuto() throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(
                "SELECT mo.id, mo.marca_id FROM modelo mo JOIN marca ma ON ma.id = mo.marca_id"
                        + " WHERE mo.tipo_vehiculo_id = 1 AND NOT mo.baja AND NOT ma.baja ORDER BY mo.id LIMIT 1");
             ResultSet fila = sentencia.executeQuery()) {
            assumeTrue(fila.next(), "no car models loaded");
            return new int[]{fila.getInt(1), fila.getInt(2)};
        }
    }

    private String nombreDe(int marca) throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement("SELECT nombre FROM marca WHERE id = ?")) {
            sentencia.setInt(1, marca);
            try (ResultSet fila = sentencia.executeQuery()) {
                fila.next();
                return fila.getString(1);
            }
        }
    }

    private long unidad(String serie, int modelo, String estado, boolean baja) throws SQLException {
        long id;
        try (PreparedStatement sentencia = conexion.prepareStatement("INSERT INTO unidad (numero_serie, modelo_id,"
                + " tipo_vehiculo_id, anio, color, kilometraje, precio, condicion, estado, baja)"
                + " VALUES (?, ?, 1, 2024, 'Gris', 0, 25000000.50, 'NUEVA', ?, ?) RETURNING id")) {
            sentencia.setString(1, serie);
            sentencia.setInt(2, modelo);
            sentencia.setString(3, estado);
            sentencia.setBoolean(4, baja);
            try (ResultSet fila = sentencia.executeQuery()) {
                fila.next();
                id = fila.getLong(1);
            }
        }
        ejecutar("INSERT INTO automovil (unidad_id, transmision, carroceria) VALUES (" + id + ", 'AUTOMATICA', 'SEDAN')");
        return id;
    }

    private void ejecutar(String sql) throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.executeUpdate();
        }
    }
}
