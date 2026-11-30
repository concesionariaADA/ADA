package com.ada.servidor;

import com.ada.autenticacion.AlmacenSesiones;
import com.ada.autenticacion.HashContrasena;
import com.ada.autenticacion.ServicioAutenticacion;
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
import com.ada.empleados.CredencialEmpleado;
import com.ada.empleados.RepositorioCredenciales;
import com.ada.panel.ResumenPanel;
import com.ada.persistencia.CatalogoVehiculos;
import com.ada.persistencia.ElementoCatalogo;
import com.ada.persistencia.PersistenciaException;
import com.ada.persistencia.RepositorioVehiculos;
import com.ada.servicio.ServicioStock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Read-only vehicle lists of the admin (T8, S11): {@code GET /api/admin/vehiculos?tipo=...}
 * through the real server and the real {@link ServicioStock} over an in-memory repository,
 * plus the three pages and their script served from the real {@code frontend/} directory.
 * Also the "Tipos de condición" module (T9, S12): {@code GET /api/admin/condiciones} and its page,
 * and the "Tipos de estado" module (T10, S13): {@code GET /api/admin/estados} and its page.
 */
class VehiculosAdminTest {

    private static final String CLAVE = "clave-secreta-1";
    private static final String HASH = HashContrasena.generar(CLAVE.toCharArray());
    private static final String JSON = "application/json; charset=utf-8";
    private static final String RUTA = "/api/admin/vehiculos";
    private static final Pattern COOKIE_SESION = Pattern.compile(
            "ADA_SESION=([A-Za-z0-9_-]{43}); Path=/; HttpOnly; SameSite=Strict");

    private static final String JSON_AUTO = "{\"numeroSerie\":\"8AJBA3CD1N1234567\",\"marca\":\"Toyota\","
            + "\"modelo\":\"Corolla\",\"anio\":2024,\"color\":\"Gris\",\"condicion\":\"Nueva\","
            + "\"kilometraje\":0,\"precio\":25000000.50,\"estado\":\"Disponible\","
            + "\"transmision\":\"Automática\",\"carroceria\":\"Sedán\"}";
    private static final String JSON_CAMIONETA = "{\"numeroSerie\":\"8AJFR22G1N7654321\",\"marca\":\"Ford\","
            + "\"modelo\":\"Ranger\",\"anio\":2020,\"color\":\"Blanco\",\"condicion\":\"Usada\","
            + "\"kilometraje\":45000,\"precio\":18000000,\"estado\":\"Reservada\","
            + "\"transmision\":\"Mecánica\",\"cabina\":\"Doble\",\"traccion\":\"4x4\"}";
    private static final String JSON_MOTO = "{\"numeroSerie\":\"CUADRO-77\",\"marca\":\"Honda\","
            + "\"modelo\":\"Wave\",\"anio\":2021,\"color\":\"Negro\",\"condicion\":\"Usada\","
            + "\"kilometraje\":500,\"precio\":1500000.99,\"estado\":\"Fuera de exhibición\","
            + "\"transmision\":\"Mecánica\",\"estilo\":\"Deportiva\",\"cilindrada\":110}";

    private ServidorWeb servidor;
    private final HttpClient cliente = HttpClient.newHttpClient();
    private final RepositorioEnMemoria repositorio = new RepositorioEnMemoria();
    private final ServicioStock stock = new ServicioStock(repositorio, new CatalogoVacio());

    @AfterEach
    void detener() {
        if (servidor != null) {
            servidor.detener();
        }
    }

    @Test
    void automovilesConSesionDevuelveSoloLosAutosConSusCamposEnJson() throws Exception {
        cargarUnoDeCadaTipo();
        iniciar();
        HttpResponse<String> respuesta = get(RUTA + "?tipo=AUTOMOVIL", sesion());
        assertEquals(200, respuesta.statusCode());
        assertEquals(JSON, tipo(respuesta));
        assertEquals("no-store", respuesta.headers().firstValue("Cache-Control").orElse(""));
        assertEquals("[" + JSON_AUTO + "]", respuesta.body());
    }

    @Test
    void camionetasConSesionDevuelveCabinaYTraccion() throws Exception {
        cargarUnoDeCadaTipo();
        iniciar();
        HttpResponse<String> respuesta = get(RUTA + "?tipo=CAMIONETA", sesion());
        assertEquals(200, respuesta.statusCode());
        assertEquals(JSON, tipo(respuesta));
        assertEquals("[" + JSON_CAMIONETA + "]", respuesta.body());
    }

