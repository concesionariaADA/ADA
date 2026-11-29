package com.ada.servidor;

import com.ada.autenticacion.AlmacenSesiones;
import com.ada.autenticacion.HashContrasena;
import com.ada.autenticacion.ServicioAutenticacion;
import com.ada.empleados.CredencialEmpleado;
import com.ada.empleados.RepositorioCredenciales;
import com.ada.panel.ResumenPanel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * "Menú consola" module of the admin (T6, S8): {@code POST /api/admin/consola} through the
 * real server with a fake {@link LanzadorConsola}, plus the page and the sidebar entry
 * served from the real {@code frontend/} directory.
 */
class MenuConsolaAdminTest {

    private static final String CLAVE = "clave-secreta-1";
    private static final String HASH = HashContrasena.generar(CLAVE.toCharArray());
    private static final String JSON = "application/json; charset=utf-8";
    private static final String RUTA = "/api/admin/consola";
    private static final Pattern COOKIE_SESION = Pattern.compile(
            "ADA_SESION=([A-Za-z0-9_-]{43}); Path=/; HttpOnly; SameSite=Strict");

    private ServidorWeb servidor;
    private final HttpClient cliente = HttpClient.newHttpClient();
    private final AtomicInteger lanzamientos = new AtomicInteger();
    private final List<InetAddress> direccionesRevisadas = new CopyOnWriteArrayList<>();

    @AfterEach
    void detener() {
        if (servidor != null) {
            servidor.detener();
        }
    }

    @Test
    void conSesionDesdeLoopbackAbreLaConsolaUnaVez() throws Exception {
        iniciar(lanzador(true, null), registrando(InetAddress::isLoopbackAddress));
        HttpResponse<String> respuesta = post(RUTA, sesion());
        assertEquals(200, respuesta.statusCode());
        assertEquals("{\"ok\":true}", respuesta.body());
        assertEquals(JSON, tipo(respuesta));
        assertEquals("no-store", respuesta.headers().firstValue("Cache-Control").orElse(""));
        assertEquals(1, lanzamientos.get());
        assertEquals(1, direccionesRevisadas.size());
        assertTrue(direccionesRevisadas.get(0).isLoopbackAddress());
    }

    @Test
    void sinSesionDevuelve401SinAbrirLaConsola() throws Exception {
        iniciar(lanzador(true, null), InetAddress::isLoopbackAddress);
        for (String token : new String[] {null, "x".repeat(43)}) {
            HttpResponse<String> respuesta = post(RUTA, token);
            assertEquals(401, respuesta.statusCode(), String.valueOf(token));
            assertEquals("{\"error\":\"no autorizado\"}", respuesta.body());
            assertEquals(JSON, tipo(respuesta));
        }
        assertEquals(0, lanzamientos.get());
    }

    @Test
    void otroMetodoDevuelve405ConAllowPostSinAbrirLaConsola() throws Exception {
        iniciar(lanzador(true, null), InetAddress::isLoopbackAddress);
        String token = sesion();
        for (String metodo : new String[] {"GET", "PUT", "DELETE"}) {
            HttpResponse<String> respuesta = enviar(solicitud(RUTA, token)
                    .method(metodo, HttpRequest.BodyPublishers.noBody()).build());
            assertEquals(405, respuesta.statusCode(), metodo);
            assertEquals("POST", respuesta.headers().firstValue("Allow").orElse(""), metodo);
            assertEquals(JSON, tipo(respuesta), metodo);
        }
        assertEquals(0, lanzamientos.get());
    }

    @Test
    void direccionRemotaNoLoopbackDevuelve403SinAbrirLaConsola() throws Exception {
        iniciar(lanzador(true, null), registrando(direccion -> false));
        HttpResponse<String> respuesta = post(RUTA, sesion());
        assertEquals(403, respuesta.statusCode());
        assertEquals("{\"error\":\"El menú de consola solo se abre desde la PC del servidor.\"}",
                respuesta.body());
        assertEquals(JSON, tipo(respuesta));
        assertEquals(1, direccionesRevisadas.size());
        assertEquals(0, lanzamientos.get());
    }

    @Test
    void sistemaNoWindowsDevuelve501SinAbrirLaConsola() throws Exception {
        iniciar(lanzador(false, null), InetAddress::isLoopbackAddress);
        HttpResponse<String> respuesta = post(RUTA, sesion());
        assertEquals(501, respuesta.statusCode());
        assertEquals("{\"error\":\"El menú de consola solo se abre en Windows.\"}", respuesta.body());
        assertEquals(JSON, tipo(respuesta));
        assertEquals(0, lanzamientos.get());
    }

