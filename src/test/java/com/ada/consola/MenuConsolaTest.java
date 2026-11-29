package com.ada.consola;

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
import com.ada.persistencia.CatalogoVehiculos;
import com.ada.persistencia.ElementoCatalogo;
import com.ada.persistencia.PersistenciaException;
import com.ada.persistencia.RepositorioVehiculos;
import com.ada.servicio.ServicioStock;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Drives the console menu with scripted input over in-memory fakes (no database, no terminal). */
class MenuConsolaTest {

    private static final String OPCION_INVALIDA = "⚠ Opción inválida, ingrese un número entre 0 y 6.";
    private static final String MENU = "=== ADA - Concesionaria ===\n"
            + "1. Listar stock\n"
            + "2. Alta de vehículo\n"
            + "3. Buscar por marca\n"
            + "4. Modificar vehículo\n"
            + "5. Baja de vehículo\n"
            + "6. Resumen por tipo\n"
            + "0. Salir\n"
            + "Opción: ";

    /** In-memory stock: active vehicles by id plus every serial number ever used. */
    private static final class RepositorioEnMemoria implements RepositorioVehiculos {
        final Map<Long, Vehiculo> activos = new LinkedHashMap<>();
        final Set<String> seriesUsadas = new HashSet<>();
        final Map<Long, String> serieGuardada = new LinkedHashMap<>();
        int guardados;
        boolean fallar;
        private long siguienteId = 1;

        private void comprobarConexion() {
            if (fallar) {
                throw new PersistenciaException("Sin conexión", null);
            }
        }

        @Override
        public Vehiculo guardar(Vehiculo vehiculo) {
            comprobarConexion();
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
            comprobarConexion();
            return Optional.ofNullable(activos.get(id));
        }

        @Override
        public List<Vehiculo> listarTodos() {
            comprobarConexion();
            return new ArrayList<>(activos.values());
        }

        @Override
        public boolean eliminar(Long id) {
            comprobarConexion();
            return activos.remove(id) != null;
        }

        @Override
        public List<Vehiculo> buscarPorMarca(String texto) {
            comprobarConexion();
            return activos.values().stream()
                    .filter(v -> v.getMarca().toLowerCase().contains(texto.toLowerCase())).toList();
        }

        @Override
        public boolean existeNumeroSerie(String numeroSerie, Long excluirId) {
            comprobarConexion();
            boolean propio = excluirId != null
                    && numeroSerie.equalsIgnoreCase(serieGuardada.get(excluirId));
            return seriesUsadas.contains(numeroSerie.toUpperCase()) && !propio;
        }
    }

    /** In-memory catalog: brands by type and models by brand. */
    private static final class CatalogoEnMemoria implements CatalogoVehiculos {
        final Map<TipoVehiculo, List<ElementoCatalogo>> marcas = new HashMap<>();
        final Map<Integer, List<ElementoCatalogo>> modelos = new HashMap<>();
        final List<String> creados = new ArrayList<>();

        @Override
        public List<ElementoCatalogo> buscarMarcas(TipoVehiculo tipo, String texto) {
            return marcas.getOrDefault(tipo, List.of()).stream()
                    .filter(m -> m.getNombre().toLowerCase().contains(texto.toLowerCase())).toList();
        }

        @Override
        public List<ElementoCatalogo> listarModelos(int marcaId, TipoVehiculo tipo) {
            return modelos.getOrDefault(marcaId, List.of());
        }

        @Override
        public int crearModelo(int marcaId, TipoVehiculo tipo, String nombre) {
            creados.add(marcaId + "/" + tipo + "/" + nombre);
            return 99;
        }
    }

    private final RepositorioEnMemoria repositorio = new RepositorioEnMemoria();
    private final CatalogoEnMemoria catalogo = new CatalogoEnMemoria();