    @Test
    void motocicletasConSesionDevuelveEstiloYCilindrada() throws Exception {
        cargarUnoDeCadaTipo();
        iniciar();
        HttpResponse<String> respuesta = get(RUTA + "?tipo=MOTOCICLETA", sesion());
        assertEquals(200, respuesta.statusCode());
        assertEquals(JSON, tipo(respuesta));
        assertEquals("[" + JSON_MOTO + "]", respuesta.body());
    }

    @Test
    void nuncaExponeElIdInterno() throws Exception {
        cargarUnoDeCadaTipo();
        iniciar();
        String token = sesion();
        for (TipoVehiculo tipoVehiculo : TipoVehiculo.values()) {
            String cuerpo = get(RUTA + "?tipo=" + tipoVehiculo.name(), token).body();
            assertFalse(cuerpo.contains("\"id\""), cuerpo);
            assertFalse(cuerpo.contains("modeloId"), cuerpo);
        }
    }

    @Test
    void variosDelMismoTipoSalenEnOrdenYLosDadosDeBajaNoAparecen() throws Exception {
        cargarUnoDeCadaTipo();
        Automovil otro = auto("8AJBA3CD1N0000001");
        otro.setCarroceria(TipoCarroceria.COUPE);
        repositorio.guardar(otro);
        Automovil borrado = auto("8AJBA3CD1N0000002");
        repositorio.guardar(borrado);
        stock.darDeBaja(borrado.getId());
        iniciar();
        String cuerpo = get(RUTA + "?tipo=AUTOMOVIL", sesion()).body();
        assertEquals("[" + JSON_AUTO + "," + JSON_AUTO.replace("8AJBA3CD1N1234567", "8AJBA3CD1N0000001")
                .replace("Sedán", "Coupé") + "]", cuerpo);
        assertFalse(cuerpo.contains("8AJBA3CD1N0000002"));
    }

    @Test
    void sinVehiculosDelTipoDevuelveArregloVacio() throws Exception {
        repositorio.guardar(auto("8AJBA3CD1N1234567"));
        iniciar();
        String token = sesion();
        for (String tipoVehiculo : new String[] {"CAMIONETA", "MOTOCICLETA"}) {
            HttpResponse<String> respuesta = get(RUTA + "?tipo=" + tipoVehiculo, token);
            assertEquals(200, respuesta.statusCode(), tipoVehiculo);
            assertEquals("[]", respuesta.body(), tipoVehiculo);
        }
    }

    @Test
    void textosConComillasBarraYAcentosSeEscapanEnElJson() throws Exception {
        Automovil auto = auto("8AJBA3CD1N1234567");
        auto.setColor("Gris \"Plata\" \\ Ñandú");
        auto.setMarca("Citroën");
        auto.setModelo("C4 <Lounge> & Cía");
        repositorio.guardar(auto);
        iniciar();
        HttpResponse<String> respuesta = get(RUTA + "?tipo=AUTOMOVIL", sesion());
        assertEquals(200, respuesta.statusCode());
        assertEquals("[" + JSON_AUTO
                .replace("\"Toyota\"", "\"Citroën\"")
                .replace("\"Corolla\"", "\"C4 \\u003cLounge\\u003e \\u0026 Cía\"")
                .replace("\"Gris\"", "\"Gris \\\"Plata\\\" \\\\ Ñandú\"") + "]", respuesta.body());
    }

    @Test
    void sinSesionDevuelve401SinConsultarElStock() throws Exception {
        cargarUnoDeCadaTipo();
        iniciar();
        for (String token : new String[] {null, "x".repeat(43)}) {
            HttpResponse<String> respuesta = get(RUTA + "?tipo=AUTOMOVIL", token);
            assertEquals(401, respuesta.statusCode(), String.valueOf(token));
            assertEquals("{\"error\":\"no autorizado\"}", respuesta.body());
            assertEquals(JSON, tipo(respuesta));
        }
        assertEquals(0, repositorio.consultas.get());
    }

