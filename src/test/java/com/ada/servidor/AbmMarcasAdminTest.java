package com.ada.servidor;

import com.ada.autenticacion.AlmacenSesiones;
import com.ada.autenticacion.HashContrasena;
import com.ada.autenticacion.ServicioAutenticacion;
import com.ada.catalogo.HabilitacionMarcas;
import com.ada.catalogo.Marca;
import com.ada.catalogo.Modelo;
import com.ada.catalogo.RepositorioCatalogo;
import com.ada.catalogo.TipoVehiculo;
import com.ada.empleados.CredencialEmpleado;
import com.ada.empleados.RepositorioCredenciales;
import com.ada.panel.ResumenPanel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * "Alta de marca", "Deshabilitar" and "Cambiar logo" of the {@code /admin} brand page (S3, S4)
 * through the real server, with an in-memory brand table and a temporary frontend folder, so no
 * test image ever lands in the project's {@code frontend/img}.
 */
class AbmMarcasAdminTest {

    private static final String CLAVE = "clave-secreta-1";
    private static final String HASH = HashContrasena.generar(CLAVE.toCharArray());
    private static final Pattern COOKIE_SESION = Pattern.compile(
            "ADA_SESION=([A-Za-z0-9_-]{43}); Path=/; HttpOnly; SameSite=Strict");
    private static final Pattern RESPUESTA_LOGO = Pattern.compile(
            "\\{\"ok\":true,\"id\":(\\d+),\"logoRuta\":\"(/img/marcas/[0-9a-f-]{36}\\.(png|jpg|webp|gif|bmp|avif))\"}");

    @TempDir
    Path frontend;

    private ServidorWeb servidor;
    private final HttpClient cliente = HttpClient.newHttpClient();
    private final Marcas marcas = new Marcas();

    @AfterEach
    void detener() {
        if (servidor != null) {
            servidor.detener();
        }
    }

    // --- Alta de marca ---

    @Test
    void habilitarGuardaElLogoEnImgMarcasYHabilitaLaMarca() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = subir("/api/admin/marcas/habilitar?id=7", AlmacenImagenesTest.png(),
                "image/png", sesion());
        assertEquals(200, respuesta.statusCode(), respuesta.body());
        Matcher coincidencia = RESPUESTA_LOGO.matcher(respuesta.body());
        assertTrue(coincidencia.matches(), respuesta.body());
        assertEquals("7", coincidencia.group(1));
        String ruta = coincidencia.group(2);

        Marcas.Estado estado = marcas.estado(7);
        assertTrue(estado.habilitada);
        assertFalse(estado.baja);
        assertEquals(ruta, estado.logo);
        assertArrayEquals(AlmacenImagenesTest.png(), Files.readAllBytes(frontend.resolve(ruta.substring(1))));

        // The public static handler serves it, without a session.
        HttpResponse<String> imagen = enviar(solicitud(ruta, null).GET().build());
        assertEquals(200, imagen.statusCode());
        assertEquals("image/png", imagen.headers().firstValue("Content-Type").orElse(""));
        assertEquals("nosniff", imagen.headers().firstValue("X-Content-Type-Options").orElse(""));

