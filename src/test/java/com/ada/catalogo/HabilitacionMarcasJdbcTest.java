package com.ada.catalogo;

import com.ada.persistencia.ConexionBaseDatos;
import com.ada.persistencia.FuenteConexiones;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Runs the brand enabling UPDATEs (S3, S4) against the configured database inside one
 * transaction that is always rolled back, so no brand is left changed. Skipped when the
 * database is not reachable.
 */
class HabilitacionMarcasJdbcTest {

    private static final String LOGO = "/img/marcas/00000000-0000-0000-0000-000000000001.png";
    private static final String OTRO_LOGO = "/img/marcas/00000000-0000-0000-0000-000000000002.webp";

    private Connection conexion;
    private HabilitacionMarcasJdbc habilitacion;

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
        FuenteConexiones compartida = () -> sinCerrarNiConfirmar(conexion);
        habilitacion = new HabilitacionMarcasJdbc(compartida);
    }

    @AfterEach
    void deshacer() throws SQLException {
        if (conexion != null) {
            conexion.rollback();
            conexion.close();
        }
    }

    /** Wraps the test connection so the repository cannot close it, commit or change autocommit. */
    private static Connection sinCerrarNiConfirmar(Connection real) {
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class}, (proxy, metodo, args) -> switch (metodo.getName()) {
                    case "close", "commit", "setAutoCommit" -> null;
                    default -> metodo.invoke(real, args);
                });
    }

    /** A brand that is not baja, disabled and without logo inside this transaction. */
    private int marcaDisponible() throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(
                "SELECT id FROM marca WHERE NOT baja ORDER BY id LIMIT 1");
             ResultSet fila = sentencia.executeQuery()) {
            assumeTrue(fila.next(), "no brands loaded");
            int id = fila.getInt(1);
            ejecutar("UPDATE marca SET habilitada = false, logo_ruta = NULL WHERE id = " + id);
            return id;
        }
    }

    private void ejecutar(String sql) throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.executeUpdate();
        }
    }

    private record Fila(boolean habilitada, String logo, boolean baja) {
    }

    private Fila leer(int id) throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(
                "SELECT habilitada, logo_ruta, baja FROM marca WHERE id = ?")) {
            sentencia.setInt(1, id);
            try (ResultSet fila = sentencia.executeQuery()) {
                assertTrue(fila.next());
                return new Fila(fila.getBoolean(1), fila.getString(2), fila.getBoolean(3));
            }
        }
    }

    @Test
    void habilitarGuardaElLogoYLaListaLoDevuelve() throws Exception {
        int id = marcaDisponible();
        assertTrue(habilitacion.habilitar(id, LOGO));
        assertEquals(new Fila(true, LOGO, false), leer(id));
    }

    @Test
    void deshabilitarConservaElLogoYNoDaDeBaja() throws Exception {
        int id = marcaDisponible();
        habilitacion.habilitar(id, LOGO);
        assertTrue(habilitacion.deshabilitar(id));
        assertEquals(new Fila(false, LOGO, false), leer(id));
    }

    @Test
    void cambiarLogoSoloEnUnaMarcaHabilitada() throws Exception {
        int id = marcaDisponible();
        assertFalse(habilitacion.cambiarLogo(id, OTRO_LOGO));
        assertNull(leer(id).logo());
        habilitacion.habilitar(id, LOGO);
        assertTrue(habilitacion.cambiarLogo(id, OTRO_LOGO));
        assertEquals(new Fila(true, OTRO_LOGO, false), leer(id));
    }

    @Test
    void unaMarcaDadaDeBajaOInexistenteNoCambia() throws Exception {
        int id = marcaDisponible();
        ejecutar("UPDATE marca SET baja = true WHERE id = " + id);
        assertFalse(habilitacion.habilitar(id, LOGO));
        assertFalse(habilitacion.deshabilitar(id));
        assertFalse(habilitacion.cambiarLogo(id, LOGO));
        assertEquals(new Fila(false, null, true), leer(id));
        assertFalse(habilitacion.habilitar(Integer.MAX_VALUE, LOGO));
    }

    @Test
    void elListadoDeMarcasTraeLaRutaDelLogo() throws Exception {
        int id = marcaDisponible();
        habilitacion.habilitar(id, LOGO);
        // Same query the brand list uses, read inside this transaction.
        Marca marca = new RepositorioCatalogoJdbc(() -> sinCerrarNiConfirmar(conexion)).listarMarcas().stream()
                .filter(candidata -> candidata.id() == id).findFirst().orElseThrow();
        assertEquals(LOGO, marca.logoRuta());
        assertTrue(marca.habilitada());
    }
}