    @Test
    void tipoFaltanteDevuelve400ConMensajeSinConsultarElStock() throws Exception {
        cargarUnoDeCadaTipo();
        iniciar();
        String token = sesion();
        for (String ruta : new String[] {RUTA, RUTA + "?tipo=", RUTA + "?otro=AUTOMOVIL"}) {
            HttpResponse<String> respuesta = get(ruta, token);
            assertEquals(400, respuesta.statusCode(), ruta);
            assertEquals("{\"error\":\"Indique el tipo de vehículo: AUTOMOVIL, CAMIONETA o MOTOCICLETA.\"}",
                    respuesta.body(), ruta);
            assertEquals(JSON, tipo(respuesta), ruta);
        }
        assertEquals(0, repositorio.consultas.get());
    }

    @Test
    void tipoInvalidoDevuelve400ConMensajeSinConsultarElStock() throws Exception {
        cargarUnoDeCadaTipo();
        iniciar();
        String token = sesion();
        for (String consulta : new String[] {"tipo=BICICLETA", "tipo=automovil", "tipo=%22%3Cx%3E",
                "tipo=AUTOMOVIL&tipo=CAMIONETA", "tipo=%25ZZ", "tipo=AUTOMOVIL%20"}) {
            HttpResponse<String> respuesta = get(RUTA + "?" + consulta, token);
            assertEquals(400, respuesta.statusCode(), consulta);
            assertEquals("{\"error\":\"Tipo de vehículo inválido. Use AUTOMOVIL, CAMIONETA o MOTOCICLETA.\"}",
                    respuesta.body(), consulta);
            assertEquals(JSON, tipo(respuesta), consulta);
        }
        assertEquals(0, repositorio.consultas.get());
    }

    @Test
    void otroMetodoDevuelve405ConAllowGetSinConsultarElStock() throws Exception {
        cargarUnoDeCadaTipo();
        iniciar();
        String token = sesion();
        for (String metodo : new String[] {"POST", "PUT", "DELETE"}) {
            HttpResponse<String> respuesta = enviar(solicitud(RUTA + "?tipo=AUTOMOVIL", token)
                    .method(metodo, HttpRequest.BodyPublishers.noBody()).build());
            assertEquals(405, respuesta.statusCode(), metodo);
            assertEquals("GET", respuesta.headers().firstValue("Allow").orElse(""), metodo);
            assertEquals(JSON, tipo(respuesta), metodo);
        }
        assertEquals(0, repositorio.consultas.get());
    }

    @Test
    void errorDeBaseDevuelve500OkFalse() throws Exception {
        repositorio.fallar = true;
        iniciar();
        HttpResponse<String> respuesta = get(RUTA + "?tipo=AUTOMOVIL", sesion());
        assertEquals(500, respuesta.statusCode());
        assertEquals("{\"ok\":false}", respuesta.body());
        assertEquals(JSON, tipo(respuesta));
    }

    @Test
    void servidorSinServicioDeStockMantiene404YElDashboardSigue() throws Exception {
        ServicioAutenticacion servicio = servicio();
        servidor = new ServidorWeb(0, ServidorWeb.FRONTEND_POR_DEFECTO, servicio,
                () -> new ResumenPanel(1, 2, 3, 4, 5, 6), null);
        servidor.agregarFiltroAdmin(new FiltroSesion(servicio));
        servidor.iniciar();
        String token = sesion();
        HttpResponse<String> respuesta = get(RUTA + "?tipo=AUTOMOVIL", token);
        assertEquals(404, respuesta.statusCode());
        assertEquals("{\"error\":\"no encontrado\"}", respuesta.body());
        assertEquals(200, get("/api/admin/dashboard", token).statusCode());
    }

