package com.ada.servidor;

import com.ada.autenticacion.AlmacenSesiones;
import com.ada.autenticacion.HashContrasena;
import com.ada.autenticacion.ServicioAutenticacion;
import com.ada.dominio.DatoInvalidoException;
import com.ada.empleados.CredencialEmpleado;
import com.ada.empleados.Empleado;
import com.ada.empleados.FuncionEmpleado;
import com.ada.empleados.RepositorioCredenciales;
import com.ada.empleados.RepositorioEmpleados;
import com.ada.empleados.ServicioEmpleados;
import com.ada.panel.ResumenPanel;
import com.ada.persistencia.PersistenciaException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.URLEncoder;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Employee endpoints of the /admin (AbmEmpleadosAdmin) through the real server and the real
 * {@link ServicioEmpleados} over an in-memory employee table, plus the Vendedores,
 * Administrativos and Empleados pages and their script.
 */
class AbmEmpleadosAdminTest {

    private static final String CLAVE = "clave-secreta-1";
    private static final String HASH = HashContrasena.generar(CLAVE.toCharArray());
    private static final Pattern COOKIE_SESION = Pattern.compile(
            "ADA_SESION=([A-Za-z0-9_-]{43}); Path=/; HttpOnly; SameSite=Strict");

    private ServidorWeb servidor;
    private final HttpClient cliente = HttpClient.newHttpClient();
    private final Tabla tabla = new Tabla();

    @AfterEach
    void detener() {
        if (servidor != null) {
            servidor.detener();
        }
    }

    // --- List and detail ---

    @Test
    void listaFiltraPorFuncionYNuncaMandaIdNiHash() throws Exception {
        cargarAdminConectadoYUnVendedor();
        iniciar();
        String token = sesion();
        HttpResponse<String> vendedores = get("/api/admin/empleados?funcion=VENTA", token);
        assertEquals(200, vendedores.statusCode());
        assertEquals("[{\"legajo\":\"V-1\",\"nombre\":\"Ana\",\"apellido\":\"Pérez\",\"funcion\":\"Vendedor\","
                + "\"funcionCodigo\":\"VENTA\",\"nombreUsuario\":null,\"habilitado\":true,\"estado\":\"Habilitado\"}]",
                vendedores.body());
        String admins = get("/api/admin/empleados?funcion=ADMINISTRATIVA", token).body();
        assertTrue(admins.contains("\"legajo\":\"A-1\"") && !admins.contains("V-1"), admins);
        String todos = get("/api/admin/empleados", token).body();
        assertTrue(todos.contains("\"legajo\":\"A-1\"") && todos.contains("\"legajo\":\"V-1\""), todos);
        for (String cuerpo : new String[] {vendedores.body(), admins, todos}) {
            assertFalse(cuerpo.contains("\"id\""), cuerpo);
            assertFalse(cuerpo.toLowerCase().contains("hash"), cuerpo);
            assertFalse(cuerpo.contains("pbkdf2"), cuerpo);
        }
        assertEquals(400, get("/api/admin/empleados?funcion=GERENTE", token).statusCode());
    }

    @Test
    void detallePorLegajoDevuelveElEmpleadoO404() throws Exception {
        cargarAdminConectadoYUnVendedor();
        iniciar();
        String token = sesion();
        HttpResponse<String> respuesta = get("/api/admin/empleados/detalle?legajo=A-1", token);
        assertEquals(200, respuesta.statusCode());
        assertEquals("{\"legajo\":\"A-1\",\"nombre\":\"Admin\",\"apellido\":\"Principal\",\"funcion\":\"Administrador\","
                + "\"funcionCodigo\":\"ADMINISTRATIVA\",\"nombreUsuario\":\"admin\",\"habilitado\":true,"
                + "\"estado\":\"Habilitado\"}", respuesta.body());
        HttpResponse<String> inexistente = get("/api/admin/empleados/detalle?legajo=X-9", token);
        assertEquals(404, inexistente.statusCode());
        assertEquals("{\"error\":\"No existe un empleado con legajo X-9.\"}", inexistente.body());
    }

    // --- Alta ---

