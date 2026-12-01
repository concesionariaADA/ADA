package web;

import catalogo.CatalogoPublico;
import catalogo.MarcaPublica;
import catalogo.VehiculoPublico;
import modelo.Condicion;
import modelo.EstadoUnidad;
import modelo.EstiloMotocicleta;
import modelo.TipoCabina;
import modelo.TipoCarroceria;
import modelo.TipoVehiculo;
import modelo.Traccion;
import modelo.Transmision;
import exception.PersistenciaException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Front office (S1, S2, S6): the public read-only API {@code /api/publico/**} through the real
 * server over an in-memory catalog, and the home, brand and catalog (L6) pages of the frontend.
 */
class FrontOfficeTest {

    private static final String LOGO_TOYOTA = "/img/marcas/11111111-1111-1111-1111-111111111111.png";
    private static final String LOGO_FORD = "/img/marcas/22222222-2222-2222-2222-222222222222.webp";
    private static final String IMAGEN = "/img/vehiculos/33333333-3333-3333-3333-333333333333.jpg";

    private ServidorWeb servidor;
    private final HttpClient cliente = HttpClient.newHttpClient();
    private final Catalogo catalogo = new Catalogo();

    @AfterEach
    void detener() {
        if (servidor != null) {
            servidor.detener();
        }
    }

    // --- GET /api/publico/marcas (S2) ---

    @Test
    void marcasDevuelveSoloLasHabilitadasOrdenadasPorNombreSinSesion() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = get("/api/publico/marcas");
        assertEquals(200, respuesta.statusCode());
        assertEquals("application/json; charset=utf-8", respuesta.headers().firstValue("Content-Type").orElse(""));
        assertEquals("[{\"id\":2,\"nombre\":\"Ford\",\"logo\":\"" + LOGO_FORD + "\"},"
                + "{\"id\":1,\"nombre\":\"Toyota\",\"logo\":\"" + LOGO_TOYOTA + "\"}]", respuesta.body());
    }

    @Test
    void marcasSinNingunaHabilitadaDevuelveListaVacia() throws Exception {
        catalogo.marcas.clear();
        iniciar();
        HttpResponse<String> respuesta = get("/api/publico/marcas");
        assertEquals(200, respuesta.statusCode());
        assertEquals("[]", respuesta.body());
    }

    // --- GET /api/publico/vehiculos?marca= (S6) ---

    @Test
    void vehiculosDevuelveLaMarcaYSusUnidadesDisponiblesConDescripciones() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = get("/api/publico/vehiculos?marca=1");
        assertEquals(200, respuesta.statusCode(), respuesta.body());
        assertEquals("{\"marca\":{\"id\":1,\"nombre\":\"Toyota\",\"logo\":\"" + LOGO_TOYOTA + "\"},\"vehiculos\":["
                + "{\"marcaId\":1,\"marca\":\"Toyota\",\"tipo\":\"AUTOMOVIL\",\"tipoDescripcion\":\"Automóvil\",\"modelo\":\"Corolla\",\"anio\":2024,"
                + "\"color\":\"Gris\",\"condicion\":\"Nueva\",\"condicionCodigo\":\"NUEVA\",\"kilometraje\":0,"
                + "\"precio\":25000000.50,\"transmision\":\"Automática\",\"carroceria\":\"Sedán\","
                + "\"imagen\":\"" + IMAGEN + "\"},"
                + "{\"marcaId\":1,\"marca\":\"Toyota\",\"tipo\":\"CAMIONETA\",\"tipoDescripcion\":\"Camioneta\",\"modelo\":\"Hilux\",\"anio\":2021,"
                + "\"color\":\"Blanco\",\"condicion\":\"Usada\",\"condicionCodigo\":\"USADA\",\"kilometraje\":45000,"
                + "\"precio\":38000000.00,\"transmision\":\"Mecánica\",\"cabina\":\"Doble\",\"traccion\":\"4x4\","
                + "\"imagen\":null},"
                + "{\"marcaId\":1,\"marca\":\"Toyota\",\"tipo\":\"MOTOCICLETA\",\"tipoDescripcion\":\"Motocicleta\",\"modelo\":\"XTZ\",\"anio\":2023,"
                + "\"color\":null,\"condicion\":\"Nueva\",\"condicionCodigo\":\"NUEVA\",\"kilometraje\":0,"
                + "\"precio\":9000000.00,\"transmision\":null,\"estilo\":\"Calle\",\"cilindrada\":250,"
                + "\"imagen\":null}]}", respuesta.body());
    }

    @Test
    void vehiculosNoIncluyeUnidadesQueNoEstanDisponiblesNiDatosInternos() throws Exception {
        iniciar();
        String cuerpo = get("/api/publico/vehiculos?marca=1").body();
        assertFalse(cuerpo.contains("Etios"), "a RESERVADA unit is never public");
        assertFalse(cuerpo.contains("\"id\":10"), "no internal unit id");
        assertFalse(cuerpo.contains("numeroSerie"), "no serial number");
        assertFalse(cuerpo.contains("estado"), "the state is implied: only DISPONIBLE");
    }

    @Test
    void vehiculosDeMarcaDeshabilitadaOInexistenteDa404() throws Exception {
        iniciar();
        HttpResponse<String> deshabilitada = get("/api/publico/vehiculos?marca=3");
        assertEquals(404, deshabilitada.statusCode());
        assertEquals("{\"error\":\"No encontrado\"}", deshabilitada.body());
        assertFalse(deshabilitada.body().contains("Fiat"));
        assertEquals(404, get("/api/publico/vehiculos?marca=999").statusCode());
        assertTrue(catalogo.vehiculosPedidos.isEmpty(), "units of a hidden brand are never read");
    }

    @Test
    void vehiculosConIdInvalidoDa400() throws Exception {
        iniciar();
        for (String consulta : List.of("", "?marca=", "?marca=abc", "?marca=-1", "?marca=0", "?marca=1.5",
                "?marca=99999999999", "?marca=1&marca=2", "?marca=%2B1")) {
            HttpResponse<String> respuesta = get("/api/publico/vehiculos" + consulta);
            assertEquals(400, respuesta.statusCode(), consulta);
            assertEquals("{\"error\":\"La marca indicada no es válida.\"}", respuesta.body(), consulta);
        }
    }

    // --- GET /api/publico/catalogo (L6) ---

    @Test
    void catalogoDevuelveLasUnidadesDisponiblesDeTodasLasMarcasHabilitadasConSuMarcaSinSesion() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = get("/api/publico/catalogo");
        assertEquals(200, respuesta.statusCode(), respuesta.body());
        assertEquals("application/json; charset=utf-8", respuesta.headers().firstValue("Content-Type").orElse(""));
        String cuerpo = respuesta.body();
        assertTrue(cuerpo.startsWith("{\"vehiculos\":[{\"marcaId\":2,\"marca\":\"Ford\",\"tipo\":\"CAMIONETA\","
                + "\"tipoDescripcion\":\"Camioneta\",\"modelo\":\"Ranger\",\"anio\":2019,"), cuerpo);
        assertTrue(cuerpo.endsWith(",\"estilo\":\"Calle\",\"cilindrada\":250,\"imagen\":null}]}"), cuerpo);
        List<String> modelos = new ArrayList<>();
        Matcher modelo = Pattern.compile("\"modelo\":\"([^\"]+)\"").matcher(cuerpo);
        while (modelo.find()) {
            modelos.add(modelo.group(1));
        }
        assertEquals(List.of("Ranger", "Territory", "Corolla", "Hilux", "XTZ"), modelos,
                "only DISPONIBLE, not baja units of enabled brands, ordered by brand");
        assertTrue(cuerpo.contains("{\"marcaId\":1,\"marca\":\"Toyota\",\"tipo\":\"AUTOMOVIL\""));
        for (String oculto : List.of("Cronos", "Kwid", "Etios", "\"Ka\"", "Focus", "Fiat", "Renault",
                "numeroSerie", "\"id\":", "estado")) {
            assertFalse(cuerpo.contains(oculto), oculto);
        }
    }

    @Test
    void catalogoSinUnidadesDevuelveListaVaciaYSoloAceptaLectura() throws Exception {
        catalogo.marcas.clear();
        iniciar();
        assertEquals("{\"vehiculos\":[]}", get("/api/publico/catalogo").body());
        for (String metodo : List.of("POST", "PUT", "DELETE")) {
            HttpResponse<String> respuesta = enviar(metodo, "/api/publico/catalogo");
            assertEquals(405, respuesta.statusCode(), metodo);
            assertEquals("GET, HEAD", respuesta.headers().firstValue("Allow").orElse(""), metodo);
        }
        assertEquals(200, enviar("HEAD", "/api/publico/catalogo").statusCode());
        assertEquals(404, get("/api/publico/catalogo/1").statusCode());
    }

    @Test
    void catalogoConErrorDeBaseDeDatosDa500() throws Exception {
        catalogo.fallar = true;
        iniciar();
        HttpResponse<String> respuesta = get("/api/publico/catalogo");
        assertEquals(500, respuesta.statusCode());
        assertEquals("{\"ok\":false}", respuesta.body());
    }

    @Test
    void soloAceptaGetYHead() throws Exception {
        iniciar();
        for (String metodo : List.of("POST", "PUT", "DELETE")) {
            HttpResponse<String> respuesta = enviar(metodo, "/api/publico/marcas");
            assertEquals(405, respuesta.statusCode(), metodo);
            assertEquals("GET, HEAD", respuesta.headers().firstValue("Allow").orElse(""), metodo);
        }
        HttpResponse<String> cabecera = enviar("HEAD", "/api/publico/marcas");
        assertEquals(200, cabecera.statusCode());
        assertEquals("", cabecera.body());
    }

    @Test
    void rutasDesconocidasDa404() throws Exception {
        iniciar();
        assertEquals(404, get("/api/publico").statusCode());
        assertEquals(404, get("/api/publico/").statusCode());
        assertEquals(404, get("/api/publico/empleados").statusCode());
        assertEquals(404, get("/api/publico/marcas/1").statusCode());
    }

    @Test
    void errorDeBaseDeDatosDa500SinDetalles() throws Exception {
        catalogo.fallar = true;
        iniciar();
        HttpResponse<String> respuesta = get("/api/publico/marcas");
        assertEquals(500, respuesta.statusCode());
        assertEquals("{\"ok\":false}", respuesta.body());
    }

    @Test
    void sinCatalogoConfiguradoLasRutasDan404YLaSaludSigue() throws Exception {
        servidor = new ServidorWeb(0, ServidorWeb.FRONTEND_POR_DEFECTO);
        servidor.iniciar();
        assertEquals(404, get("/api/publico/marcas").statusCode());
        assertEquals(200, get("/api/salud").statusCode());
    }

    @Test
    void configurarDespuesDeIniciarFalla() throws Exception {
        iniciar();
        try {
            servidor.configurarCatalogoPublico(catalogo);
        } catch (IllegalStateException esperado) {
            return;
        }
        throw new AssertionError("must refuse once started");
    }

    // --- Pages (S1, S6) ---

    @Test
    void inicioTieneBarraMenuMarcasYPieDeAda() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = get("/");
        assertEquals(200, respuesta.statusCode());
        String html = respuesta.body();
        for (String esperado : List.of("class=\"fo-logo\"", "id=\"grilla-marcas\"",
                "id=\"ver-mas-marcas\"", "id=\"marcas-vacio\"", "ELEGÍ TU PRÓXIMO VEHÍCULO", "¿POR QUÉ ELEGIRNOS?",
                "fo-pie", "fo-sucursal", "/js/api.js", "/js/inicio.js", "Montserrat")) {
            assertTrue(html.contains(esperado), esperado);
        }
        // The top-left menu (Inicio, catálogos, Sobre nosotros, Contacto, Iniciar sesión) is hidden.
        sinMenuSuperior(html);
        assertFalse(html.toLowerCase().contains("meucci"), "no Meucci texts or names");
        // Meucci's own headlines are not reused (#14, #25: style and structure, not their texts).
        String mayusculas = html.toUpperCase();
        for (String copiado : List.of("TENEMOS EL 0KM PARA VOS", "EL PRÓXIMO USADO QUE BUSC", "OPCIONES PARA VOS",
                "TE ACOMPAÑAMOS A ENCONTRAR")) {
            assertFalse(mayusculas.contains(copiado), copiado);
        }
        assertTrue(html.indexOf("/js/api.js") < html.indexOf("/js/inicio.js"), "api.js loads first");
        assertFalse(html.contains("ELEGÍ TU 0 KM POR MARCA"));
        // L6: a button to the full catalog right after the brands grid.
        assertTrue(html.contains("<a class=\"fo-pildora fo-pildora-catalogo\" href=\"/catalogo\">VER TODO EL CATÁLOGO</a>"));
        assertTrue(html.indexOf("id=\"grilla-marcas\"") < html.indexOf("href=\"/catalogo\""));
        // L6: everything below the brands section is hidden (kept in the markup); the footer stays.
        for (String seccion : List.of(
                "<section class=\"fo-showroom\" id=\"usados\" aria-labelledby=\"titulo-usados\" hidden>",
                "<section class=\"fo-seccion fo-elegirnos\" id=\"nosotros\" aria-labelledby=\"titulo-elegirnos\" hidden>",
                "<section class=\"fo-showroom fo-showroom-centro\" aria-labelledby=\"titulo-catalogo\" hidden>",
                "<section class=\"fo-seccion fo-contacto\" id=\"contacto\" aria-labelledby=\"titulo-contacto\" hidden>")) {
            assertTrue(html.contains(seccion), seccion);
        }
        assertEquals(5, html.split("<section ", -1).length - 1, "the brands section and four hidden ones");
        assertTrue(html.contains("<section class=\"fo-seccion fo-marcas\" id=\"marcas\" aria-labelledby=\"titulo-marcas\">"),
                "the brands stay visible");
        assertTrue(html.contains("<footer class=\"fo-pie\">"), "the footer stays visible");
    }

    @Test
    void paginaDeMarcaTieneFiltrosYGrilla() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = get("/marca?id=1");
        assertEquals(200, respuesta.statusCode());
        assertEquals("text/html; charset=utf-8", respuesta.headers().firstValue("Content-Type").orElse(""));
        // A Windows checkout with core.autocrlf=true serves the page with CRLF; compare with LF.
        String html = respuesta.body().replace("\r\n", "\n");
        for (String esperado : List.of("id=\"filtros\"", "id=\"filtro-modelo\"", "id=\"filtro-condicion\"",
                "id=\"filtro-tipo\"", "id=\"filtro-anio-desde\"", "id=\"filtro-anio-hasta\"",
                "id=\"filtro-precio-desde\"", "id=\"filtro-precio-hasta\"", "id=\"limpiar-filtros\"",
                "id=\"grilla-vehiculos\"", "id=\"cantidad-resultados\"", "id=\"marca-nombre\"",
                "/js/api.js", "/js/marca.js")) {
            assertTrue(html.contains(esperado), esperado);
        }
        sinMenuSuperior(html);
        // L6: 0 km and usados by default (Todos first); only 0 km or only usados when chosen.
        assertTrue(html.contains("<option value=\"\" selected>Todos (0 km y usados)</option>\n"
                + "            <option value=\"NUEVA\">0 km</option>\n"
                + "            <option value=\"USADA\">Usados</option>"), "Todos is the default condition");
        assertFalse(html.contains("id=\"filtro-marca\""), "the brand page has no brand filter");
        assertTrue(html.contains("<main class=\"fo-seccion fo-pagina-marca\" data-modo=\"marca\">"));
        // The filter panel has no backdrop, so on wide screens it pushes the page instead of covering it.
        assertTrue(html.contains("id=\"filtros\" aria-labelledby=\"filtros-titulo\"\n       data-bs-backdrop=\"false\" "
                + "data-bs-scroll=\"true\""), "filter panel without backdrop");
        String script = get("/js/marca.js").body().replace("\r\n", "\n");
        assertTrue(script.contains("document.body.classList.add(\"fo-filtros-abiertos\")"));
        assertTrue(script.contains("document.body.classList.remove(\"fo-filtros-abiertos\")"));
        String estilos = get("/css/estilos.css").body().replace("\r\n", "\n");
        assertTrue(estilos.contains("body.fo-filtros-abiertos {\n    padding-left: 320px;"), "the page moves right");
        // L6: 0 km first, then usados, keeping the server order inside each group.
        assertTrue(script.contains("function ceroKmPrimero(lista)"), "sorts 0 km first");
        assertTrue(script.contains("vehiculos = ceroKmPrimero("));
        assertFalse(script.contains("Para ver los usados"), "no L5 only-0-km message");
        assertFalse(script.contains("0 km disponible"), "no L5 only-0-km count");
        assertEquals(405, enviar("POST", "/marca").statusCode());
        assertEquals(404, get("/marca/").statusCode());
        assertEquals(404, get("/marca.html").statusCode());
    }

    @Test
    void paginaDeCatalogoTieneFiltrosConMarcaYUsaElMismoScript() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = get("/catalogo");
        assertEquals(200, respuesta.statusCode());
        assertEquals("text/html; charset=utf-8", respuesta.headers().firstValue("Content-Type").orElse(""));
        String html = respuesta.body();
        for (String esperado : List.of("<main class=\"fo-seccion fo-pagina-marca\" data-modo=\"catalogo\">",
                "TODO NUESTRO CATÁLOGO", "id=\"filtros\"", "id=\"filtro-marca\"", "id=\"filtro-modelo\"",
                "id=\"filtro-condicion\"", "id=\"filtro-tipo\"", "id=\"filtro-anio-desde\"",
                "id=\"filtro-anio-hasta\"", "id=\"filtro-precio-desde\"", "id=\"filtro-precio-hasta\"",
                "id=\"limpiar-filtros\"", "id=\"grilla-vehiculos\"", "id=\"cantidad-resultados\"",
                "Por ahora no hay vehículos disponibles.", "<option value=\"\" selected>Todos (0 km y usados)</option>",
                "data-bs-backdrop=\"false\" data-bs-scroll=\"true\"", "class=\"fo-logo\"", "fo-pie",
                "/js/api.js", "/js/marca.js")) {
            assertTrue(html.contains(esperado), esperado);
        }
        sinMenuSuperior(html);
        assertTrue(html.indexOf("/js/api.js") < html.indexOf("/js/marca.js"), "api.js loads first");
        assertTrue(html.indexOf("id=\"filtro-marca\"") < html.indexOf("id=\"filtro-modelo\""), "Marca is the first filter");
        String script = get("/js/marca.js").body();
        assertTrue(script.contains("Api.catalogoPublico()"));
        assertTrue(script.contains("modo === \"catalogo\""));
        assertEquals(405, enviar("POST", "/catalogo").statusCode());
        assertEquals(404, get("/catalogo/").statusCode());
        assertEquals(404, get("/catalogo.html").statusCode());
    }

    private static void sinMenuSuperior(String html) {
        for (String oculto : List.of("id=\"menu-publico\"", "fo-hamburguesa\"", "INICIAR SESIÓN", "href=\"/admin\"",
                "Catálogo de usados", "Sobre nosotros")) {
            assertFalse(html.contains(oculto), oculto);
        }
    }

    @Test
    void scriptsPublicosUsanSoloApiJs() throws Exception {
        iniciar();
        for (String script : List.of("/js/inicio.js", "/js/marca.js")) {
            HttpResponse<String> respuesta = get(script);
            assertEquals(200, respuesta.statusCode(), script);
            assertFalse(respuesta.body().contains("fetch("), script + ": every API call lives in api.js");
            assertFalse(respuesta.body().contains("innerHTML"), script + ": values go in with textContent");
        }
        assertTrue(get("/js/inicio.js").body().contains("Api.marcasPublicas"));
        assertTrue(get("/js/marca.js").body().contains("Api.vehiculosDeMarca"));
        String api = get("/js/api.js").body();
        assertTrue(api.contains("/api/publico/marcas"));
        assertTrue(api.contains("/api/publico/vehiculos?marca="));
        assertTrue(api.contains("obtenerJsonPublico(\"/api/publico/catalogo\")"), "the catalog has no admin redirect");
        assertTrue(api.contains("catalogoPublico: catalogoPublico"));
        assertEquals(200, get("/img/vehiculo-sin-imagen.svg").statusCode());
    }

    // --- helpers ---

    private void iniciar() throws Exception {
        servidor = new ServidorWeb(0, ServidorWeb.FRONTEND_POR_DEFECTO);
        servidor.configurarCatalogoPublico(catalogo);
        servidor.iniciar();
    }

    private HttpResponse<String> get(String ruta) throws Exception {
        return enviar("GET", ruta);
    }

    private HttpResponse<String> enviar(String metodo, String ruta) throws Exception {
        HttpRequest solicitud = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + servidor.obtenerPuerto() + ruta))
                .method(metodo, HttpRequest.BodyPublishers.noBody()).build();
        return cliente.send(solicitud, HttpResponse.BodyHandlers.ofString());
    }

    /** One brand row of the fake catalog. */
    private record Marca(int id, String nombre, String logo, boolean habilitada, boolean baja) {
    }

    /** One unit row of the fake catalog; its brand fields come from {@link #marcaId()}. */
    private record Unidad(long id, int marcaId, EstadoUnidad estado, boolean baja, DatosUnidad sinMarca) {

        VehiculoPublico datos(String nombreMarca) {
            return sinMarca.conMarca(marcaId, nombreMarca);
        }
    }

    /** The unit fields without its brand. */
    @FunctionalInterface
    private interface DatosUnidad {
        VehiculoPublico conMarca(int marcaId, String marca);
    }

    private static DatosUnidad vehiculo(TipoVehiculo tipo, String modelo, int anio, String color,
                                        Condicion condicion, int kilometraje, BigDecimal precio,
                                        Transmision transmision, TipoCarroceria carroceria, TipoCabina cabina,
                                        Traccion traccion, EstiloMotocicleta estilo, Integer cilindrada,
                                        String imagen) {
        return (marcaId, marca) -> new VehiculoPublico(marcaId, marca, tipo, modelo, anio, color, condicion,
                kilometraje, precio, transmision, carroceria, cabina, traccion, estilo, cilindrada, imagen);
    }

    /** In-memory {@link CatalogoPublico} with the same visibility rules as the JDBC one. */
    private static final class Catalogo implements CatalogoPublico {

        final List<Marca> marcas = new ArrayList<>(List.of(
                new Marca(1, "Toyota", LOGO_TOYOTA, true, false),
                new Marca(2, "Ford", LOGO_FORD, true, false),
                new Marca(3, "Fiat", "/img/marcas/44444444-4444-4444-4444-444444444444.png", false, false),
                new Marca(4, "Renault", "/img/marcas/55555555-5555-5555-5555-555555555555.png", true, true)));
        final List<Unidad> unidades = List.of(
                new Unidad(10, 1, EstadoUnidad.DISPONIBLE, false, vehiculo(TipoVehiculo.AUTOMOVIL,
                        "Corolla", 2024, "Gris", Condicion.NUEVA, 0, new BigDecimal("25000000.50"),
                        Transmision.AUTOMATICA, TipoCarroceria.SEDAN, null, null, null, null, IMAGEN)),
                new Unidad(11, 1, EstadoUnidad.RESERVADA, false, vehiculo(TipoVehiculo.AUTOMOVIL,
                        "Etios", 2020, "Rojo", Condicion.USADA, 1000, new BigDecimal("9000000.00"),
                        Transmision.MECANICA, TipoCarroceria.HATCHBACK, null, null, null, null, null)),
                new Unidad(12, 1, EstadoUnidad.DISPONIBLE, false, vehiculo(TipoVehiculo.CAMIONETA,
                        "Hilux", 2021, "Blanco", Condicion.USADA, 45000, new BigDecimal("38000000.00"),
                        Transmision.MECANICA, null, TipoCabina.DOBLE, Traccion.T4X4, null, null, null)),
                new Unidad(13, 1, EstadoUnidad.DISPONIBLE, false, vehiculo(TipoVehiculo.MOTOCICLETA,
                        "XTZ", 2023, null, Condicion.NUEVA, 0, new BigDecimal("9000000.00"),
                        null, null, null, null, EstiloMotocicleta.CALLE, 250, null)),
                new Unidad(14, 3, EstadoUnidad.DISPONIBLE, false, vehiculo(TipoVehiculo.AUTOMOVIL,
                        "Cronos", 2024, "Negro", Condicion.NUEVA, 0, new BigDecimal("20000000.00"),
                        Transmision.MECANICA, TipoCarroceria.SEDAN, null, null, null, null, null)),
                new Unidad(15, 2, EstadoUnidad.DISPONIBLE, false, vehiculo(TipoVehiculo.CAMIONETA,
                        "Ranger", 2019, "Azul", Condicion.USADA, 80000, new BigDecimal("30000000.00"),
                        Transmision.MECANICA, null, TipoCabina.DOBLE, Traccion.T4X2, null, null, null)),
                new Unidad(16, 2, EstadoUnidad.DISPONIBLE, false, vehiculo(TipoVehiculo.AUTOMOVIL,
                        "Territory", 2025, "Negro", Condicion.NUEVA, 0, new BigDecimal("41000000.00"),
                        Transmision.AUTOMATICA, TipoCarroceria.SEDAN, null, null, null, null, null)),
                new Unidad(17, 2, EstadoUnidad.VENDIDA, false, vehiculo(TipoVehiculo.AUTOMOVIL,
                        "Ka", 2018, "Blanco", Condicion.USADA, 90000, new BigDecimal("8000000.00"),
                        Transmision.MECANICA, TipoCarroceria.HATCHBACK, null, null, null, null, null)),
                new Unidad(18, 2, EstadoUnidad.DISPONIBLE, true, vehiculo(TipoVehiculo.AUTOMOVIL,
                        "Focus", 2017, "Gris", Condicion.USADA, 99000, new BigDecimal("7000000.00"),
                        Transmision.MECANICA, TipoCarroceria.HATCHBACK, null, null, null, null, null)),
                new Unidad(19, 4, EstadoUnidad.DISPONIBLE, false, vehiculo(TipoVehiculo.AUTOMOVIL,
                        "Kwid", 2024, "Rojo", Condicion.NUEVA, 0, new BigDecimal("15000000.00"),
                        Transmision.MECANICA, TipoCarroceria.HATCHBACK, null, null, null, null, null)));
        final List<Integer> vehiculosPedidos = new ArrayList<>();
        boolean fallar;

        private void verificar() {
            if (fallar) {
                throw new PersistenciaException("db down", new java.sql.SQLException("down"));
            }
        }

        @Override
        public List<MarcaPublica> listarMarcasHabilitadas() {
            verificar();
            return marcas.stream().filter(m -> m.habilitada() && !m.baja())
                    .sorted(Comparator.comparing(Marca::nombre))
                    .map(m -> new MarcaPublica(m.id(), m.nombre(), m.logo())).toList();
        }

        @Override
        public Optional<MarcaPublica> buscarMarcaHabilitada(int id) {
            return listarMarcasHabilitadas().stream().filter(m -> m.id() == id).findFirst();
        }

        @Override
        public List<VehiculoPublico> listarVehiculosDisponibles(int marcaId) {
            verificar();
            vehiculosPedidos.add(marcaId);
            return listarCatalogoDisponible().stream().filter(v -> v.marcaId() == marcaId).toList();
        }

        @Override
        public List<VehiculoPublico> listarCatalogoDisponible() {
            List<VehiculoPublico> resultado = new ArrayList<>();
            for (MarcaPublica marca : listarMarcasHabilitadas()) {
                unidades.stream().filter(u -> u.marcaId() == marca.id() && !u.baja()
                                && u.estado() == EstadoUnidad.DISPONIBLE)
                        .map(u -> u.datos(marca.nombre())).forEach(resultado::add);
            }
            return resultado;
        }
    }
}