    @Test
    void paginasDeVehiculosSeSirvenConSesionConTablaYScript() throws Exception {
        iniciar();
        String token = sesion();
        Map<String, String[]> paginas = new LinkedHashMap<>();
        paginas.put("automoviles", new String[] {"AUTOMOVIL", "Carrocería"});
        paginas.put("camionetas", new String[] {"CAMIONETA", "Cabina", "Tracción"});
        paginas.put("motocicletas", new String[] {"MOTOCICLETA", "Estilo", "Cilindrada"});
        for (Map.Entry<String, String[]> pagina : paginas.entrySet()) {
            HttpResponse<String> respuesta = get("/admin/" + pagina.getKey(), token);
            String html = respuesta.body();
            String nombre = pagina.getKey();
            assertEquals(200, respuesta.statusCode(), nombre);
            assertTrue(tipo(respuesta).startsWith("text/html"), nombre);
            assertFalse(html.contains("Próximamente"), nombre);
            assertTrue(html.contains("data-tipo=\"" + pagina.getValue()[0] + "\""), nombre);
            assertTrue(html.contains("id=\"vehiculos-filas\""), nombre);
            assertTrue(html.contains("id=\"vehiculos-total\""), nombre);
            assertTrue(html.contains("Cargando…"), nombre);
            assertTrue(html.contains("id=\"vehiculos-error\""), nombre);
            for (String columna : new String[] {"Número de serie", "Marca", "Modelo", "Año", "Color",
                    "Condición", "Km", "Precio", "Estado", "Transmisión"}) {
                assertTrue(html.contains(">" + columna + "</th>"), nombre + ": " + columna);
            }
            for (int i = 1; i < pagina.getValue().length; i++) {
                assertTrue(html.contains(">" + pagina.getValue()[i] + "</th>"), nombre);
            }
            assertTrue(html.contains("/js/tema-admin.js"), nombre);
            assertTrue(html.contains("/js/api.js"), nombre);
            assertTrue(html.contains("/js/menu-admin.js"), nombre);
            assertTrue(html.contains("/js/vehiculos-admin.js"), nombre);
        }
    }

