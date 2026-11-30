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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Runs the vehicle repository against the configured database inside one transaction that
 * is always rolled back, so no test data is left behind. Skipped when the database is not
 * reachable.
 */
class RepositorioVehiculosJdbcTest {

    private Connection conexion;
    private RepositorioVehiculosJdbc repositorio;
    private CatalogoVehiculosJdbc catalogo;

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
        repositorio = new RepositorioVehiculosJdbc(compartida);
        catalogo = new CatalogoVehiculosJdbc(compartida);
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
                    case "rollback" -> {
                        if (args == null) {
                            throw new IllegalStateException("unexpected rollback in test");
                        }
                        yield metodo.invoke(real, args);
                    }
                    default -> metodo.invoke(real, args);
                });
    }

    private ElementoCatalogo primeraMarca(TipoVehiculo tipo) {
        List<ElementoCatalogo> marcas = catalogo.buscarMarcas(tipo, "");
        assumeTrue(!marcas.isEmpty(), "no brands for " + tipo);
        return marcas.get(0);
    }

    private int modeloPara(TipoVehiculo tipo) {
        ElementoCatalogo marca = primeraMarca(tipo);
        List<ElementoCatalogo> modelos = catalogo.listarModelos(marca.getId(), tipo);
        if (!modelos.isEmpty()) {
            return modelos.get(0).getId();
        }
        return catalogo.crearModelo(marca.getId(), tipo, "Modelo de prueba");
    }

    private <T extends Vehiculo> T completar(T vehiculo, String numeroSerie) {
        vehiculo.setNumeroSerie(numeroSerie);
        vehiculo.setModeloId(modeloPara(vehiculo.getTipo()));
        vehiculo.setAnio(2022);
        vehiculo.setColor("Azul");
        vehiculo.setKilometraje(12000);
        vehiculo.setPrecio(new BigDecimal("1500000.50"));
        vehiculo.setCondicion(Condicion.USADA);
        vehiculo.setEstado(EstadoUnidad.DISPONIBLE);
        vehiculo.setTransmision(Transmision.MECANICA);
        return vehiculo;
    }

    @Test
    void guardaYLeeLosTresTiposConSusDatosPropios() {
        Automovil auto = completar(new Automovil(), "TESTVIN0000000001");
        auto.setCarroceria(TipoCarroceria.COUPE);
        Camioneta camioneta = completar(new Camioneta(), "TESTVIN0000000002");
        camioneta.setCabina(TipoCabina.DOBLE);
        camioneta.setTraccion(Traccion.T4X4);
        Motocicleta moto = completar(new Motocicleta(), "TEST-CUADRO-3");
        moto.setEstilo(EstiloMotocicleta.DEPORTIVA);
        moto.setCilindrada(250);

        for (Vehiculo vehiculo : List.of(auto, camioneta, moto)) {
            Vehiculo guardado = repositorio.guardar(vehiculo);
            assertNotNull(guardado.getId());
            Vehiculo leido = repositorio.buscarPorId(guardado.getId()).orElseThrow();
            assertEquals(vehiculo, leido);
            assertEquals(vehiculo.getClass(), leido.getClass());
            assertEquals(vehiculo.getDetalleTipo(), leido.getDetalleTipo());
            assertEquals(new BigDecimal("1500000.50"), leido.getPrecio());
            assertEquals(2022, leido.getAnio());
            assertEquals(12000, leido.getKilometraje());
            assertEquals(Condicion.USADA, leido.getCondicion());
            assertEquals(EstadoUnidad.DISPONIBLE, leido.getEstado());
            assertEquals(Transmision.MECANICA, leido.getTransmision());
            assertFalse(leido.getMarca().isBlank());
            assertFalse(leido.getModelo().isBlank());
        }
        assertTrue(repositorio.listarTodos().containsAll(List.of(auto, camioneta, moto)));
    }

    @Test
    void modificaDatosComunesYPropios() {
        Camioneta camioneta = completar(new Camioneta(), "TESTVIN0000000004");
        camioneta.setCabina(TipoCabina.SIMPLE);
        camioneta.setTraccion(Traccion.T4X2);
        Long id = repositorio.guardar(camioneta).getId();

        camioneta.setColor("Negro");
        camioneta.setPrecio(new BigDecimal("999"));
        camioneta.setEstado(EstadoUnidad.RESERVADA);
        camioneta.setTraccion(Traccion.T4X4);
        repositorio.guardar(camioneta);

        Camioneta leida = (Camioneta) repositorio.buscarPorId(id).orElseThrow();
        assertEquals("Negro", leida.getColor());
        assertEquals(new BigDecimal("999.00"), leida.getPrecio());
        assertEquals(EstadoUnidad.RESERVADA, leida.getEstado());
        assertEquals(Traccion.T4X4, leida.getTraccion());
    }

    @Test
    void eliminarEsBajaLogicaYOcultaElVehiculo() {
        Automovil auto = completar(new Automovil(), "TESTVIN0000000005");
        auto.setCarroceria(TipoCarroceria.SEDAN);
        Long id = repositorio.guardar(auto).getId();

        assertTrue(repositorio.eliminar(id));
        assertEquals(Optional.empty(), repositorio.buscarPorId(id));
        assertFalse(repositorio.listarTodos().contains(auto));
        assertFalse(repositorio.eliminar(id));
        assertTrue(repositorio.existeNumeroSerie("TESTVIN0000000005", null),
                "the serial number stays taken after a logical delete (RN01)");
    }

    @Test
    void buscaPorMarcaYDetectaNumeroDeSerieRepetido() {
        Automovil auto = completar(new Automovil(), "TESTVIN0000000006");
        auto.setCarroceria(TipoCarroceria.HATCHBACK);
        Long id = repositorio.guardar(auto).getId();
        String marca = repositorio.buscarPorId(id).orElseThrow().getMarca();

        List<Vehiculo> encontrados = repositorio.buscarPorMarca(marca.substring(0, 2).toLowerCase());
        assertTrue(encontrados.contains(auto));
        assertInstanceOf(Automovil.class, encontrados.get(encontrados.indexOf(auto)));
        assertTrue(repositorio.existeNumeroSerie("testvin0000000006", null));
        assertFalse(repositorio.existeNumeroSerie("TESTVIN0000000006", id));
        assertFalse(repositorio.existeNumeroSerie("NO-EXISTE-123", null));
    }

    @Test
    void buscaPorNumeroSerieActivoIgnorandoMayusculas() {
        Motocicleta moto = completar(new Motocicleta(), "TEST-CUADRO-7");
        moto.setEstilo(EstiloMotocicleta.CALLE);
        moto.setCilindrada(110);
        Long id = repositorio.guardar(moto).getId();
        Automovil auto = completar(new Automovil(), "TESTVIN0000000008");
        auto.setCarroceria(TipoCarroceria.SEDAN);
        Long idBaja = repositorio.guardar(auto).getId();
        repositorio.eliminar(idBaja);

        Vehiculo encontrado = repositorio.buscarPorNumeroSerie(" test-cuadro-7 ").orElseThrow();
        assertEquals(id, encontrado.getId());
        assertInstanceOf(Motocicleta.class, encontrado);
        assertEquals("TEST-CUADRO-7", encontrado.getNumeroSerie());
        assertEquals(110, ((Motocicleta) encontrado).getCilindrada());
        assertEquals(Optional.empty(), repositorio.buscarPorNumeroSerie("TESTVIN0000000008"),
                "a deleted vehicle is not found");
        assertEquals(Optional.empty(), repositorio.buscarPorNumeroSerie("NO-EXISTE-123"));
        // Exact match: a LIKE wildcard does not match anything.
        assertEquals(Optional.empty(), repositorio.buscarPorNumeroSerie("TEST-CUADRO-%"));
    }

    @Test
    void catalogoCreaModelosDeLaMarcaYTipo() {
        ElementoCatalogo marca = primeraMarca(TipoVehiculo.MOTOCICLETA);
        int id = catalogo.crearModelo(marca.getId(), TipoVehiculo.MOTOCICLETA, "Modelo nuevo ADA");
        assertTrue(catalogo.listarModelos(marca.getId(), TipoVehiculo.MOTOCICLETA)
                .contains(new ElementoCatalogo(id, "Modelo nuevo ADA")));
    }
}