    @Test
    void falloAlLanzarDevuelve500ConMensaje() throws Exception {
        iniciar(lanzador(true, new IOException("CreateProcess error=2")), InetAddress::isLoopbackAddress);
        HttpResponse<String> respuesta = post(RUTA, sesion());
        assertEquals(500, respuesta.statusCode());
        assertEquals("{\"error\":\"No se pudo abrir el menú de consola.\"}", respuesta.body());
        assertEquals(JSON, tipo(respuesta));
        assertEquals(1, lanzamientos.get());
    }

    @Test
    void servidorSinMenuConsolaMantiene404YElDashboardSigue() throws Exception {
        ServicioAutenticacion servicio = servicio();
        servidor = new ServidorWeb(0, ServidorWeb.FRONTEND_POR_DEFECTO, servicio,
                () -> new ResumenPanel(1, 2, 3, 4, 5, 6));
        servidor.agregarFiltroAdmin(new FiltroSesion(servicio));
        servidor.iniciar();
        String token = sesion();
        HttpResponse<String> respuesta = post(RUTA, token);
        assertEquals(404, respuesta.statusCode());
        assertEquals("{\"error\":\"no encontrado\"}", respuesta.body());
        assertEquals(200, get("/api/admin/dashboard", token).statusCode());
    }

    @Test
    void paginaDelMenuConsolaSeSirveConSesionYTieneElBoton() throws Exception {
        iniciar(lanzador(true, null), InetAddress::isLoopbackAddress);
        HttpResponse<String> respuesta = get("/admin/consola", sesion());
        assertEquals(200, respuesta.statusCode());
        assertTrue(tipo(respuesta).startsWith("text/html"), tipo(respuesta));
        assertTrue(respuesta.body().contains("Abrir menú de consola"));
        assertTrue(respuesta.body().contains("/js/api.js"));
        assertTrue(respuesta.body().contains("/js/menu-admin.js"));
        assertEquals(0, lanzamientos.get());
    }

    @Test
    void paginaDelMenuConsolaSinSesionRedirigeAlLogin() throws Exception {
        iniciar(lanzador(true, null), InetAddress::isLoopbackAddress);
        HttpResponse<String> respuesta = get("/admin/consola", null);
        assertEquals(302, respuesta.statusCode());
        assertEquals("/admin/login", respuesta.headers().firstValue("Location").orElse(""));
    }

    @Test
    void menuLateralTieneLaEntradaMenuConsolaEnVehiculos() throws Exception {
        iniciar(lanzador(true, null), InetAddress::isLoopbackAddress);
        HttpResponse<String> respuesta = get("/js/menu-admin.js", null);
        assertEquals(200, respuesta.statusCode());
        String menu = respuesta.body();
        int vehiculos = menu.indexOf("titulo: \"VEHÍCULOS\"");
        int empleados = menu.indexOf("titulo: \"EMPLEADOS\"");
        int entrada = menu.indexOf("{ texto: \"Menú consola\", url: \"/admin/consola\" }");
        assertTrue(vehiculos >= 0 && empleados > vehiculos, "menu sections not found");
        assertTrue(entrada > vehiculos && entrada < empleados, "entry missing from VEHÍCULOS");
    }

    // --- Fakes ---

    /** Fake launcher: reports the given OS support and counts (and optionally fails) every launch. */
    private LanzadorConsola lanzador(boolean soportado, IOException error) {
        return new LanzadorConsola() {
            @Override
            public boolean esSistemaSoportado() {
                return soportado;
            }

            @Override
            public void abrir() throws IOException {
                lanzamientos.incrementAndGet();
                if (error != null) {
                    throw error;
                }
            }
        };
    }

    private Predicate<InetAddress> registrando(Predicate<InetAddress> esLocal) {
        return direccion -> {
            direccionesRevisadas.add(direccion);
            return esLocal.test(direccion);
        };
    }

    // --- Helpers ---

    private void iniciar(LanzadorConsola lanzador, Predicate<InetAddress> esLocal) throws Exception {
        ServicioAutenticacion servicio = servicio();
        servidor = new ServidorWeb(0, ServidorWeb.FRONTEND_POR_DEFECTO, servicio,
                () -> new ResumenPanel(0, 0, 0, 0, 0, 0));
        servidor.configurarMenuConsola(lanzador, esLocal);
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

    private HttpResponse<String> post(String ruta, String token) throws Exception {
        return enviar(solicitud(ruta, token).POST(HttpRequest.BodyPublishers.noBody()).build());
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
