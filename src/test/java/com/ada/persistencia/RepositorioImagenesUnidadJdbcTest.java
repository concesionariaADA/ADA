package com.ada.persistencia;

import com.ada.dominio.Automovil;
import com.ada.dominio.Condicion;
import com.ada.dominio.EstadoUnidad;
import com.ada.dominio.TipoCarroceria;
import com.ada.dominio.TipoVehiculo;
import com.ada.dominio.Transmision;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Runs the vehicle web image repository (S7) against the configured database inside one
 * transaction that is always rolled back. Skipped when the database is not reachable.
 */
class RepositorioImagenesUnidadJdbcTest {

    private static final String PRIMERA = "/img/vehiculos/00000000-0000-0000-0000-000000000001.png";
    private static final String SEGUNDA = "/img/vehiculos/00000000-0000-0000-0000-000000000002.jpg";

    private Connection conexion;
    private RepositorioImagenesUnidadJdbc imagenes;
    private long unidadId;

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
        imagenes = new RepositorioImagenesUnidadJdbc(compartida);
        unidadId = nuevaUnidad(compartida);
    }

    @AfterEach
    void deshacer() throws SQLException {
        if (conexion != null) {
            conexion.rollback();
            conexion.close();
        }
    }

    /**
     * Wraps the test connection so the repository cannot close it, commit, roll it back or change
     * autocommit: the test's own rollback in {@link #deshacer()} undoes everything. (The failing
     * case writes nothing before it fails, so skipping its rollback changes nothing.)
     */
    private static Connection sinCerrarNiConfirmar(Connection real) {
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class}, (proxy, metodo, args) -> switch (metodo.getName()) {
                    case "close", "commit", "setAutoCommit" -> null;
                    case "rollback" -> args == null ? null : metodo.invoke(real, args);
                    default -> metodo.invoke(real, args);
                });
    }

    private static long nuevaUnidad(FuenteConexiones fuente) {
        CatalogoVehiculosJdbc catalogo = new CatalogoVehiculosJdbc(fuente);
        List<ElementoCatalogo> marcas = catalogo.buscarMarcas(TipoVehiculo.AUTOMOVIL, "");
        assumeTrue(!marcas.isEmpty(), "no car brands");
        int marcaId = marcas.get(0).getId();
        List<ElementoCatalogo> modelos = catalogo.listarModelos(marcaId, TipoVehiculo.AUTOMOVIL);
        int modeloId = modelos.isEmpty()
                ? catalogo.crearModelo(marcaId, TipoVehiculo.AUTOMOVIL, "Modelo de prueba")
                : modelos.get(0).getId();
        Automovil auto = new Automovil();
        auto.setNumeroSerie("TESTIMG0000000001");
        auto.setModeloId(modeloId);
        auto.setAnio(2023);
        auto.setColor("Rojo");
        auto.setKilometraje(0);
        auto.setPrecio(new BigDecimal("1000000.00"));
        auto.setCondicion(Condicion.NUEVA);
        auto.setEstado(EstadoUnidad.DISPONIBLE);
        auto.setTransmision(Transmision.MECANICA);
        auto.setCarroceria(TipoCarroceria.SEDAN);
        return new RepositorioVehiculosJdbc(fuente).guardar(auto).getId();
    }

    private List<String> filas() throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(
                "SELECT ruta || ':' || orden FROM imagen_unidad WHERE unidad_id = ? ORDER BY id")) {
            sentencia.setLong(1, unidadId);
            try (ResultSet fila = sentencia.executeQuery()) {
                List<String> resultado = new java.util.ArrayList<>();
                while (fila.next()) {
                    resultado.add(fila.getString(1));
                }
                return resultado;
            }
        }
    }

    @Test
    void sinImagenDevuelveVacio() {
        assertEquals(Optional.empty(), imagenes.buscarImagenWeb(unidadId));
    }

    @Test
    void guardaLaImagenConOrdenUno() throws Exception {
        imagenes.guardarImagenWeb(unidadId, PRIMERA);
        assertEquals(List.of(PRIMERA + ":1"), filas());
        assertEquals(Optional.of(PRIMERA), imagenes.buscarImagenWeb(unidadId));
    }

    @Test
    void otraImagenReemplazaLaFilaDeOrdenUnoSinAgregarOtra() throws Exception {
        imagenes.guardarImagenWeb(unidadId, PRIMERA);
        imagenes.guardarImagenWeb(unidadId, SEGUNDA);
        assertEquals(List.of(SEGUNDA + ":1"), filas());
        assertEquals(Optional.of(SEGUNDA), imagenes.buscarImagenWeb(unidadId));
    }

    @Test
    void unidadInexistenteFallaSinGuardar() throws Exception {
        PersistenciaException error = assertThrows(PersistenciaException.class,
                () -> imagenes.guardarImagenWeb(Long.MAX_VALUE, PRIMERA));
        assertInstanceOf(SQLException.class, error.getCause());
    }
}