    MenuConsolaTest() {
        catalogo.marcas.put(TipoVehiculo.AUTOMOVIL, List.of(new ElementoCatalogo(1, "Toyota")));
        catalogo.marcas.put(TipoVehiculo.CAMIONETA, List.of(new ElementoCatalogo(1, "Toyota"),
                new ElementoCatalogo(3, "Ford")));
        catalogo.marcas.put(TipoVehiculo.MOTOCICLETA, List.of(new ElementoCatalogo(2, "Honda")));
        catalogo.modelos.put(1, List.of(new ElementoCatalogo(10, "Etios"), new ElementoCatalogo(11, "Corolla")));
        List<ElementoCatalogo> muchos = new ArrayList<>();
        for (int i = 1; i <= 25; i++) {
            muchos.add(new ElementoCatalogo(300 + i, String.format("Ranger %02d", i)));
        }
        catalogo.modelos.put(3, muchos);
    }

    /** Runs the menu with the scripted lines and returns the output with "\n" line ends. */
    private String ejecutar(String... lineas) {
        String entrada = lineas.length == 0 ? "" : String.join("\n", lineas) + "\n";
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream salida = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        MenuConsola menu = new MenuConsola(new ServicioStock(repositorio, catalogo),
                new ByteArrayInputStream(entrada.getBytes(StandardCharsets.UTF_8)), salida);
        menu.ejecutar();
        return bytes.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    private static int contar(String texto, String buscado) {
        int veces = 0;
        for (int i = texto.indexOf(buscado); i >= 0; i = texto.indexOf(buscado, i + 1)) {
            veces++;
        }
        return veces;
    }

    private Automovil autoGuardado(String vin) {
        Automovil auto = new Automovil();
        auto.setNumeroSerie(vin);
        auto.setModeloId(10);
        auto.setMarca("Toyota");
        auto.setModelo("Etios");
        auto.setAnio(2023);
        auto.setColor("Rojo");
        auto.setKilometraje(0);
        auto.setPrecio(new BigDecimal("100"));
        auto.setCondicion(Condicion.NUEVA);
        auto.setEstado(EstadoUnidad.DISPONIBLE);
        auto.setTransmision(Transmision.MECANICA);
        auto.setCarroceria(TipoCarroceria.SEDAN);
        return (Automovil) repositorio.guardar(auto);
    }

    private Motocicleta motoGuardada(String cuadro) {
        Motocicleta moto = new Motocicleta();
        moto.setNumeroSerie(cuadro);
        moto.setModeloId(20);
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
        return (Motocicleta) repositorio.guardar(moto);
    }

    @Test
    void muestraElMenuYSaleConCero() {
        String salida = ejecutar("0");
        assertTrue(salida.startsWith(MENU), salida);
        assertEquals(1, contar(salida, MENU));
    }

    @Test
    void opcionInvalidaAvisaYVuelveAPedir() {
        String salida = ejecutar("9", "abc", "", "-1", "1", "0");
        assertEquals(4, contar(salida, OPCION_INVALIDA), salida);
        assertTrue(salida.contains("No hay vehículos en stock."), salida);
        assertEquals(2, contar(salida, MENU), salida);
    }

    @Test
    void finDeEntradaTerminaSinExcepcion() {
        assertTrue(ejecutar().startsWith(MENU));
        // EOF in the middle of an alta also ends cleanly and saves nothing.
        String salida = ejecutar("2", "1", "toy");
        assertTrue(salida.contains("Toyota"), salida);
        assertEquals(0, repositorio.guardados);
    }

    @Test
    void altaDeAutomovilNuevoNoPideKilometraje() {
        String salida = ejecutar("2", "1", "toy", "1", "2", "8ajba3cd1n1234567", "dos mil", "2024", "Blanco",
                "1", "abc", "25000000.50", "1", "1", "0");

        assertTrue(salida.contains("1. Automóvil"), salida);
        assertTrue(salida.contains("1. Toyota"), salida);
        assertTrue(salida.contains("0. Cargar un modelo nuevo"), salida);
        assertTrue(salida.contains("2. Corolla"), salida);
        assertTrue(salida.contains("Número de chasis (VIN, 17 caracteres): "), salida);
        assertEquals(1, contar(salida, "⚠ Ingrese un número entero."), salida);
        assertTrue(salida.contains("⚠ Ingrese un importe numérico"), salida);
        assertTrue(salida.contains("1. Sedán"), salida);
        assertFalse(salida.contains("Kilometraje"), salida);

        assertEquals(1, repositorio.activos.size());
        Automovil auto = assertInstanceOf(Automovil.class, repositorio.activos.get(1L));
        assertEquals("8AJBA3CD1N1234567", auto.getNumeroSerie());
        assertEquals(11, auto.getModeloId());
        assertEquals("Toyota", auto.getMarca());
        assertEquals("Corolla", auto.getModelo());
        assertEquals(2024, auto.getAnio());
        assertEquals("Blanco", auto.getColor());
        assertEquals(Condicion.NUEVA, auto.getCondicion());
        assertEquals(0, auto.getKilometraje());
        assertEquals(new BigDecimal("25000000.50"), auto.getPrecio());
        assertEquals(Transmision.AUTOMATICA, auto.getTransmision());
        assertEquals(TipoCarroceria.SEDAN, auto.getCarroceria());
        assertEquals(EstadoUnidad.DISPONIBLE, auto.getEstado());
        assertTrue(salida.contains("✔ Vehículo registrado: " + auto), salida);
        assertTrue(salida.endsWith(MENU + "¡Hasta luego!\n"), salida);
    }

    @Test
    void altaDeCamionetaUsadaFiltraModelosYPideKilometraje() {
        // Ford has 25 models, so the menu asks for a filter text first.
        String salida = ejecutar("2", "2", "o", "2", "zzz", "Ranger 2", "3", "8AJBA3CD1N7654321", "2020",
                "Gris", "2", "-", "15000", "18000000", "2", "2", "2", "0");

        assertTrue(salida.contains("1. Toyota"), salida);
        assertTrue(salida.contains("2. Ford"), salida);
        assertTrue(salida.contains("⚠ No hay modelos con ese texto."), salida);
        assertTrue(salida.contains("3. Ranger 22"), salida);
        assertTrue(salida.contains("Kilometraje: "), salida);
        assertTrue(salida.contains("2. Doble"), salida);
        assertTrue(salida.contains("2. 4x4"), salida);

        Camioneta camioneta = assertInstanceOf(Camioneta.class, repositorio.activos.get(1L));
        assertEquals("Ford", camioneta.getMarca());
        assertEquals("Ranger 22", camioneta.getModelo());
        assertEquals(322, camioneta.getModeloId());
        assertEquals(Condicion.USADA, camioneta.getCondicion());
        assertEquals(15000, camioneta.getKilometraje());
        assertEquals(Transmision.MECANICA, camioneta.getTransmision());
        assertEquals(TipoCabina.DOBLE, camioneta.getCabina());
        assertEquals(Traccion.T4X4, camioneta.getTraccion());
        assertTrue(salida.contains("✔ Vehículo registrado: " + camioneta), salida);
    }

    @Test
    void altaDeMotocicletaConModeloNuevo() {
        String salida = ejecutar("2", "3", "xyz", "hon", "1", "0", "CG 150", "cuadro-77", "2025", "Rojo",
                "1", "3500000", "2", "3", "ciento", "150", "0");

        assertTrue(salida.contains("⚠ No se encontraron marcas"), salida);
        assertTrue(salida.contains("Número de cuadro: "), salida);
        assertTrue(salida.contains("3. Scooter"), salida);
        assertEquals(List.of("2/MOTOCICLETA/CG 150"), catalogo.creados);

        Motocicleta moto = assertInstanceOf(Motocicleta.class, repositorio.activos.get(1L));
        assertEquals(99, moto.getModeloId());
        assertEquals("Honda", moto.getMarca());
        assertEquals("CG 150", moto.getModelo());
        assertEquals("CUADRO-77", moto.getNumeroSerie());
        assertEquals(0, moto.getKilometraje());
        assertEquals(EstiloMotocicleta.SCOOTER, moto.getEstilo());
        assertEquals(150, moto.getCilindrada());
        assertTrue(salida.contains("✔ Vehículo registrado: " + moto), salida);
    }

    @Test
    void altaRechazadaPorElServicioMuestraElMensajeYNoGuarda() {
        autoGuardado("8AJBA3CD1N1234567");
        String salida = ejecutar("2", "1", "toy", "1", "1", "8ajba3cd1n1234567", "2024", "Blanco",
                "1", "100", "1", "1", "0");

        assertTrue(salida.contains("⚠ Ya existe un vehículo con número de serie 8AJBA3CD1N1234567."), salida);
        assertFalse(salida.contains("✔"), salida);
        assertEquals(1, repositorio.guardados);
        assertEquals(1, repositorio.activos.size());
        assertEquals(2, contar(salida, MENU), salida);
    }

    @Test
    void listarSinStockYConStock() {
        assertTrue(ejecutar("1", "0").contains("No hay vehículos en stock."));

        Automovil auto = autoGuardado("8AJBA3CD1N1234567");
        Motocicleta moto = motoGuardada("CUADRO-1");
        String salida = ejecutar("1", "0");
        assertTrue(salida.contains(auto + "\n" + moto + "\n"), salida);
        assertFalse(salida.contains("No hay vehículos en stock."), salida);
    }

    @Test
    void buscarPorMarca() {
        Automovil auto = autoGuardado("8AJBA3CD1N1234567");
        Motocicleta moto = motoGuardada("CUADRO-1");

        String salida = ejecutar("3", "toy", "3", "fiat", "0");
        assertTrue(salida.contains("Marca a buscar: "), salida);
        assertTrue(salida.contains(auto.toString()), salida);
        assertFalse(salida.contains(moto.toString()), salida);
        assertTrue(salida.contains("No se encontraron vehículos."), salida);
    }

    @Test
    void modificarConservaLosValoresConEnterVacio() {
        Automovil auto = autoGuardado("8AJBA3CD1N1234567");
        String salida = ejecutar("4", "x", "1", "", "Verde", "", "2", "0");

        assertTrue(salida.contains("⚠ Ingrese un número entero."), salida);
        assertTrue(salida.contains("Precio [100]: "), salida);
        assertTrue(salida.contains("Color [Rojo]: "), salida);
        assertTrue(salida.contains("Kilometraje [0]: "), salida);
        assertTrue(salida.contains("2. Reservada"), salida);
        assertEquals(new BigDecimal("100"), auto.getPrecio());
        assertEquals("Verde", auto.getColor());
        assertEquals(0, auto.getKilometraje());
        assertEquals(EstadoUnidad.RESERVADA, auto.getEstado());
        assertEquals(2, repositorio.guardados);
        assertTrue(salida.contains("✔ Vehículo modificado: " + auto), salida);
    }

    @Test
    void modificarIdInexistenteMuestraElMensaje() {
        String salida = ejecutar("4", "7", "0");
        assertTrue(salida.contains("⚠ No existe un vehículo con id 7."), salida);
        assertEquals(2, contar(salida, MENU), salida);
    }

    @Test
    void bajaConConfirmacion() {
        Automovil auto = autoGuardado("8AJBA3CD1N1234567");

        String cancelada = ejecutar("5", "1", "quizás", "n", "0");
        assertTrue(cancelada.contains(auto.toString()), cancelada);
        assertTrue(cancelada.contains("¿Confirma la baja? (s/n): "), cancelada);
        assertTrue(cancelada.contains("⚠ Responda s o n."), cancelada);
        assertFalse(cancelada.contains("✔ Vehículo dado de baja."), cancelada);
        assertTrue(repositorio.activos.containsKey(1L));

        String confirmada = ejecutar("5", "1", "s", "0");
        assertTrue(confirmada.contains("✔ Vehículo dado de baja."), confirmada);
        assertTrue(repositorio.activos.isEmpty());
    }

    @Test
    void resumenPorTipoConTotal() {
        autoGuardado("8AJBA3CD1N1234567");
        autoGuardado("8AJBA3CD1N7654321");
        motoGuardada("CUADRO-1");

        String salida = ejecutar("6", "0");
        assertTrue(salida.contains("Automóvil: 2\nCamioneta: 0\nMotocicleta: 1\nTotal: 3\n"), salida);
    }

    @Test
    void errorDeBaseDeDatosMuestraElMensajeYElMenuSigue() {
        repositorio.fallar = true;
        String salida = ejecutar("1", "6", "0");
        assertEquals(2, contar(salida, "⚠ Error de base de datos: Sin conexión"), salida);
        assertEquals(3, contar(salida, MENU), salida);
        assertTrue(salida.endsWith("¡Hasta luego!\n"), salida);
    }
}