    @Test
    void paginaSinSesionRedirigeAlLogin() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = get("/admin/camionetas", null);
        assertEquals(302, respuesta.statusCode());
        assertEquals("/admin/login", respuesta.headers().firstValue("Location").orElse(""));
    }

    @Test
    void scriptsDeLaTablaUsanLaApiYMuestranElMensajeSinVehiculos() throws Exception {
        iniciar();
        HttpResponse<String> script = get("/js/vehiculos-admin.js", null);
        assertEquals(200, script.statusCode());
        assertTrue(script.body().contains("No hay vehículos cargados."));
        assertTrue(script.body().contains("window.Api.vehiculos("));
        assertFalse(script.body().contains("fetch("), "every API call lives in api.js");
        HttpResponse<String> api = get("/js/api.js", null);
        assertTrue(api.body().contains("\"/api/admin/vehiculos?tipo=\" + encodeURIComponent(tipo)"));
        assertTrue(api.body().contains("vehiculos: vehiculos"));
    }

    // --- Tipos de condición (T9, S12) ---

    private static final String RUTA_CONDICIONES = "/api/admin/condiciones";

    @Test
    void condicionesConSesionDevuelveCadaCondicionConSuReglaYLosVehiculosActivos() throws Exception {
        cargarUnoDeCadaTipo();
        Automovil borrado = auto("8AJBA3CD1N0000002");
        repositorio.guardar(borrado);
        stock.darDeBaja(borrado.getId());
        iniciar();
        HttpResponse<String> respuesta = get(RUTA_CONDICIONES, sesion());
        assertEquals(200, respuesta.statusCode());
        assertEquals(JSON, tipo(respuesta));
        assertEquals("no-store", respuesta.headers().firstValue("Cache-Control").orElse(""));
        assertEquals("[{\"codigo\":\"NUEVA\",\"descripcion\":\"Nueva\",\"reglaKilometraje\":\"0 km\","
                + "\"vehiculos\":1},{\"codigo\":\"USADA\",\"descripcion\":\"Usada\","
                + "\"reglaKilometraje\":\"Más de 0 km\",\"vehiculos\":2}]", respuesta.body());
    }

    @Test
    void condicionesSinVehiculosListaAmbasConCero() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = get(RUTA_CONDICIONES, sesion());
        assertEquals(200, respuesta.statusCode());
        assertEquals("[{\"codigo\":\"NUEVA\",\"descripcion\":\"Nueva\",\"reglaKilometraje\":\"0 km\","
                + "\"vehiculos\":0},{\"codigo\":\"USADA\",\"descripcion\":\"Usada\","
                + "\"reglaKilometraje\":\"Más de 0 km\",\"vehiculos\":0}]", respuesta.body());
    }

    @Test
    void condicionesSinSesionDevuelve401SinConsultarElStock() throws Exception {
        iniciar();
        for (String token : new String[] {null, "x".repeat(43)}) {
            HttpResponse<String> respuesta = get(RUTA_CONDICIONES, token);
            assertEquals(401, respuesta.statusCode(), String.valueOf(token));
            assertEquals("{\"error\":\"no autorizado\"}", respuesta.body());
        }
        assertEquals(0, repositorio.consultas.get());
    }

    @Test
    void condicionesConOtroMetodoDevuelve405ConAllowGetSinConsultarElStock() throws Exception {
        iniciar();
        String token = sesion();
        for (String metodo : new String[] {"POST", "PUT", "DELETE"}) {
            HttpResponse<String> respuesta = enviar(solicitud(RUTA_CONDICIONES, token)
                    .method(metodo, HttpRequest.BodyPublishers.noBody()).build());
            assertEquals(405, respuesta.statusCode(), metodo);
            assertEquals("GET", respuesta.headers().firstValue("Allow").orElse(""), metodo);
            assertEquals(JSON, tipo(respuesta), metodo);
        }
        assertEquals(0, repositorio.consultas.get());
    }

    @Test
    void condicionesConErrorDeBaseDevuelve500OkFalse() throws Exception {
        repositorio.fallar = true;
        iniciar();
        HttpResponse<String> respuesta = get(RUTA_CONDICIONES, sesion());
        assertEquals(500, respuesta.statusCode());
        assertEquals("{\"ok\":false}", respuesta.body());
    }

    @Test
    void condicionesSinServicioDeStockDevuelve404() throws Exception {
        ServicioAutenticacion servicio = servicio();
        servidor = new ServidorWeb(0, ServidorWeb.FRONTEND_POR_DEFECTO, servicio,
                () -> new ResumenPanel(1, 2, 3, 4, 5, 6), null);
        servidor.agregarFiltroAdmin(new FiltroSesion(servicio));
        servidor.iniciar();
        HttpResponse<String> respuesta = get(RUTA_CONDICIONES, sesion());
        assertEquals(404, respuesta.statusCode());
        assertEquals("{\"error\":\"no encontrado\"}", respuesta.body());
    }

    @Test
    void paginaDeCondicionesSeSirveConSesionConTablaYScript() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = get("/admin/condiciones", sesion());
        String html = respuesta.body();
        assertEquals(200, respuesta.statusCode());
        assertTrue(tipo(respuesta).startsWith("text/html"));
        assertTrue(html.contains("<title>Tipos de condición - ADA Admin</title>"), html);
        assertTrue(html.contains("id=\"condiciones-filas\""), html);
        assertTrue(html.contains("id=\"condiciones-error\""), html);
        assertTrue(html.contains("Cargando…"), html);
        for (String columna : new String[] {"Código", "Descripción", "Regla de kilometraje", "Vehículos"}) {
            assertTrue(html.contains(">" + columna + "</th>"), columna);
        }
        for (String script : new String[] {"/js/tema-admin.js", "/js/api.js", "/js/menu-admin.js",
                "/js/condiciones-admin.js"}) {
            assertTrue(html.contains(script), script);
        }
        HttpResponse<String> sinSesion = get("/admin/condiciones", null);
        assertEquals(302, sinSesion.statusCode());
        assertEquals("/admin/login", sinSesion.headers().firstValue("Location").orElse(""));
    }

    @Test
    void scriptDeCondicionesUsaLaApiYElMenuTieneLaEntradaTrasTiposDeVehiculo() throws Exception {
        iniciar();
        HttpResponse<String> script = get("/js/condiciones-admin.js", null);
        assertEquals(200, script.statusCode());
        assertTrue(script.body().contains("window.Api.condiciones("));
        assertFalse(script.body().contains("fetch("), "every API call lives in api.js");
        String api = get("/js/api.js", null).body();
        assertTrue(api.contains("obtenerJsonAdmin(\"/api/admin/condiciones\")"));
        assertTrue(api.contains("condiciones: condiciones"));
        String menu = get("/js/menu-admin.js", null).body();
        String tiposVehiculo = "{ texto: \"Tipos de vehículo\", url: \"/admin/tipos-vehiculo\" },";
        int entrada = menu.indexOf(tiposVehiculo);
        assertTrue(entrada > menu.indexOf("titulo: \"VEHÍCULOS\""), "Tipos de vehículo missing");
        String siguiente = menu.substring(entrada + tiposVehiculo.length()).stripLeading();
        assertTrue(siguiente.startsWith("{ texto: \"Tipos de condición\", url: \"/admin/condiciones\" }"),
                siguiente);
    }

    // --- Tipos de estado (T10, S13) ---

    private static final String RUTA_ESTADOS = "/api/admin/estados";

    @Test
    void estadosConSesionDevuelveCadaEstadoConLosVehiculosActivos() throws Exception {
        cargarUnoDeCadaTipo();
        Automovil borrado = auto("8AJBA3CD1N0000002");
        repositorio.guardar(borrado);
        stock.darDeBaja(borrado.getId());
        iniciar();
        HttpResponse<String> respuesta = get(RUTA_ESTADOS, sesion());
        assertEquals(200, respuesta.statusCode());
        assertEquals(JSON, tipo(respuesta));
        assertEquals("no-store", respuesta.headers().firstValue("Cache-Control").orElse(""));
        assertEquals("[{\"codigo\":\"DISPONIBLE\",\"descripcion\":\"Disponible\",\"vehiculos\":1},"
                + "{\"codigo\":\"RESERVADA\",\"descripcion\":\"Reservada\",\"vehiculos\":1},"
                + "{\"codigo\":\"VENDIDA\",\"descripcion\":\"Vendida\",\"vehiculos\":0},"
                + "{\"codigo\":\"FUERA_DE_EXHIBICION\",\"descripcion\":\"Fuera de exhibición\",\"vehiculos\":1}]",
                respuesta.body());
    }

    @Test
    void estadosSinVehiculosListaTodosConCero() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = get(RUTA_ESTADOS, sesion());
        assertEquals(200, respuesta.statusCode());
        assertEquals("[{\"codigo\":\"DISPONIBLE\",\"descripcion\":\"Disponible\",\"vehiculos\":0},"
                + "{\"codigo\":\"RESERVADA\",\"descripcion\":\"Reservada\",\"vehiculos\":0},"
                + "{\"codigo\":\"VENDIDA\",\"descripcion\":\"Vendida\",\"vehiculos\":0},"
                + "{\"codigo\":\"FUERA_DE_EXHIBICION\",\"descripcion\":\"Fuera de exhibición\",\"vehiculos\":0}]",
                respuesta.body());
    }

    @Test
    void estadosSinSesionDevuelve401SinConsultarElStock() throws Exception {
        iniciar();
        for (String token : new String[] {null, "x".repeat(43)}) {
            HttpResponse<String> respuesta = get(RUTA_ESTADOS, token);
            assertEquals(401, respuesta.statusCode(), String.valueOf(token));
            assertEquals("{\"error\":\"no autorizado\"}", respuesta.body());
        }
        assertEquals(0, repositorio.consultas.get());
    }

    @Test
    void estadosConOtroMetodoDevuelve405ConAllowGetSinConsultarElStock() throws Exception {
        iniciar();
        String token = sesion();
        for (String metodo : new String[] {"POST", "PUT", "DELETE"}) {
            HttpResponse<String> respuesta = enviar(solicitud(RUTA_ESTADOS, token)
                    .method(metodo, HttpRequest.BodyPublishers.noBody()).build());
            assertEquals(405, respuesta.statusCode(), metodo);
            assertEquals("GET", respuesta.headers().firstValue("Allow").orElse(""), metodo);
            assertEquals(JSON, tipo(respuesta), metodo);
        }
        assertEquals(0, repositorio.consultas.get());
    }

    @Test
    void estadosConErrorDeBaseDevuelve500OkFalse() throws Exception {
        repositorio.fallar = true;
        iniciar();
        HttpResponse<String> respuesta = get(RUTA_ESTADOS, sesion());
        assertEquals(500, respuesta.statusCode());
        assertEquals("{\"ok\":false}", respuesta.body());
    }

    @Test
    void estadosSinServicioDeStockDevuelve404() throws Exception {
        ServicioAutenticacion servicio = servicio();
        servidor = new ServidorWeb(0, ServidorWeb.FRONTEND_POR_DEFECTO, servicio,
                () -> new ResumenPanel(1, 2, 3, 4, 5, 6), null);
        servidor.agregarFiltroAdmin(new FiltroSesion(servicio));
        servidor.iniciar();
        HttpResponse<String> respuesta = get(RUTA_ESTADOS, sesion());
        assertEquals(404, respuesta.statusCode());
        assertEquals("{\"error\":\"no encontrado\"}", respuesta.body());
    }

    @Test
    void paginaDeEstadosSeSirveConSesionConTablaYScript() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = get("/admin/estados", sesion());
        String html = respuesta.body();
        assertEquals(200, respuesta.statusCode());
        assertTrue(tipo(respuesta).startsWith("text/html"));
        assertTrue(html.contains("<title>Tipos de estado - ADA Admin</title>"), html);
        assertTrue(html.contains("id=\"estados-filas\""), html);
        assertTrue(html.contains("id=\"estados-error\""), html);
        assertTrue(html.contains("Cargando…"), html);
        for (String columna : new String[] {"Código", "Descripción", "Vehículos"}) {
            assertTrue(html.contains(">" + columna + "</th>"), columna);
        }
        for (String script : new String[] {"/js/tema-admin.js", "/js/api.js", "/js/menu-admin.js",
                "/js/estados-admin.js"}) {
            assertTrue(html.contains(script), script);
        }
        HttpResponse<String> sinSesion = get("/admin/estados", null);
        assertEquals(302, sinSesion.statusCode());
        assertEquals("/admin/login", sinSesion.headers().firstValue("Location").orElse(""));
    }

    @Test
    void scriptDeEstadosUsaLaApiYElMenuTieneLaEntradaTrasTiposDeCondicion() throws Exception {
        iniciar();
        HttpResponse<String> script = get("/js/estados-admin.js", null);
        assertEquals(200, script.statusCode());
        assertTrue(script.body().contains("window.Api.estados("));
        assertFalse(script.body().contains("fetch("), "every API call lives in api.js");
        String api = get("/js/api.js", null).body();
        assertTrue(api.contains("obtenerJsonAdmin(\"/api/admin/estados\")"));
        assertTrue(api.contains("estados: estados"));
        String menu = get("/js/menu-admin.js", null).body();
        String condiciones = "{ texto: \"Tipos de condición\", url: \"/admin/condiciones\" },";
        int entrada = menu.indexOf(condiciones);
        assertTrue(entrada > menu.indexOf("titulo: \"VEHÍCULOS\""), "Tipos de condición missing");
        String siguiente = menu.substring(entrada + condiciones.length()).stripLeading();
        assertTrue(siguiente.startsWith("{ texto: \"Tipos de estado\", url: \"/admin/estados\" }"), siguiente);
    }

    // --- Data ---

    private void cargarUnoDeCadaTipo() {
        repositorio.guardar(auto("8AJBA3CD1N1234567"));

        Camioneta camioneta = new Camioneta();
        completar(camioneta, "8AJFR22G1N7654321", "Ford", "Ranger", 2020, "Blanco", Condicion.USADA, 45000,
                "18000000", EstadoUnidad.RESERVADA, Transmision.MECANICA);
        camioneta.setCabina(TipoCabina.DOBLE);
        camioneta.setTraccion(Traccion.T4X4);
        repositorio.guardar(camioneta);

        Motocicleta moto = new Motocicleta();
        completar(moto, "CUADRO-77", "Honda", "Wave", 2021, "Negro", Condicion.USADA, 500,
                "1500000.99", EstadoUnidad.FUERA_DE_EXHIBICION, Transmision.MECANICA);
        moto.setEstilo(EstiloMotocicleta.DEPORTIVA);
        moto.setCilindrada(110);
        repositorio.guardar(moto);
    }

    private static Automovil auto(String vin) {
        Automovil auto = new Automovil();
        completar(auto, vin, "Toyota", "Corolla", 2024, "Gris", Condicion.NUEVA, 0, "25000000.50",
                EstadoUnidad.DISPONIBLE, Transmision.AUTOMATICA);
        auto.setCarroceria(TipoCarroceria.SEDAN);
        return auto;
    }

    private static void completar(Vehiculo vehiculo, String serie, String marca, String modelo, int anio,
                                  String color, Condicion condicion, int km, String precio,
                                  EstadoUnidad estado, Transmision transmision) {
        vehiculo.setNumeroSerie(serie);
        vehiculo.setModeloId(7);
        vehiculo.setMarca(marca);
        vehiculo.setModelo(modelo);
        vehiculo.setAnio(anio);
        vehiculo.setColor(color);
        vehiculo.setCondicion(condicion);
        vehiculo.setKilometraje(km);
        vehiculo.setPrecio(new BigDecimal(precio));
        vehiculo.setEstado(estado);
        vehiculo.setTransmision(transmision);
    }

    // --- Fakes ---

    /** In-memory stock of active vehicles that counts every listing and can fail like the database. */
    private static final class RepositorioEnMemoria implements RepositorioVehiculos {
        final Map<Long, Vehiculo> activos = new LinkedHashMap<>();
        final AtomicInteger consultas = new AtomicInteger();
        volatile boolean fallar;
        private long siguienteId = 41;

        @Override
        public Vehiculo guardar(Vehiculo vehiculo) {
            if (vehiculo.getId() == null) {
                vehiculo.setId(siguienteId++);
            }
            activos.put(vehiculo.getId(), vehiculo);
            return vehiculo;
        }

        @Override
        public Optional<Vehiculo> buscarPorId(Long id) {
            return Optional.ofNullable(activos.get(id));
        }

        @Override
        public List<Vehiculo> listarTodos() {
            consultas.incrementAndGet();
            if (fallar) {
                throw new PersistenciaException("No se pudo consultar el stock.", new SQLException("caida"));
            }
            return new ArrayList<>(activos.values());
        }

        @Override
        public boolean eliminar(Long id) {
            return activos.remove(id) != null;
        }

        @Override
        public List<Vehiculo> buscarPorMarca(String texto) {
            return List.of();
        }

        @Override
        public Optional<Vehiculo> buscarPorNumeroSerie(String numeroSerie) {
            return Optional.empty();
        }

        @Override
        public boolean existeNumeroSerie(String numeroSerie, Long excluirId) {
            return false;
        }
    }

    private static final class CatalogoVacio implements CatalogoVehiculos {
        @Override
        public List<ElementoCatalogo> buscarMarcas(TipoVehiculo tipo, String texto) {
            return List.of();
        }

        @Override
        public List<ElementoCatalogo> listarModelos(int marcaId, TipoVehiculo tipo) {
            return List.of();
        }

        @Override
        public int crearModelo(int marcaId, TipoVehiculo tipo, String nombre) {
            throw new UnsupportedOperationException();
        }
    }

    // --- Helpers ---

    private void iniciar() throws Exception {
        ServicioAutenticacion servicio = servicio();
        servidor = new ServidorWeb(0, ServidorWeb.FRONTEND_POR_DEFECTO, servicio,
                () -> new ResumenPanel(0, 0, 0, 0, 0, 0), null, stock);
        servidor.agregarFiltroAdmin(new FiltroSesion(servicio));
        servidor.iniciar();
    }

    private static ServicioAutenticacion servicio() {
        CredencialEmpleado admin = new CredencialEmpleado(1, "admin", HASH);
        RepositorioCredenciales credenciales =
                usuario -> "admin".equals(usuario) ? Optional.of(admin) : Optional.empty();
        return new ServicioAutenticacion(credenciales, new AlmacenSesiones(Clock.systemUTC()));
    }

    private String sesion() throws Exception {
        HttpResponse<String> respuesta = enviar(solicitud("/api/admin/login", null)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("usuario=admin&contrasena=" + CLAVE))
                .build());
        Matcher coincidencia = COOKIE_SESION.matcher(respuesta.headers().firstValue("Set-Cookie").orElse(""));
        assertTrue(coincidencia.matches(), "no session cookie");
        return coincidencia.group(1);
    }

    private HttpResponse<String> get(String ruta, String token) throws Exception {
        return enviar(solicitud(ruta, token).GET().build());
    }

    private HttpRequest.Builder solicitud(String ruta, String token) {
        HttpRequest.Builder constructor = HttpRequest.newBuilder(
                URI.create("http://localhost:" + servidor.obtenerPuerto() + ruta));
        if (token != null) {
            constructor.header("Cookie", "ADA_SESION=" + token);
        }
        return constructor;
    }

    private HttpResponse<String> enviar(HttpRequest solicitud) throws Exception {
        return cliente.send(solicitud, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static String tipo(HttpResponse<String> respuesta) {
        return respuesta.headers().firstValue("Content-Type").orElse("");
    }
}