        // And the brand list carries it.
        String lista = enviar(solicitud("/api/admin/marcas", sesion()).GET().build()).body();
        assertTrue(lista.contains("\"id\":7,") && lista.contains("\"habilitada\":true,\"baja\":false,\"logoRuta\":\""
                + ruta + "\""), lista);
    }

    @Test
    void elFormatoLoDecideElContenidoNoElContentTypeNiElNombre() throws Exception {
        iniciar();
        String token = sesion();
        HttpResponse<String> respuesta = subir("/api/admin/marcas/habilitar?id=7", AlmacenImagenesTest.webp(),
                "image/png", token);
        assertEquals(200, respuesta.statusCode(), respuesta.body());
        assertTrue(marcas.estado(7).logo.endsWith(".webp"), marcas.estado(7).logo);

        HttpResponse<String> svg = subir("/api/admin/marcas/habilitar?id=8",
                "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>"
                        .getBytes(StandardCharsets.UTF_8), "image/png", token);
        assertEquals(415, svg.statusCode());
        assertEquals("{\"error\":\"" + AlmacenImagenes.ERROR_FORMATO + "\",\"campo\":\"logo\"}", svg.body());
        assertFalse(marcas.estado(8).habilitada);
        assertNull(marcas.estado(8).logo);
    }

    @Test
    void imagenVaciaOMayorADosMegasSeRechazaSinTocarLaMarca() throws Exception {
        iniciar();
        String token = sesion();
        HttpResponse<String> vacia = subir("/api/admin/marcas/habilitar?id=8", new byte[0], "image/png", token);
        assertEquals(400, vacia.statusCode());
        assertEquals("{\"error\":\"" + AlmacenImagenes.ERROR_VACIA + "\",\"campo\":\"logo\"}", vacia.body());

        byte[] grande = Arrays.copyOf(AlmacenImagenesTest.png(), AlmacenImagenes.TAMANO_MAXIMO + 1);
        HttpResponse<String> excedida = subir("/api/admin/marcas/habilitar?id=8", grande, "image/png", token);
        assertEquals(413, excedida.statusCode());
        assertEquals("{\"error\":\"" + AlmacenImagenes.ERROR_TAMANO + "\",\"campo\":\"logo\"}", excedida.body());

        assertFalse(marcas.estado(8).habilitada);
        assertEquals(0, archivosGuardados());
    }

    @Test
    void marcaInexistenteODadaDeBajaDevuelve404YNoDejaArchivo() throws Exception {
        iniciar();
        String token = sesion();
        for (String id : new String[] {"99", "9"}) {
            HttpResponse<String> respuesta = subir("/api/admin/marcas/habilitar?id=" + id,
                    AlmacenImagenesTest.png(), "image/png", token);
            assertEquals(404, respuesta.statusCode(), id);
            assertEquals("{\"error\":\"" + AbmMarcasAdmin.ERROR_INEXISTENTE + "\"}", respuesta.body(), id);
        }
        assertFalse(marcas.estado(9).habilitada);
        assertEquals(0, archivosGuardados());
    }

    @Test
    void idFaltanteOInvalidoDevuelve400() throws Exception {
        iniciar();
        String token = sesion();
        for (String consulta : new String[] {"", "?id=", "?id=abc", "?id=-1", "?id=0", "?id=7&id=8",
            "?id=1234567890"}) {
            HttpResponse<String> respuesta = subir("/api/admin/marcas/habilitar" + consulta,
                    AlmacenImagenesTest.png(), "image/png", token);
            assertEquals(400, respuesta.statusCode(), consulta);
            assertEquals("{\"error\":\"" + AbmMarcasAdmin.ERROR_MARCA + "\",\"campo\":\"id\"}", respuesta.body(),
                    consulta);
        }
        assertEquals(0, archivosGuardados());
    }

    // --- Deshabilitar ---

    @Test
    void deshabilitarOcultaLaMarcaPeroConservaSuLogoYNuncaLaDaDeBaja() throws Exception {
        iniciar();
        String token = sesion();
        subir("/api/admin/marcas/habilitar?id=7", AlmacenImagenesTest.png(), "image/png", token);
        String logo = marcas.estado(7).logo;

        HttpResponse<String> respuesta = formulario("/api/admin/marcas/deshabilitar", "id=7", token);
        assertEquals(200, respuesta.statusCode(), respuesta.body());
        assertEquals("{\"ok\":true,\"id\":7}", respuesta.body());
        Marcas.Estado estado = marcas.estado(7);
        assertFalse(estado.habilitada);
        assertFalse(estado.baja);
        assertEquals(logo, estado.logo);
        assertTrue(Files.exists(frontend.resolve(logo.substring(1))));
    }

    @Test
    void deshabilitarValidaElIdYElFormulario() throws Exception {
        iniciar();
        String token = sesion();
        assertEquals(404, formulario("/api/admin/marcas/deshabilitar", "id=99", token).statusCode());
        assertEquals(404, formulario("/api/admin/marcas/deshabilitar", "id=9", token).statusCode());
        assertTrue(marcas.estado(9).baja);
        assertEquals(400, formulario("/api/admin/marcas/deshabilitar", "id=x", token).statusCode());
        HttpResponse<String> noFormulario = subir("/api/admin/marcas/deshabilitar", "id=7".getBytes(StandardCharsets.UTF_8),
                "text/plain", token);
        assertEquals(415, noFormulario.statusCode());
    }

    // --- Cambiar logo ---

    @Test
    void cambiarLogoReemplazaLaRutaYConservaElArchivoAnterior() throws Exception {
        iniciar();
        String token = sesion();
        subir("/api/admin/marcas/habilitar?id=7", AlmacenImagenesTest.png(), "image/png", token);
        String anterior = marcas.estado(7).logo;

        HttpResponse<String> respuesta = subir("/api/admin/marcas/logo?id=7", AlmacenImagenesTest.gif(),
                "image/gif", token);
        assertEquals(200, respuesta.statusCode(), respuesta.body());
        Matcher coincidencia = RESPUESTA_LOGO.matcher(respuesta.body());
        assertTrue(coincidencia.matches(), respuesta.body());
        String nuevo = coincidencia.group(2);
        assertNotEquals(anterior, nuevo);
        assertEquals(nuevo, marcas.estado(7).logo);
        assertTrue(marcas.estado(7).habilitada);
        assertTrue(Files.exists(frontend.resolve(anterior.substring(1))), "old images are never deleted");
        assertTrue(Files.exists(frontend.resolve(nuevo.substring(1))));
    }

    @Test
    void cambiarLogoDeUnaMarcaNoHabilitadaDevuelve404() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = subir("/api/admin/marcas/logo?id=8", AlmacenImagenesTest.png(),
                "image/png", sesion());
        assertEquals(404, respuesta.statusCode());
        assertEquals("{\"error\":" + Respuestas.textoJson(AbmMarcasAdmin.ERROR_NO_HABILITADA) + "}", respuesta.body());
        assertFalse(marcas.estado(8).habilitada);
        assertNull(marcas.estado(8).logo);
        assertEquals(0, archivosGuardados());
    }

    // --- Session, methods, errors ---

    @Test
    void sinSesionDevuelve401YNoGuardaNada() throws Exception {
        iniciar();
        for (String ruta : new String[] {"/api/admin/marcas/habilitar?id=7", "/api/admin/marcas/logo?id=7",
            "/api/admin/marcas/deshabilitar"}) {
            for (String token : new String[] {null, "x".repeat(43)}) {
                HttpResponse<String> respuesta = subir(ruta, AlmacenImagenesTest.png(), "image/png", token);
                assertEquals(401, respuesta.statusCode(), ruta);
                assertEquals("{\"error\":\"no autorizado\"}", respuesta.body(), ruta);
            }
        }
        assertFalse(marcas.estado(7).habilitada);
        assertEquals(0, archivosGuardados());
    }

    @Test
    void otroMetodoDevuelve405ConAllowPost() throws Exception {
        iniciar();
        String token = sesion();
        for (String ruta : new String[] {"/api/admin/marcas/habilitar", "/api/admin/marcas/logo",
            "/api/admin/marcas/deshabilitar"}) {
            HttpResponse<String> respuesta = enviar(solicitud(ruta, token).GET().build());
            assertEquals(405, respuesta.statusCode(), ruta);
            assertEquals("POST", respuesta.headers().firstValue("Allow").orElse(""), ruta);
        }
    }

    @Test
    void errorDeBaseDevuelve500YDescartaElArchivoNuevo() throws Exception {
        iniciar();
        marcas.fallar = true;
        HttpResponse<String> respuesta = subir("/api/admin/marcas/habilitar?id=7", AlmacenImagenesTest.png(),
                "image/png", sesion());
        assertEquals(500, respuesta.statusCode());
        assertEquals("{\"ok\":false}", respuesta.body());
        assertEquals(0, archivosGuardados());
    }

    @Test
    void sinConfigurarLasMarcasLasRutasDevuelven404() throws Exception {
        ServicioAutenticacion servicio = servicio();
        servidor = new ServidorWeb(0, frontend, servicio, () -> new ResumenPanel(0, 0, 0, 0, 0, 0), marcas);
        servidor.agregarFiltroAdmin(new FiltroSesion(servicio));
        servidor.iniciar();
        HttpResponse<String> respuesta = subir("/api/admin/marcas/habilitar?id=7", AlmacenImagenesTest.png(),
                "image/png", sesion());
        assertEquals(404, respuesta.statusCode());
        assertEquals(200, enviar(solicitud("/api/admin/marcas", sesion()).GET().build()).statusCode());
    }

    // --- Page and script ---

    @Test
    void paginaYScriptTienenAltaDeMarcaYAccionesSinFetch() throws Exception {
        ServicioAutenticacion servicio = servicio();
        servidor = new ServidorWeb(0, ServidorWeb.FRONTEND_POR_DEFECTO, servicio,
                () -> new ResumenPanel(0, 0, 0, 0, 0, 0), marcas);
        servidor.agregarFiltroAdmin(new FiltroSesion(servicio));
        servidor.iniciar();
        String html = enviar(solicitud("/admin/marcas", sesion()).GET().build()).body();
        assertTrue(html.contains("id=\"marca-alta\""), "Alta de marca button");
        assertTrue(html.contains(">Alta de marca</button>"), "Alta de marca button text");
        assertTrue(html.contains(">Logo</th>") && html.contains(">Acción</th>"), "Logo and Acción columns");

        String script = enviar(solicitud("/js/marcas-admin.js", null).GET().build()).body();
        for (String texto : new String[] {"CANCELAR", "ACEPTAR", "Deshabilitar", "Cambiar logo", "bootstrap.Modal",
            "image/png,image/jpeg,image/webp,image/gif,image/bmp,image/avif"}) {
            assertTrue(script.contains(texto), texto);
        }
        assertTrue(script.contains("boton.setAttribute(\"data-bs-toggle\", \"dropdown\")"), "gear dropdown");
        assertTrue(script.contains("\"d-flex flex-column flex-grow-1 overflow-hidden\""), "modal form keeps flex");
        assertFalse(script.contains("fetch("), "every API call lives in api.js");
        assertFalse(script.contains("innerHTML"), "values go in with textContent");
        String api = enviar(solicitud("/js/api.js", null).GET().build()).body();
        for (String ruta : new String[] {"/api/admin/marcas/habilitar", "/api/admin/marcas/logo",
            "/api/admin/marcas/deshabilitar", "/api/admin/vehiculos/imagen"}) {
            assertTrue(api.contains(ruta), ruta);
        }
    }

    // --- Fakes ---

    /** In-memory brand table with the same rules as the database UPDATEs. Also serves the list. */
    private static final class Marcas implements HabilitacionMarcas, RepositorioCatalogo {

        static final class Estado {
            final String nombre;
            boolean habilitada;
            boolean baja;
            String logo;

            Estado(String nombre, boolean baja) {
                this.nombre = nombre;
                this.baja = baja;
            }
        }

        private final Map<Integer, Estado> filas = new ConcurrentHashMap<>(Map.of(
                7, new Estado("HONDA", false), 8, new Estado("TOYOTA", false), 9, new Estado("VIEJA", true)));
        volatile boolean fallar;

        Estado estado(int id) {
            return filas.get(id);
        }

        private void quizasFallar() throws SQLException {
            if (fallar) {
                throw new SQLException("connection refused", "08001");
            }
        }

        @Override
        public boolean habilitar(int marcaId, String logoRuta) throws SQLException {
            quizasFallar();
            Estado estado = filas.get(marcaId);
            if (estado == null || estado.baja) {
                return false;
            }
            estado.habilitada = true;
            estado.logo = logoRuta;
            return true;
        }

        @Override
        public boolean deshabilitar(int marcaId) throws SQLException {
            quizasFallar();
            Estado estado = filas.get(marcaId);
            if (estado == null || estado.baja) {
                return false;
            }
            estado.habilitada = false;
            return true;
        }

        @Override
        public boolean cambiarLogo(int marcaId, String logoRuta) throws SQLException {
            quizasFallar();
            Estado estado = filas.get(marcaId);
            if (estado == null || estado.baja || !estado.habilitada) {
                return false;
            }
            estado.logo = logoRuta;
            return true;
        }

        @Override
        public List<Marca> listarMarcas() {
            List<Marca> lista = new ArrayList<>();
            filas.forEach((id, estado) -> lista.add(new Marca(id, null, estado.nombre, List.of("AUTOMOVIL"),
                    estado.habilitada, estado.baja, estado.logo)));
            return lista;
        }

        @Override
        public List<TipoVehiculo> listarTiposVehiculo() {
            return List.of();
        }

        @Override
        public List<Modelo> listarModelos() {
            return List.of();
        }
    }

    // --- Helpers ---

    private void iniciar() throws Exception {
        ServicioAutenticacion servicio = servicio();
        servidor = new ServidorWeb(0, frontend, servicio, () -> new ResumenPanel(0, 0, 0, 0, 0, 0), marcas);
        servidor.configurarMarcas(marcas);
        servidor.agregarFiltroAdmin(new FiltroSesion(servicio));
        servidor.iniciar();
    }

    private long archivosGuardados() throws Exception {
        Path carpeta = frontend.resolve("img/marcas");
        if (!Files.isDirectory(carpeta)) {
            return 0;
        }
        try (Stream<Path> archivos = Files.list(carpeta)) {
            return archivos.count();
        }
    }

    private static ServicioAutenticacion servicio() {
        CredencialEmpleado admin = new CredencialEmpleado(1, "admin", HASH);
        RepositorioCredenciales credenciales =
                usuario -> "admin".equals(usuario) ? Optional.of(admin) : Optional.empty();
        return new ServicioAutenticacion(credenciales, new AlmacenSesiones(Clock.systemUTC()));
    }

    private String sesion() throws Exception {
        HttpResponse<String> respuesta = formulario("/api/admin/login", "usuario=admin&contrasena=" + CLAVE, null);
        Matcher coincidencia = COOKIE_SESION.matcher(respuesta.headers().firstValue("Set-Cookie").orElse(""));
        assertTrue(coincidencia.matches(), "no session cookie");
        return coincidencia.group(1);
    }

    private HttpResponse<String> subir(String ruta, byte[] datos, String tipo, String token) throws Exception {
        return enviar(solicitud(ruta, token).header("Content-Type", tipo)
                .POST(HttpRequest.BodyPublishers.ofByteArray(datos)).build());
    }

    private HttpResponse<String> formulario(String ruta, String cuerpo, String token) throws Exception {
        return enviar(solicitud(ruta, token).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo)).build());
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
}
