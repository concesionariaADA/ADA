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
    private static final String PREGUNTA_SERIE = "Número de serie (VIN o cuadro)*: ";
    private static final String SERIE_OBLIGATORIA = "⚠ El número de serie es obligatorio.";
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
        /** Number of serial checks after which every serial reads as taken (0 = never). */
        int duplicarDesdeConsulta;
        private int consultasSerie;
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
        public Optional<Vehiculo> buscarPorNumeroSerie(String numeroSerie) {
            comprobarConexion();
            return activos.values().stream()
                    .filter(v -> v.getNumeroSerie().equalsIgnoreCase(numeroSerie.trim())).findFirst();
        }

        @Override
        public boolean existeNumeroSerie(String numeroSerie, Long excluirId) {
            comprobarConexion();
            consultasSerie++;
            if (duplicarDesdeConsulta > 0 && consultasSerie >= duplicarDesdeConsulta) {
                return true;
            }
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
                "1", "1", "abc", "25000000.50", "1", "1", "0");

        assertTrue(salida.contains("1. Automóvil"), salida);
        assertTrue(salida.contains("1. Toyota"), salida);
        assertTrue(salida.contains("0. Cargar un modelo nuevo"), salida);
        assertTrue(salida.contains("2. Corolla"), salida);
        assertTrue(salida.contains("Número de chasis (VIN, 17 caracteres)*: "), salida);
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
                "Gris", "2", "-", "15000", "1", "18000000", "2", "2", "2", "0");

        assertTrue(salida.contains("1. Toyota"), salida);
        assertTrue(salida.contains("2. Ford"), salida);
        assertTrue(salida.contains("⚠ No hay modelos con ese texto."), salida);
        assertTrue(salida.contains("3. Ranger 22"), salida);
        assertTrue(salida.contains("Kilometraje*: "), salida);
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
                "1", "1", "3500000", "2", "3", "ciento", "150", "0");

        assertTrue(salida.contains("⚠ No se encontraron marcas"), salida);
        assertTrue(salida.contains("Número de cuadro*: "), salida);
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
    void altaPideElEstadoTrasElKilometrajeYAntesDelPrecioYGuardaElElegido() {
        // Used pickup: the state comes after the mileage; an invalid option is asked again (S9, S13).
        String salida = ejecutar("2", "2", "toy", "1", "1", "8AJBA3CD1N7654321", "2020", "Gris", "2", "15000",
                "", "abc", "5", "0", "2", "18000000", "2", "2", "2", "0");

        int kilometraje = salida.indexOf("Kilometraje*: ");
        int estado = salida.indexOf("Estado*:");
        assertTrue(kilometraje >= 0 && estado > kilometraje, salida);
        assertTrue(estado < salida.indexOf("Precio*: "), salida);
        for (String opcion : List.of("1. Disponible", "2. Reservada", "3. Vendida", "4. Fuera de exhibición")) {
            assertTrue(salida.indexOf(opcion, estado) > estado, opcion + "\n" + salida);
        }
        assertEquals(4, contar(salida, "⚠ Ingrese un número entre 1 y 4."), salida);
        assertEquals(1, contar(salida, "Estado*:"), salida);
        assertEquals(1, contar(salida, "Precio*: "), salida);

        Camioneta camioneta = assertInstanceOf(Camioneta.class, repositorio.activos.get(1L));
        assertEquals(EstadoUnidad.RESERVADA, camioneta.getEstado());
        assertEquals(15000, camioneta.getKilometraje());
        assertEquals(new BigDecimal("18000000"), camioneta.getPrecio());
        assertTrue(salida.contains("✔ Vehículo registrado: " + camioneta), salida);

        // New car: no mileage asked, the state comes right after the condition.
        String auto = ejecutar("2", "1", "toy", "1", "1", "8AJBA3CD1N1234567", "2024", "Blanco", "1", "4",
                "100", "1", "1", "0");
        assertFalse(auto.contains("Kilometraje"), auto);
        assertTrue(auto.indexOf("Condición*:") < auto.indexOf("Estado*:"), auto);
        assertTrue(auto.indexOf("Estado*:") < auto.indexOf("Precio*: "), auto);
        assertEquals(EstadoUnidad.FUERA_DE_EXHIBICION, repositorio.activos.get(2L).getEstado());
    }

    @Test
    void altaRechazadaPorElServicioMuestraElMensajeYNoGuarda() {
        // The serial is free when typed but taken when registering (final safety net of the service).
        repositorio.duplicarDesdeConsulta = 2;
        String salida = ejecutar("2", "1", "toy", "1", "1", "8ajba3cd1n1234567", "2024", "Blanco",
                "1", "1", "100", "1", "1", "0");

        assertTrue(salida.contains("⚠ Ya existe un vehículo con número de serie 8AJBA3CD1N1234567."), salida);
        assertTrue(salida.indexOf("⚠ Ya existe") > salida.indexOf("Carrocería*:"), salida);
        assertFalse(salida.contains("✔"), salida);
        assertEquals(0, repositorio.guardados);
        assertTrue(repositorio.activos.isEmpty());
        assertEquals(2, contar(salida, MENU), salida);
    }

    @Test
    void altaConVinIncorrectoLoVuelveAPedirYConservaLoCargado() {
        String vinInvalido = "⚠ El número de chasis (VIN) debe tener 17 caracteres, letras y números, sin I, O ni Q.";
        String salida = ejecutar("2", "1", "toy", "1", "2", "ABC123", "8AJBA3CD1N123456O", "",
                "8ajba3cd1n1234567", "2024", "Blanco", "1", "1", "25000000.50", "1", "1", "0");

        assertEquals(2, contar(salida, vinInvalido), salida);
        assertEquals(1, contar(salida, "⚠ El número de serie es obligatorio."), salida);
        assertEquals(4, contar(salida, "Número de chasis (VIN, 17 caracteres)*: "), salida);
        // Each warning comes right after the typed VIN, before the year is asked.
        assertTrue(salida.lastIndexOf(vinInvalido) < salida.indexOf("Año*: "), salida);
        // Nothing typed before is asked again.
        assertEquals(1, contar(salida, "Tipo de vehículo*:"), salida);
        assertEquals(1, contar(salida, "Marca (escriba parte del nombre)*: "), salida);
        assertEquals(1, contar(salida, "Modelo*:"), salida);
        assertEquals(1, contar(salida, MENU + "¡Hasta luego!"), salida);
        assertEquals(2, contar(salida, MENU), salida);

        Automovil auto = assertInstanceOf(Automovil.class, repositorio.activos.get(1L));
        assertEquals("8AJBA3CD1N1234567", auto.getNumeroSerie());
        assertEquals("Toyota", auto.getMarca());
        assertEquals("Corolla", auto.getModelo());
        assertEquals(11, auto.getModeloId());
        assertEquals(2024, auto.getAnio());
        assertEquals("Blanco", auto.getColor());
        assertEquals(new BigDecimal("25000000.50"), auto.getPrecio());
        assertEquals(1, repositorio.guardados);
        assertTrue(salida.contains("✔ Vehículo registrado: " + auto), salida);
    }

    @Test
    void altaRechazaNumeroDeSerieRepetidoAlIngresarloRn01() {
        autoGuardado("8AJBA3CD1N1234567");
        motoGuardada("CUADRO-1");
        String salida = ejecutar("2", "1", "toy", "1", "1", "8ajba3cd1n1234567", "8AJBA3CD1N7654321",
                "2024", "Blanco", "1", "1", "100", "1", "1",
                "2", "3", "hon", "1", "0", "CG 150", " cuadro-1 ", "CUADRO-2", "2025", "Rojo", "1", "1",
                "3500000", "2", "3", "150", "0");

        assertEquals(1, contar(salida, "⚠ Ya existe un vehículo con número de serie 8AJBA3CD1N1234567."), salida);
        assertEquals(1, contar(salida, "⚠ Ya existe un vehículo con número de serie CUADRO-1."), salida);
        assertTrue(salida.indexOf("⚠ Ya existe") < salida.indexOf("Año*: "), salida);
        assertEquals(2, contar(salida, "✔ Vehículo registrado: "), salida);
        assertEquals(4, repositorio.guardados);
        assertEquals("8AJBA3CD1N7654321", repositorio.activos.get(3L).getNumeroSerie());
        assertEquals("CUADRO-2", repositorio.activos.get(4L).getNumeroSerie());
    }

    @Test
    void altaRechazaAnioNoNumericoConSignoNotacionODesbordeYLoVuelveAPedir() {
        String salida = ejecutar("2", "1", "toy", "1", "1", "8AJBA3CD1N1234567",
                "dos mil", "+2024", "20 24", "1e5", "2024.5", "", "-2024", "99999999999", "1800", "2024",
                "Blanco", "1", "1", "100", "1", "1", "0");

        assertEquals(5, contar(salida, "⚠ Ingrese un número entero. Use solo dígitos, sin letras, signos ni espacios."),
                salida);
        assertEquals(1, contar(salida, "⚠ El dato es obligatorio."), salida);
        assertEquals(1, contar(salida, "⚠ No se admiten números negativos."), salida);
        assertEquals(1, contar(salida, "⚠ El número es demasiado grande."), salida);
        assertEquals(1, contar(salida, "⚠ El año debe estar entre 1900 y "), salida);
        assertEquals(10, contar(salida, "Año*: "), salida);
        assertEquals(1, contar(salida, "Color*: "), salida);
        assertEquals(2024, repositorio.activos.get(1L).getAnio());
        assertEquals("8AJBA3CD1N1234567", repositorio.activos.get(1L).getNumeroSerie());
    }

    @Test
    void altaUsadaRechazaKilometrajeInvalidoNegativoOCeroYLoVuelveAPedir() {
        String salida = ejecutar("2", "2", "toy", "1", "1", "8AJBA3CD1N7654321", "2020", "Gris", "2",
                "abc", "-5", "+5", "1e5", "0", "99999999999", "", "15000", "1",
                "18000000", "2", "2", "2", "0");

        assertEquals(3, contar(salida, "⚠ Ingrese un número entero. Use solo dígitos, sin letras, signos ni espacios."),
                salida);
        assertEquals(1, contar(salida, "⚠ No se admiten números negativos."), salida);
        assertEquals(1, contar(salida, "⚠ Una unidad usada tiene más de 0 km."), salida);
        assertEquals(1, contar(salida, "⚠ El número es demasiado grande."), salida);
        assertEquals(1, contar(salida, "⚠ El dato es obligatorio."), salida);
        assertEquals(8, contar(salida, "Kilometraje*: "), salida);
        assertEquals(1, contar(salida, "Precio*: "), salida);

        Camioneta camioneta = assertInstanceOf(Camioneta.class, repositorio.activos.get(1L));
        assertEquals(15000, camioneta.getKilometraje());
        assertEquals("Gris", camioneta.getColor());
        assertEquals(2020, camioneta.getAnio());
    }

    @Test
    void altaRechazaPrecioInvalidoNegativoOCeroYLoVuelveAPedir() {
        String salida = ejecutar("2", "1", "toy", "1", "1", "8AJBA3CD1N1234567", "2024", "Blanco", "1", "1",
                "abc", "-100", "+100", "1e5", "1 000", "0", "0,00", "100.123", "99999999999", "", "1500,5",
                "1", "1", "0");

        assertEquals(4, contar(salida, "⚠ Ingrese un importe numérico"), salida);
        assertEquals(1, contar(salida, "⚠ No se admiten números negativos."), salida);
        assertEquals(2, contar(salida, "⚠ El precio debe ser mayor a cero."), salida);
        assertEquals(1, contar(salida, "⚠ El precio admite como máximo 2 decimales."), salida);
        assertEquals(1, contar(salida, "⚠ El precio no puede superar 9999999999.99."), salida);
        assertEquals(1, contar(salida, "⚠ El dato es obligatorio."), salida);
        assertEquals(11, contar(salida, "Precio*: "), salida);
        assertEquals(1, contar(salida, "Transmisión*:"), salida);
        assertEquals(new BigDecimal("1500.5"), repositorio.activos.get(1L).getPrecio());
        assertEquals("Blanco", repositorio.activos.get(1L).getColor());
    }

    @Test
    void altaDeMotocicletaRechazaCilindradaInvalidaYLaVuelveAPedir() {
        String salida = ejecutar("2", "3", "hon", "1", "0", "CG 150", "cuadro-77", "2025", "Rojo", "1", "1",
                "3500000", "2", "3", "-150", "1e5", "0", "99999999999", "150cc", "150", "0");

        assertEquals(2, contar(salida, "⚠ Ingrese un número entero. Use solo dígitos, sin letras, signos ni espacios."),
                salida);
        assertEquals(1, contar(salida, "⚠ No se admiten números negativos."), salida);
        assertEquals(1, contar(salida, "⚠ La cilindrada debe ser un entero positivo."), salida);
        assertEquals(1, contar(salida, "⚠ El número es demasiado grande."), salida);
        assertEquals(6, contar(salida, "Cilindrada (cc)*: "), salida);
        Motocicleta moto = assertInstanceOf(Motocicleta.class, repositorio.activos.get(1L));
        assertEquals(150, moto.getCilindrada());
        assertEquals("CUADRO-77", moto.getNumeroSerie());
    }

    @Test
    void altaMarcaLosDatosObligatoriosConAsterisco() {
        String auto = ejecutar("2", "1", "toy", "1", "1", "8AJBA3CD1N1234567", "2024", "Blanco", "1", "1",
                "100", "1", "1", "0");
        assertEquals(1, contar(auto, "(*) Dato obligatorio"), auto);
        assertTrue(auto.indexOf("(*) Dato obligatorio") < auto.indexOf("Tipo de vehículo*:"), auto);
        for (String pregunta : List.of("Tipo de vehículo*:", "Marca (escriba parte del nombre)*: ", "Modelo*:",
                "Número de chasis (VIN, 17 caracteres)*: ", "Año*: ", "Color*: ", "Condición*:", "Estado*:",
                "Precio*: ",
                "Transmisión*:", "Carrocería*:")) {
            assertTrue(auto.contains(pregunta), pregunta + "\n" + auto);
        }

        String camioneta = ejecutar("2", "2", "toy", "1", "1", "8AJBA3CD1N7654321", "2020", "Gris", "2", "15000",
                "1", "100", "1", "1", "1", "0");
        for (String pregunta : List.of("Kilometraje*: ", "Cabina*:", "Tracción*:")) {
            assertTrue(camioneta.contains(pregunta), pregunta + "\n" + camioneta);
        }

        String moto = ejecutar("2", "3", "hon", "1", "0", "CG 150", "cuadro-77", "2025", "Rojo", "1", "1",
                "3500000", "2", "3", "150", "0");
        for (String pregunta : List.of("Número de cuadro*: ", "Nombre del modelo nuevo*: ", "Estilo*:",
                "Cilindrada (cc)*: ")) {
            assertTrue(moto.contains(pregunta), pregunta + "\n" + moto);
        }
        assertEquals(3, repositorio.activos.size());
    }

    @Test
    void modificarNoMarcaAsteriscosYVuelveAPedirElPrecioInvalidoConservandoLoDemas() {
        Automovil auto = autoGuardado("8AJBA3CD1N1234567");
        String salida = ejecutar("4", "NOEXISTE", "8ajba3cd1n1234567", "abc", "-5", "0", "1e5", "250,5", "", "",
                "", "0");

        // Only the serial number used to find the vehicle is required; the fields keep their value.
        assertEquals(2, contar(salida, PREGUNTA_SERIE), salida);
        assertEquals(1, contar(salida, "⚠ No existe un vehículo con número de serie NOEXISTE."), salida);
        assertFalse(salida.substring(salida.indexOf("Presione Enter")).contains("*"), salida);
        assertEquals(0, contar(salida, "⚠ Ingrese un número entero."), salida);
        assertEquals(2, contar(salida, "⚠ Ingrese un importe numérico"), salida);
        assertEquals(1, contar(salida, "⚠ No se admiten números negativos."), salida);
        assertEquals(1, contar(salida, "⚠ El precio debe ser mayor a cero."), salida);
        assertEquals(5, contar(salida, "Precio [100]: "), salida);
        assertEquals(1, contar(salida, "Color [Rojo]: "), salida);
        // Still Nueva: the mileage stays 0 and is not asked (S12).
        assertEquals(0, contar(salida, "Kilometraje"), salida);

        assertEquals(new BigDecimal("250.5"), auto.getPrecio());
        assertEquals("Rojo", auto.getColor());
        assertEquals(0, auto.getKilometraje());
        assertEquals(EstadoUnidad.DISPONIBLE, auto.getEstado());
        assertEquals(2, repositorio.guardados);
        assertTrue(salida.contains("✔ Vehículo modificado: " + auto), salida);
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
        String salida = ejecutar("4", "8ajba3cd1n1234567", "", "Verde", "", "2", "0");

        assertEquals(1, contar(salida, PREGUNTA_SERIE), salida);
        assertTrue(salida.contains(PREGUNTA_SERIE + "8AJBA3CD1N1234567 Automóvil Toyota Etios 2023"), salida);
        assertTrue(salida.contains("Precio [100]: "), salida);
        assertTrue(salida.contains("Color [Rojo]: "), salida);
        assertTrue(salida.contains("Condición:\n1. Nueva\n2. Usada\nElija una opción [Nueva]: "), salida);
        // Enter keeps Nueva, so the mileage stays 0 without being asked (S12).
        assertFalse(salida.contains("Kilometraje"), salida);
        assertTrue(salida.contains("2. Reservada"), salida);
        assertEquals(new BigDecimal("100"), auto.getPrecio());
        assertEquals("Verde", auto.getColor());
        assertEquals(Condicion.NUEVA, auto.getCondicion());
        assertEquals(0, auto.getKilometraje());
        assertEquals(EstadoUnidad.RESERVADA, auto.getEstado());
        assertEquals(2, repositorio.guardados);
        assertTrue(salida.contains("✔ Vehículo modificado: " + auto), salida);
    }

    @Test
    void modificarConSerieInexistenteOVaciaLaVuelveAPedirYSigue() {
        Motocicleta moto = motoGuardada("CUADRO-1");
        String salida = ejecutar("4", "7", "", " xyz-9 ", " cuadro-1 ", "60", "", "", "", "", "0");

        assertEquals(4, contar(salida, PREGUNTA_SERIE), salida);
        assertEquals(1, contar(salida, "⚠ No existe un vehículo con número de serie 7."), salida);
        assertEquals(1, contar(salida, "⚠ No existe un vehículo con número de serie XYZ-9."), salida);
        assertEquals(1, contar(salida, SERIE_OBLIGATORIA), salida);
        // Each warning comes before the vehicle is shown; the menu is not shown again in between.
        assertTrue(salida.lastIndexOf("⚠ No existe") < salida.indexOf(moto.toString()), salida);
        assertEquals(2, contar(salida, MENU), salida);
        assertEquals(new BigDecimal("60"), moto.getPrecio());
        // Enter keeps Usada and, as it is above 0, the current mileage too (S12).
        assertTrue(salida.contains("Elija una opción [Usada]: "), salida);
        assertEquals(1, contar(salida, "Kilometraje [500]: "), salida);
        assertEquals(Condicion.USADA, moto.getCondicion());
        assertEquals(500, moto.getKilometraje());
        assertEquals(2, repositorio.guardados);
        assertTrue(salida.contains("✔ Vehículo modificado: " + moto), salida);
    }

    @Test
    void modificarDeUsadaANuevaPoneCeroKmSinPedirlo() {
        Motocicleta moto = motoGuardada("CUADRO-1");
        String salida = ejecutar("4", "cuadro-1", "", "", "1", "", "0");

        assertTrue(salida.contains("Condición:\n1. Nueva\n2. Usada\nElija una opción [Usada]: "), salida);
        assertFalse(salida.contains("Kilometraje"), salida);
        assertEquals(Condicion.NUEVA, moto.getCondicion());
        assertEquals(0, moto.getKilometraje());
        assertEquals(2, repositorio.guardados);
        assertTrue(salida.contains("✔ Vehículo modificado: " + moto), salida);
        assertTrue(salida.contains("Nueva 0 km"), salida);
    }

    @Test
    void modificarDeNuevaAUsadaPideElKmAntesDelEstadoYRechazaCeroHastaUnoValido() {
        Automovil auto = autoGuardado("8AJBA3CD1N1234567");
        String salida = ejecutar("4", "8ajba3cd1n1234567", "", "", "2", "", "0", "abc", "-3", "15000", "",
                "0");

        int condicion = salida.indexOf("Condición:");
        int kilometraje = salida.indexOf("Kilometraje: ");
        int estado = salida.indexOf("Estado:");
        assertTrue(condicion > salida.indexOf("Color [Rojo]: ") && kilometraje > condicion && estado > kilometraje,
                salida);
        // The current 0 km is not valid for a used unit, so Enter does not keep it.
        assertFalse(salida.contains("Kilometraje [0]: "), salida);
        assertEquals(5, contar(salida, "Kilometraje: "), salida);
        assertEquals(1, contar(salida, "⚠ El dato es obligatorio."), salida);
        assertEquals(1, contar(salida, "⚠ Una unidad usada tiene más de 0 km."), salida);
        assertEquals(1, contar(salida, "⚠ Ingrese un número entero."), salida);
        assertEquals(1, contar(salida, "⚠ No se admiten números negativos."), salida);
        assertEquals(Condicion.USADA, auto.getCondicion());
        assertEquals(15000, auto.getKilometraje());
        assertEquals(2, repositorio.guardados);
        assertTrue(salida.contains("✔ Vehículo modificado: " + auto), salida);
    }

    @Test
    void bajaPorNumeroDeSerieDesconocidoLoVuelveAPedirYDaDeBajaElCorrecto() {
        Automovil auto = autoGuardado("8AJBA3CD1N1234567");
        Motocicleta moto = motoGuardada("CUADRO-1");
        String salida = ejecutar("5", "cuadro-9", "  ", "cuadro-1", "s", "0");

        assertEquals(3, contar(salida, PREGUNTA_SERIE), salida);
        assertEquals(1, contar(salida, "⚠ No existe un vehículo con número de serie CUADRO-9."), salida);
        assertEquals(1, contar(salida, SERIE_OBLIGATORIA), salida);
        assertTrue(salida.contains(moto + "\n¿Confirma la baja? (s/n): ✔ Vehículo dado de baja."), salida);
        assertEquals(List.of(auto), List.copyOf(repositorio.activos.values()));
        assertEquals(2, contar(salida, MENU), salida);
    }

    @Test
    void nuncaPideNiMuestraElIdDelVehiculo() {
        Automovil auto = autoGuardado("8AJBA3CD1N1234567");
        motoGuardada("CUADRO-1");
        String salida = ejecutar("1", "3", "hon", "4", "8AJBA3CD1N1234567", "", "", "", "",
                "5", "1", "cuadro-1", "n", "6", "0");

        assertFalse(salida.contains("Id del vehículo"), salida);
        assertFalse(salida.contains("#"), salida);
        assertFalse(salida.contains("id "), salida);
        assertTrue(salida.contains("⚠ No existe un vehículo con número de serie 1."), salida);
        assertTrue(salida.contains("✔ Vehículo modificado: " + auto), salida);
        assertTrue(salida.contains("Baja cancelada."), salida);
        assertEquals(2, repositorio.activos.size());
    }

    @Test
    void bajaConConfirmacion() {
        Automovil auto = autoGuardado("8AJBA3CD1N1234567");

        String cancelada = ejecutar("5", "8ajba3cd1n1234567", "quizás", "n", "0");
        assertTrue(cancelada.contains(auto.toString()), cancelada);
        assertTrue(cancelada.contains("¿Confirma la baja? (s/n): "), cancelada);
        assertTrue(cancelada.contains("⚠ Responda s o n."), cancelada);
        assertFalse(cancelada.contains("✔ Vehículo dado de baja."), cancelada);
        assertTrue(repositorio.activos.containsKey(1L));

        String confirmada = ejecutar("5", " 8AJBA3CD1N1234567 ", "s", "0");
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
