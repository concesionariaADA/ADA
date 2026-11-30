package com.ada.empleados;

import com.ada.autenticacion.HashContrasena;
import com.ada.dominio.DatoInvalidoException;
import com.ada.persistencia.ConexionBaseDatos;
import com.ada.persistencia.FuenteConexiones;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Runs the employee repository against the configured database inside one transaction that is
 * always rolled back, so no test employee is left behind. Skipped when the database is not
 * reachable.
 */
class RepositorioEmpleadosJdbcTest {

    private static final String HASH = HashContrasena.generar("clave-larga".toCharArray());

    private Connection conexion;
    private RepositorioEmpleadosJdbc repositorio;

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
        repositorio = new RepositorioEmpleadosJdbc(compartida);
    }

    @AfterEach
    void deshacer() throws SQLException {
        if (conexion != null) {
            conexion.rollback();
            conexion.close();
        }
    }

    @Test
    void guardaYLeeUnVendedorYUnAdministradorPorLegajo() throws Exception {
        Empleado vendedor = new Empleado("ZZ-TEST-V", "Ana", "Pérez", FuncionEmpleado.VENTA, null, false);
        Empleado admin = new Empleado("ZZ-TEST-A", "Luis", "Gómez", FuncionEmpleado.ADMINISTRATIVA, "zz-test-admin", false);
        repositorio.insertar(vendedor, null);
        repositorio.insertar(admin, HASH);
        assertEquals(vendedor, repositorio.buscarPorLegajo("ZZ-TEST-V").orElseThrow());
        assertEquals(admin, repositorio.buscarPorLegajo("ZZ-TEST-A").orElseThrow());
        assertEquals(HASH, hash("ZZ-TEST-A"));
        assertTrue(repositorio.listar(FuncionEmpleado.VENTA).contains(vendedor));
        assertFalse(repositorio.listar(FuncionEmpleado.VENTA).contains(admin));
        assertTrue(repositorio.listar(null).contains(admin));
    }

    @Test
    void actualizarCambiaLaBajaYConservaElHashCuandoNoSeDaUnoNuevo() throws Exception {
        repositorio.insertar(new Empleado("ZZ-TEST-A", "Luis", "Gómez", FuncionEmpleado.ADMINISTRATIVA,
                "zz-test-admin", false), HASH);
        Empleado deshabilitado = new Empleado("ZZ-TEST-A", "Luis", "Gómez", FuncionEmpleado.ADMINISTRATIVA,
                "zz-test-admin", true);
        assertTrue(repositorio.actualizar(deshabilitado, null));
        assertEquals(deshabilitado, repositorio.buscarPorLegajo("ZZ-TEST-A").orElseThrow());
        assertEquals(HASH, hash("ZZ-TEST-A"));
        assertFalse(repositorio.actualizar(new Empleado("ZZ-NO-EXISTE", "X", "Y", FuncionEmpleado.VENTA, null, false), null));
    }

    @Test
    void administradorQuePasaAVendedorQuedaSinCredenciales() throws Exception {
        repositorio.insertar(new Empleado("ZZ-TEST-A", "Luis", "Gómez", FuncionEmpleado.ADMINISTRATIVA,
                "zz-test-admin", false), HASH);
        assertTrue(repositorio.actualizar(new Empleado("ZZ-TEST-A", "Luis", "Gómez", FuncionEmpleado.VENTA,
                null, false), null));
        assertNull(repositorio.buscarPorLegajo("ZZ-TEST-A").orElseThrow().nombreUsuario());
        assertNull(hash("ZZ-TEST-A"));
    }

    @Test
    void legajoRepetidoDevuelveElMensajeDelCampo() throws Exception {
        repositorio.insertar(new Empleado("ZZ-TEST-V", "Ana", "Pérez", FuncionEmpleado.VENTA, null, false), null);
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class, () -> repositorio.insertar(
                new Empleado("ZZ-TEST-V", "Otra", "Persona", FuncionEmpleado.VENTA, null, false), null));
        assertEquals("legajo", error.getCampo());
    }

    @Test
    void usuarioRepetidoDevuelveElMensajeDelCampo() throws Exception {
        repositorio.insertar(new Empleado("ZZ-TEST-A", "Luis", "Gómez", FuncionEmpleado.ADMINISTRATIVA,
                "zz-test-admin", false), HASH);
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class, () -> repositorio.insertar(
                new Empleado("ZZ-TEST-B", "Otro", "Admin", FuncionEmpleado.ADMINISTRATIVA, "zz-test-admin", false), HASH));
        assertEquals("nombreUsuario", error.getCampo());
    }

    private String hash(String legajo) throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(
                "SELECT hash_contrasena FROM empleado WHERE legajo = ?")) {
            sentencia.setString(1, legajo);
            try (ResultSet fila = sentencia.executeQuery()) {
                assertTrue(fila.next());
                return fila.getString(1);
            }
        }
    }

    /** Wraps the test connection so the repository cannot close it, commit or change autocommit. */
    private static Connection sinCerrarNiConfirmar(Connection real) {
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class}, (proxy, metodo, args) -> switch (metodo.getName()) {
                    case "close", "commit", "setAutoCommit" -> null;
                    default -> {
                        try {
                            yield metodo.invoke(real, args);
                        } catch (InvocationTargetException e) {
                            throw e.getCause();
                        }
                    }
                });
    }
}