    @Test
    void altaDeVendedorDevuelve201YLoGuardaSinCredenciales() throws Exception {
        cargarAdminConectadoYUnVendedor();
        iniciar();
        HttpResponse<String> respuesta = post("/api/admin/empleados/alta",
                campos("legajo", "V-2", "nombre", "Juan", "apellido", "Díaz", "funcion", "VENTA"), sesion());
        assertEquals(201, respuesta.statusCode(), respuesta.body());
        assertEquals("{\"ok\":true,\"legajo\":\"V-2\"}", respuesta.body());
        assertEquals(new Empleado("V-2", "Juan", "Díaz", FuncionEmpleado.VENTA, null, false), tabla.filas.get("V-2"));
        assertEquals(null, tabla.hashes.get("V-2"));
    }

    @Test
    void altaDeAdministradorGuardaElHashYElNuevoPuedeVerificarSuClave() throws Exception {
        cargarAdminConectadoYUnVendedor();
        iniciar();
        HttpResponse<String> respuesta = post("/api/admin/empleados/alta", campos("legajo", "A-2", "nombre", "Luis",
                "apellido", "Gómez", "funcion", "ADMINISTRATIVA", "nombreUsuario", "lgomez",
                "contrasena", "otra-clave-1", "confirmacion", "otra-clave-1"), sesion());
        assertEquals(201, respuesta.statusCode(), respuesta.body());
        assertTrue(HashContrasena.verificar("otra-clave-1".toCharArray(), tabla.hashes.get("A-2")));
    }

    @Test
    void altaConDatoInvalidoORepetidoDevuelve400ConElCampoYNoGuarda() throws Exception {
        cargarAdminConectadoYUnVendedor();
        iniciar();
        String token = sesion();
        HttpResponse<String> repetido = post("/api/admin/empleados/alta",
                campos("legajo", "V-1", "nombre", "Otra", "apellido", "Persona", "funcion", "VENTA"), token);
        assertEquals(400, repetido.statusCode());
        assertEquals("{\"error\":\"Ya existe un empleado con ese legajo.\",\"campo\":\"legajo\"}", repetido.body());
        HttpResponse<String> sinFuncion = post("/api/admin/empleados/alta",
                campos("legajo", "V-3", "nombre", "Juan", "apellido", "Díaz", "funcion", ""), token);
        assertTrue(sinFuncion.body().contains("\"campo\":\"funcion\""), sinFuncion.body());
        HttpResponse<String> claveCorta = post("/api/admin/empleados/alta", campos("legajo", "A-3", "nombre", "Luis",
                "apellido", "Gómez", "funcion", "ADMINISTRATIVA", "nombreUsuario", "lg", "contrasena", "corta",
                "confirmacion", "corta"), token);
        assertEquals(400, claveCorta.statusCode());
        assertTrue(claveCorta.body().contains("\"campo\":\"contrasena\""), claveCorta.body());
        assertEquals(2, tabla.filas.size());
    }

    @Test
    void sinSesionDevuelve401YNoGuarda() throws Exception {
        iniciar();
        assertEquals(401, get("/api/admin/empleados", null).statusCode());
        assertEquals(401, post("/api/admin/empleados/alta",
                campos("legajo", "V-2", "nombre", "Juan", "apellido", "Díaz", "funcion", "VENTA"), null).statusCode());
        assertTrue(tabla.filas.isEmpty());
    }

