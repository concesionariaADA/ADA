package com.ada.servicio;

import com.ada.dominio.Automovil;
import com.ada.dominio.Condicion;
import com.ada.dominio.DatoInvalidoException;
import com.ada.dominio.EstadoUnidad;
import com.ada.dominio.EstiloMotocicleta;
import com.ada.dominio.Motocicleta;
import com.ada.dominio.TipoCarroceria;
import com.ada.dominio.TipoVehiculo;
import com.ada.dominio.Transmision;
import com.ada.dominio.Vehiculo;
import com.ada.dominio.VehiculoDuplicadoException;
import com.ada.dominio.VehiculoNoEncontradoException;
import com.ada.persistencia.CatalogoVehiculos;
import com.ada.persistencia.ElementoCatalogo;
import com.ada.persistencia.RepositorioVehiculos;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServicioStockTest {

    /** In-memory stock: active vehicles by id plus every serial number ever used. */
    private static final class RepositorioEnMemoria implements RepositorioVehiculos {
        final Map<Long, Vehiculo> activos = new LinkedHashMap<>();
        final Set<String> seriesUsadas = new HashSet<>();
        /** Serial number as last saved, like the database row (the objects may change later). */
        final Map<Long, String> serieGuardada = new LinkedHashMap<>();
        int guardados;
        private long siguienteId = 1;

        @Override
        public Vehiculo guardar(Vehiculo vehiculo) {
            guardados++;
            if (vehiculo.getId() == null) {
                vehiculo.setId(siguienteId++);
            }
            activos.put(vehiculo.getId(), vehiculo);
            String anterior = serieGuardada.put(vehiculo.getId(), vehiculo.getNumeroSerie().toUpperCase());
            if (anterior != null) {
                seriesUsadas.remove(anterior);
            }
            seriesUsadas.add(vehiculo.getNumeroSerie().toUpperCase());
            return vehiculo;
        }

        @Override
        public Optional<Vehiculo> buscarPorId(Long id) {
            return Optional.ofNullable(activos.get(id));
        }

        @Override
        public List<Vehiculo> listarTodos() {
            return new ArrayList<>(activos.values());
        }

        @Override
        public boolean eliminar(Long id) {
            return activos.remove(id) != null;
        }

        @Override
        public List<Vehiculo> buscarPorMarca(String texto) {
            return activos.values().stream()
                    .filter(v -> v.getMarca().toLowerCase().contains(texto.toLowerCase())).toList();
        }

        @Override
        public Optional<Vehiculo> buscarPorNumeroSerie(String numeroSerie) {
            return activos.values().stream()
                    .filter(v -> v.getNumeroSerie().equalsIgnoreCase(numeroSerie.trim())).findFirst();
        }

        @Override
        public boolean existeNumeroSerie(String numeroSerie, Long excluirId) {
            boolean propio = excluirId != null
                    && numeroSerie.equalsIgnoreCase(serieGuardada.get(excluirId));
            return seriesUsadas.contains(numeroSerie.toUpperCase()) && !propio;
        }
    }

    private static final class CatalogoEnMemoria implements CatalogoVehiculos {
        final List<String> creados = new ArrayList<>();

        @Override
        public List<ElementoCatalogo> buscarMarcas(TipoVehiculo tipo, String texto) {
            return List.of(new ElementoCatalogo(1, "Honda"));
        }

        @Override
        public List<ElementoCatalogo> listarModelos(int marcaId, TipoVehiculo tipo) {
            return List.of(new ElementoCatalogo(2, "Wave"));
        }

        @Override
        public int crearModelo(int marcaId, TipoVehiculo tipo, String nombre) {
            creados.add(marcaId + "/" + tipo + "/" + nombre);
            return 99;
        }
    }

    private final RepositorioEnMemoria repositorio = new RepositorioEnMemoria();
    private final CatalogoEnMemoria catalogo = new CatalogoEnMemoria();
    private final ServicioStock servicio = new ServicioStock(repositorio, catalogo);

    private static Automovil auto(String vin) {
        Automovil auto = new Automovil();
        auto.setNumeroSerie(vin);
        auto.setModeloId(1);
        auto.setMarca("Toyota");
        auto.setModelo("Etios");
        auto.setAnio(2023);
        auto.setColor(" Rojo ");
        auto.setKilometraje(0);
        auto.setPrecio(new BigDecimal("100"));
        auto.setCondicion(Condicion.NUEVA);
        auto.setEstado(EstadoUnidad.DISPONIBLE);
        auto.setTransmision(Transmision.MECANICA);
        auto.setCarroceria(TipoCarroceria.SEDAN);
        return auto;
    }

    private static Motocicleta moto(String cuadro) {
        Motocicleta moto = new Motocicleta();
        moto.setNumeroSerie(cuadro);
        moto.setModeloId(2);
        moto.setMarca("Honda");
        moto.setModelo("Wave");
        moto.setAnio(2021);
        moto.setColor("Negro");
        moto.setKilometraje(500);
        moto.setPrecio(new BigDecimal("50"));
        moto.setCondicion(Condicion.USADA);
        moto.setEstado(EstadoUnidad.DISPONIBLE);
        moto.setTransmision(Transmision.MECANICA);
        moto.setEstilo(EstiloMotocicleta.CALLE);
        moto.setCilindrada(110);
        return moto;
    }

    @Test
    void registrarNormalizaValidaYGuarda() throws Exception {
        Vehiculo guardado = servicio.registrar(auto(" 8ajba3cd1n1234567 "));
        assertEquals(1L, guardado.getId());
        assertEquals("8AJBA3CD1N1234567", guardado.getNumeroSerie());
        assertEquals("Rojo", guardado.getColor());
        assertEquals(List.of(guardado), servicio.listarStock());
    }

    @Test
    void registrarRechazaDatosInvalidosSinGuardar() {
        Automovil auto = auto("8AJBA3CD1N1234567");
        auto.setPrecio(BigDecimal.ZERO);
        DatoInvalidoException e = assertThrows(DatoInvalidoException.class, () -> servicio.registrar(auto));
        assertEquals("El precio debe ser mayor a cero.", e.getMessage());
        assertEquals(0, repositorio.guardados);
        assertTrue(servicio.listarStock().isEmpty());
    }

    @Test
    void registrarRechazaNumeroDeSerieRepetidoRn01() throws Exception {
        servicio.registrar(auto("8AJBA3CD1N1234567"));
        VehiculoDuplicadoException e = assertThrows(VehiculoDuplicadoException.class,
                () -> servicio.registrar(auto("8ajba3cd1n1234567")));
        assertEquals("Ya existe un vehículo con número de serie 8AJBA3CD1N1234567.", e.getMessage());
        assertEquals(1, repositorio.guardados);
        assertEquals(1, servicio.listarStock().size());
    }

    @Test
    void registrarRechazaVehiculoQueYaTieneId() {
        Automovil auto = auto("8AJBA3CD1N1234567");
        auto.setId(4L);
        DatoInvalidoException e = assertThrows(DatoInvalidoException.class, () -> servicio.registrar(auto));
        assertEquals("Un vehículo nuevo no tiene id.", e.getMessage());
        assertEquals(0, repositorio.guardados);
    }

    @Test
    void modificarConservaSuPropioNumeroDeSerie() throws Exception {
        Vehiculo auto = servicio.registrar(auto("8AJBA3CD1N1234567"));
        auto.setColor("Verde");
        servicio.modificar(auto);
        assertEquals("Verde", servicio.buscarPorId(auto.getId()).getColor());
        assertEquals(2, repositorio.guardados);
    }

    @Test
    void modificarRechazaInexistenteODuplicado() throws Exception {
        servicio.registrar(auto("8AJBA3CD1N1234567"));
        Vehiculo otro = servicio.registrar(auto("8AJBA3CD1N7654321"));

        Automovil fantasma = auto("8AJBA3CD1N0000000");
        fantasma.setId(50L);
        assertEquals("No existe un vehículo con id 50.",
                assertThrows(VehiculoNoEncontradoException.class, () -> servicio.modificar(fantasma)).getMessage());

        otro.setNumeroSerie("8AJBA3CD1N1234567");
        assertThrows(VehiculoDuplicadoException.class, () -> servicio.modificar(otro));
        assertEquals(2, repositorio.guardados);
    }

    @Test
    void verificarNumeroSerieDisponibleIgnoraMayusculasYExcluyeElPropioRn01() throws Exception {
        Vehiculo auto = servicio.registrar(auto("8AJBA3CD1N1234567"));
        VehiculoDuplicadoException e = assertThrows(VehiculoDuplicadoException.class,
                () -> servicio.verificarNumeroSerieDisponible(" 8ajba3cd1n1234567 ", null));
        assertEquals("Ya existe un vehículo con número de serie 8AJBA3CD1N1234567.", e.getMessage());
        assertEquals("8AJBA3CD1N1234567", e.getNumeroSerie());
        assertDoesNotThrow(() -> servicio.verificarNumeroSerieDisponible("8ajba3cd1n1234567", auto.getId()));
        assertDoesNotThrow(() -> servicio.verificarNumeroSerieDisponible("8AJBA3CD1N7654321", null));

        // A deleted vehicle keeps its serial number taken (RN01).
        servicio.darDeBaja(auto.getId());
        assertThrows(VehiculoDuplicadoException.class,
                () -> servicio.verificarNumeroSerieDisponible("8AJBA3CD1N1234567", null));
        assertEquals(1, repositorio.guardados);
    }

    @Test
    void buscarPorIdYDarDeBajaInformanSiNoExiste() throws Exception {
        assertThrows(VehiculoNoEncontradoException.class, () -> servicio.buscarPorId(8L));
        Vehiculo moto = servicio.registrar(moto("CUADRO-1"));
        servicio.darDeBaja(moto.getId());
        assertTrue(servicio.listarStock().isEmpty());
        assertEquals("No existe un vehículo con id " + moto.getId() + ".",
                assertThrows(VehiculoNoEncontradoException.class,
                        () -> servicio.darDeBaja(moto.getId())).getMessage());
    }

    @Test
    void buscarPorNumeroSerieIgnoraMayusculasYEspaciosYSoloEncuentraActivos() throws Exception {
        Vehiculo auto = servicio.registrar(auto("8AJBA3CD1N1234567"));
        Vehiculo moto = servicio.registrar(moto("CUADRO-1"));

        assertEquals(auto, servicio.buscarPorNumeroSerie(" 8ajba3cd1n1234567 "));
        assertEquals(auto.getId(), servicio.buscarPorNumeroSerie("8AJBA3CD1N1234567").getId());
        assertEquals(moto, servicio.buscarPorNumeroSerie("cuadro-1"));

        VehiculoNoEncontradoException e = assertThrows(VehiculoNoEncontradoException.class,
                () -> servicio.buscarPorNumeroSerie(" xyz-9 "));
        assertEquals("No existe un vehículo con número de serie XYZ-9.", e.getMessage());
        assertEquals("XYZ-9", e.getNumeroSerie());

        // A deleted vehicle is not found any more.
        servicio.darDeBaja(moto.getId());
        assertEquals("No existe un vehículo con número de serie CUADRO-1.",
                assertThrows(VehiculoNoEncontradoException.class,
                        () -> servicio.buscarPorNumeroSerie("CUADRO-1")).getMessage());

        for (String vacio : new String[]{"", "   ", null}) {
            DatoInvalidoException invalido = assertThrows(DatoInvalidoException.class,
                    () -> servicio.buscarPorNumeroSerie(vacio));
            assertEquals("El número de serie es obligatorio.", invalido.getMessage());
            assertEquals("numeroSerie", invalido.getCampo());
        }
        assertEquals(2, repositorio.guardados);
    }

    @Test
    void noEncontradoPorIdConservaSuMensaje() {
        VehiculoNoEncontradoException e = assertThrows(VehiculoNoEncontradoException.class,
                () -> servicio.buscarPorId(8L));
        assertEquals("No existe un vehículo con id 8.", e.getMessage());
        assertEquals(8L, e.getId());
    }

    @Test
    void buscarPorMarcaExigeTexto() throws Exception {
        Vehiculo auto = servicio.registrar(auto("8AJBA3CD1N1234567"));
        servicio.registrar(moto("CUADRO-1"));
        assertEquals(List.of(auto), servicio.buscarPorMarca("toy"));
        DatoInvalidoException e = assertThrows(DatoInvalidoException.class, () -> servicio.buscarPorMarca(" "));
        assertEquals("Ingrese parte del nombre de la marca.", e.getMessage());
    }

    @Test
    void contarPorTipoIncluyeTodosLosTiposEnOrden() throws Exception {
        servicio.registrar(auto("8AJBA3CD1N1234567"));
        servicio.registrar(auto("8AJBA3CD1N7654321"));
        servicio.registrar(moto("CUADRO-1"));
        Map<TipoVehiculo, Long> conteo = servicio.contarPorTipo();
        assertEquals(List.of(TipoVehiculo.AUTOMOVIL, TipoVehiculo.CAMIONETA, TipoVehiculo.MOTOCICLETA),
                List.copyOf(conteo.keySet()));
        assertEquals(List.of(2L, 0L, 1L), List.copyOf(conteo.values()));
    }

    @Test
    void contarPorCondicionIncluyeTodasLasCondicionesEnOrdenYSoloLosActivos() throws Exception {
        Map<Condicion, Long> vacio = servicio.contarPorCondicion();
        assertEquals(List.of(Condicion.NUEVA, Condicion.USADA), List.copyOf(vacio.keySet()));
        assertEquals(List.of(0L, 0L), List.copyOf(vacio.values()));

        servicio.registrar(auto("8AJBA3CD1N1234567"));
        Vehiculo borrado = servicio.registrar(auto("8AJBA3CD1N7654321"));
        servicio.registrar(moto("CUADRO-1"));
        servicio.registrar(moto("CUADRO-2"));
        servicio.darDeBaja(borrado.getId());
        Map<Condicion, Long> conteo = servicio.contarPorCondicion();
        assertEquals(List.of(Condicion.NUEVA, Condicion.USADA), List.copyOf(conteo.keySet()));
        assertEquals(List.of(1L, 2L), List.copyOf(conteo.values()));
    }

    @Test
    void contarPorEstadoIncluyeTodosLosEstadosEnOrdenYSoloLosActivos() throws Exception {
        List<EstadoUnidad> orden = List.of(EstadoUnidad.DISPONIBLE, EstadoUnidad.RESERVADA, EstadoUnidad.VENDIDA,
                EstadoUnidad.FUERA_DE_EXHIBICION);
        Map<EstadoUnidad, Long> vacio = servicio.contarPorEstado();
        assertEquals(orden, List.copyOf(vacio.keySet()));
        assertEquals(List.of(0L, 0L, 0L, 0L), List.copyOf(vacio.values()));

        servicio.registrar(auto("8AJBA3CD1N1234567"));
        Vehiculo borrado = auto("8AJBA3CD1N7654321");
        borrado.setEstado(EstadoUnidad.VENDIDA);
        servicio.registrar(borrado);
        Motocicleta reservada = moto("CUADRO-1");
        reservada.setEstado(EstadoUnidad.RESERVADA);
        servicio.registrar(reservada);
        Motocicleta fuera = moto("CUADRO-2");
        fuera.setEstado(EstadoUnidad.FUERA_DE_EXHIBICION);
        servicio.registrar(fuera);
        Motocicleta otraFuera = moto("CUADRO-3");
        otraFuera.setEstado(EstadoUnidad.FUERA_DE_EXHIBICION);
        servicio.registrar(otraFuera);
        servicio.darDeBaja(borrado.getId());
        Map<EstadoUnidad, Long> conteo = servicio.contarPorEstado();
        assertEquals(orden, List.copyOf(conteo.keySet()));
        assertEquals(List.of(1L, 1L, 0L, 2L), List.copyOf(conteo.values()));
    }

    @Test
    void listarPorTipoDevuelveSoloLosActivosDelTipoEnOrden() throws Exception {
        Vehiculo primero = servicio.registrar(auto("8AJBA3CD1N1234567"));
        Vehiculo moto = servicio.registrar(moto("CUADRO-1"));
        Vehiculo segundo = servicio.registrar(auto("8AJBA3CD1N7654321"));

        assertEquals(List.of(primero, segundo), servicio.listarPorTipo(TipoVehiculo.AUTOMOVIL));
        assertEquals(List.of(moto), servicio.listarPorTipo(TipoVehiculo.MOTOCICLETA));
        assertTrue(servicio.listarPorTipo(TipoVehiculo.CAMIONETA).isEmpty());

        // A deleted vehicle is not listed any more.
        servicio.darDeBaja(moto.getId());
        assertTrue(servicio.listarPorTipo(TipoVehiculo.MOTOCICLETA).isEmpty());
        assertEquals(List.of(primero, segundo), servicio.listarPorTipo(TipoVehiculo.AUTOMOVIL));
        assertThrows(NullPointerException.class, () -> servicio.listarPorTipo(null));
        assertEquals(3, repositorio.guardados);
    }

    @Test
    void crearModeloExigeNombre() throws Exception {
        assertEquals(99, servicio.crearModelo(1, TipoVehiculo.MOTOCICLETA, "  CG 150  "));
        assertEquals(List.of("1/MOTOCICLETA/CG 150"), catalogo.creados);
        DatoInvalidoException e = assertThrows(DatoInvalidoException.class,
                () -> servicio.crearModelo(1, TipoVehiculo.MOTOCICLETA, ""));
        assertEquals("El nombre del modelo es obligatorio.", e.getMessage());
        assertEquals(1, catalogo.creados.size());
    }
}