    @Test
    void metodoEquivocadoDevuelve405YCuerpoQueNoEsFormularioDevuelve415() throws Exception {
        cargarAdminConectadoYUnVendedor();
        iniciar();
        String token = sesion();
        HttpResponse<String> respuesta = get("/api/admin/empleados/alta", token);
        assertEquals(405, respuesta.statusCode());
        assertEquals("POST", respuesta.headers().firstValue("Allow").orElse(""));
        assertEquals(405, enviar(solicitud("/api/admin/empleados", token)
                .POST(HttpRequest.BodyPublishers.noBody()).build()).statusCode());
        assertEquals(415, enviar(solicitud("/api/admin/empleados/alta", token).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{}")).build()).statusCode());
    }

    // --- Edición ---

    @Test
    void editarDeshabilitaYHabilitaPorLegajoYSigueListado() throws Exception {
        cargarAdminConectadoYUnVendedor();
        iniciar();
        String token = sesion();
        Map<String, String> cambios = campos("legajo", "V-1", "nombre", "Ana", "apellido", "Pérez", "funcion", "VENTA",
                "habilitado", "false");
        HttpResponse<String> respuesta = post("/api/admin/empleados/editar", cambios, token);
        assertEquals(200, respuesta.statusCode(), respuesta.body());
        assertTrue(tabla.filas.get("V-1").baja());
        String lista = get("/api/admin/empleados?funcion=VENTA", token).body();
        assertTrue(lista.contains("\"habilitado\":false,\"estado\":\"Deshabilitado\""), lista);
        cambios.put("habilitado", "true");
        assertEquals(200, post("/api/admin/empleados/editar", cambios, token).statusCode());
        assertFalse(tabla.filas.get("V-1").baja());
    }

    @Test
    void editarUnLegajoInexistenteDevuelve404() throws Exception {
        cargarAdminConectadoYUnVendedor();
        iniciar();
        HttpResponse<String> respuesta = post("/api/admin/empleados/editar", campos("legajo", "X-9", "nombre", "A",
                "apellido", "B", "funcion", "VENTA", "habilitado", "true"), sesion());
        assertEquals(404, respuesta.statusCode());
    }

    @Test
    void elAdministradorConectadoNoPuedeDeshabilitarse() throws Exception {
        cargarAdminConectadoYUnVendedor();
        iniciar();
        HttpResponse<String> respuesta = post("/api/admin/empleados/editar", campos("legajo", "A-1", "nombre", "Admin",
                "apellido", "Principal", "funcion", "ADMINISTRATIVA", "nombreUsuario", "admin", "habilitado", "false"),
                sesion());
        assertEquals(400, respuesta.statusCode());
        assertEquals("{\"error\":\"" + ServicioEmpleados.ERROR_PROPIA_BAJA + "\",\"campo\":\"habilitado\"}",
                respuesta.body());
        assertFalse(tabla.filas.get("A-1").baja());
    }

    @Test
    void habilitadoInvalidoDevuelve400() throws Exception {
        cargarAdminConectadoYUnVendedor();
        iniciar();
        HttpResponse<String> respuesta = post("/api/admin/empleados/editar", campos("legajo", "V-1", "nombre", "Ana",
                "apellido", "Pérez", "funcion", "VENTA", "habilitado", "quizas"), sesion());
        assertEquals(400, respuesta.statusCode());
        assertTrue(respuesta.body().contains("\"campo\":\"habilitado\""), respuesta.body());
    }

    @Test
    void errorDeBaseDevuelve500OkFalse() throws Exception {
        cargarAdminConectadoYUnVendedor();
        iniciar();
        String token = sesion();
        tabla.fallar = true;
        HttpResponse<String> respuesta = get("/api/admin/empleados", token);
        assertEquals(500, respuesta.statusCode());
        assertEquals("{\"ok\":false}", respuesta.body());
    }

    @Test
    void servidorSinEmpleadosConfiguradosDevuelve404() throws Exception {
        ServicioAutenticacion autenticacion = servicio();
        servidor = new ServidorWeb(0, ServidorWeb.FRONTEND_POR_DEFECTO, autenticacion,
                () -> new ResumenPanel(0, 0, 0, 0, 0, 0));
        servidor.agregarFiltroAdmin(new FiltroSesion(autenticacion));
        servidor.iniciar();
        assertEquals(404, get("/api/admin/empleados", sesion()).statusCode());
    }

    // --- Pages and script ---

    @Test
    void lasTresPaginasTienenAgregarTablaYColumnaAccionConSuFuncion() throws Exception {
        iniciar();
        String token = sesion();
        Map<String, String> paginas = new LinkedHashMap<>();
        paginas.put("vendedores", "VENTA");
        paginas.put("administrativos", "ADMINISTRATIVA");
        paginas.put("empleados", "");
        for (Map.Entry<String, String> pagina : paginas.entrySet()) {
            HttpResponse<String> respuesta = get("/admin/" + pagina.getKey(), token);
            String html = respuesta.body();
            String nombre = pagina.getKey();
            assertEquals(200, respuesta.statusCode(), nombre);
            assertFalse(html.contains("Próximamente"), nombre);
            assertTrue(html.contains("<button type=\"button\" id=\"empleado-agregar\" class=\"btn btn-success fw-semibold\">"
                    + "+ AGREGAR</button>"), nombre);
            assertTrue(html.contains("data-funcion=\"" + pagina.getValue() + "\""), nombre);
            assertTrue(html.contains(">Legajo</th>"), nombre);
            assertTrue(html.contains(">Estado</th>"), nombre);
            assertTrue(html.contains(">Acción</th>"), nombre);
            assertTrue(html.contains("/js/empleados-admin.js"), nombre);
        }
        assertTrue(get("/admin/empleados", token).body().contains(">Función</th>"));
        assertTrue(get("/admin/administrativos", token).body().contains(">Usuario</th>"));
    }

    @Test
    void scriptTieneLosModalesHabilitarYNoEliminarYElMenuLaEntradaEmpleados() throws Exception {
        iniciar();
        String script = get("/js/empleados-admin.js", null).body();
        for (String texto : new String[] {"CANCELAR", "ACEPTAR", "Visualizar", "Editar", "Habilitado", "Deshabilitado",
                "bootstrap.Modal", "boton.setAttribute(\"data-bs-toggle\", \"dropdown\")",
                "elemento(\"form\", \"d-flex flex-column flex-grow-1 overflow-hidden\")"}) {
            assertTrue(script.contains(texto), texto);
        }
        assertFalse(script.contains("Eliminar"));
        assertFalse(script.contains("fetch("), "every API call lives in api.js");
        String api = get("/js/api.js", null).body();
        for (String ruta : new String[] {"/api/admin/empleados", "/api/admin/empleados/detalle",
                "/api/admin/empleados/alta", "/api/admin/empleados/editar"}) {
            assertTrue(api.contains(ruta), ruta);
        }
        String menu = get("/js/menu-admin.js", null).body();
        assertTrue(menu.contains("{ texto: \"Empleados\", url: \"/admin/empleados\" }"), menu);
    }

    // --- Helpers ---

    /** The logged-in administrator ("admin", legajo A-1) and one seller (V-1). */
    private void cargarAdminConectadoYUnVendedor() {
        tabla.filas.put("A-1", new Empleado("A-1", "Admin", "Principal", FuncionEmpleado.ADMINISTRATIVA, "admin", false));
        tabla.hashes.put("A-1", HASH);
        tabla.filas.put("V-1", new Empleado("V-1", "Ana", "Pérez", FuncionEmpleado.VENTA, null, false));
    }

    private static Map<String, String> campos(String... pares) {
        Map<String, String> campos = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) {
            campos.put(pares[i], pares[i + 1]);
        }
        return campos;
    }

    /** The empleado table in memory, with its unique legajo, and able to fail like the database. */
    private static final class Tabla implements RepositorioEmpleados {
        final Map<String, Empleado> filas = new LinkedHashMap<>();
        final Map<String, String> hashes = new LinkedHashMap<>();
        volatile boolean fallar;

        @Override
        public List<Empleado> listar(FuncionEmpleado funcion) {
            if (fallar) {
                throw new PersistenciaException("caida", new SQLException("caida"));
            }
            List<Empleado> lista = new ArrayList<>();
            for (Empleado empleado : filas.values()) {
                if (funcion == null || empleado.funcion() == funcion) {
                    lista.add(empleado);
                }
            }
            return lista;
        }

        @Override
        public Optional<Empleado> buscarPorLegajo(String legajo) {
            return Optional.ofNullable(filas.get(legajo));
        }

        @Override
        public void insertar(Empleado empleado, String hashContrasena) throws DatoInvalidoException {
            if (filas.containsKey(empleado.legajo())) {
                throw new DatoInvalidoException("legajo", "Ya existe un empleado con ese legajo.");
            }
            filas.put(empleado.legajo(), empleado);
            hashes.put(empleado.legajo(), hashContrasena);
        }

        @Override
        public boolean actualizar(Empleado empleado, String hashContrasena) {
            if (!filas.containsKey(empleado.legajo())) {
                return false;
            }
            filas.put(empleado.legajo(), empleado);
            if (empleado.funcion() == FuncionEmpleado.VENTA) {
                hashes.put(empleado.legajo(), null);
            } else if (hashContrasena != null) {
                hashes.put(empleado.legajo(), hashContrasena);
            }
            return true;
        }
    }

    private void iniciar() throws Exception {
        ServicioAutenticacion servicio = servicio();
        servidor = new ServidorWeb(0, ServidorWeb.FRONTEND_POR_DEFECTO, servicio,
                () -> new ResumenPanel(0, 0, 0, 0, 0, 0));
        servidor.configurarEmpleados(new ServicioEmpleados(tabla));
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

    private HttpResponse<String> post(String ruta, Map<String, String> campos, String token) throws Exception {
        String cuerpo = campos.entrySet().stream()
                .map(campo -> URLEncoder.encode(campo.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(campo.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        return enviar(solicitud(ruta, token)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo))
                .build());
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
