package com.ada.servidor;

import com.ada.autenticacion.ServicioAutenticacion;
import com.ada.catalogo.HabilitacionMarcas;
import com.ada.catalogo.Marca;
import com.ada.catalogo.Modelo;
import com.ada.catalogo.RepositorioCatalogo;
import com.ada.catalogo.TipoVehiculo;
import com.ada.dominio.Automovil;
import com.ada.dominio.Camioneta;
import com.ada.dominio.Condicion;
import com.ada.dominio.Descriptible;
import com.ada.dominio.EstadoUnidad;
import com.ada.dominio.Motocicleta;
import com.ada.dominio.Vehiculo;
import com.ada.empleados.ServicioEmpleados;
import com.ada.panel.RepositorioPanel;
import com.ada.panel.ResumenPanel;
import com.ada.persistencia.PersistenciaException;
import com.ada.persistencia.RepositorioImagenesUnidad;
import com.ada.servicio.ServicioStock;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Admin API ({@code /api/admin/**}). Session endpoints (Issue #3):
 * <ul>
 *   <li>{@code POST /api/admin/login} — form fields {@code usuario} and {@code contrasena};
 *       200 {@code {"ok":true}} plus the session cookie, or 401 {@code {"ok":false}}
 *       for a wrong user or password alike.</li>
 *   <li>{@code POST /api/admin/logout} — closes the session (if any) and deletes the cookie.</li>
 *   <li>{@code GET /api/admin/sesion} — {@code {"usuario":"..."}} of the current session, or 401.</li>
 *   <li>{@code GET /api/admin/dashboard} — dashboard counts as JSON (only when a
 *       {@link RepositorioPanel} is given); 500 {@code {"ok":false}} on a database error.
 *       The session filter guards it like every other {@code /api/admin} path.</li>
 *   <li>Catalog lists, only when a {@link RepositorioCatalogo} is given; each one answers
 *       a JSON array, or 500 {@code {"ok":false}} on a database error:
 *     <ul>
 *       <li>{@code GET /api/admin/marcas} — brands with their vehicle types and logo path
 *           ({@code logoRuta}, or null), ordered by name.</li>
 *       <li>{@code GET /api/admin/tipos-vehiculo} — vehicle types with brand and model counts.</li>
 *       <li>{@code GET /api/admin/modelos} — models with their brand and type.</li>
 *     </ul></li>
 *   <li>{@code POST /api/admin/consola} — opens the TFI console menu in a terminal window of
 *       the server PC (T6, S8), only when a {@link LanzadorConsola} is given: 200
 *       {@code {"ok":true}}, 403 when the remote address is not loopback, 501 when the OS is
 *       not supported and 500 when the launch fails, each with an {@code error} message.</li>
 *   <li>{@code GET /api/admin/vehiculos?tipo=AUTOMOVIL|CAMIONETA|MOTOCICLETA} — read-only list
 *       of the active vehicles of that type (S11), only when a {@link ServicioStock} is given:
 *       a JSON array with the fields of every vehicle plus those of its type, enums as their
 *       descriptions and never the internal id; 400 with an {@code error} message when the type
 *       is missing or invalid, 500 {@code {"ok":false}} on a database error.</li>
 *   <li>{@code /api/admin/vehiculos/opciones|modelos|detalle|alta|editar} — alta, edición and
 *       visualización of a vehicle by its serial number, see
 *       {@link AbmVehiculosAdmin}; only when a {@link ServicioStock} is given.</li>
 *   <li>{@code POST /api/admin/marcas/habilitar|logo|deshabilitar} — enables a brand with its
 *       logo, changes its logo or disables it (S3, S4), see {@link AbmMarcasAdmin}; only when a
 *       {@link HabilitacionMarcas} and an {@link AlmacenImagenes} are given.</li>
 *   <li>{@code POST /api/admin/vehiculos/imagen?numeroSerie=} — web image of a vehicle (S7), see
 *       {@link AbmVehiculosAdmin}; only when a {@link RepositorioImagenesUnidad} is given too.</li>
 *   <li>{@code /api/admin/empleados[/detalle|alta|editar]} — list, alta, edición and
 *       visualización of employees by legajo, see {@link AbmEmpleadosAdmin}; only when a
 *       {@link ServicioEmpleados} is given.</li>
 *   <li>{@code GET /api/admin/condiciones} — read-only list of the unit conditions (S12), only
 *       when a {@link ServicioStock} is given: a JSON array with codigo, descripcion,
 *       reglaKilometraje and the number of active vehicles of each one; 500
 *       {@code {"ok":false}} on a database error.</li>
 *   <li>{@code GET /api/admin/estados} — read-only list of the unit states (S13), only when a
 *       {@link ServicioStock} is given: a JSON array with codigo, descripcion and the number of
 *       active vehicles of each one; 500 {@code {"ok":false}} on a database error.</li>
 * </ul>
 * Any other path answers 404 JSON. Without a {@link ServicioAutenticacion} every path
 * answers 404. Passwords are never logged.
 */
final class ManejadorApiAdmin implements HttpHandler {

    static final String RUTA_LOGIN = "/api/admin/login";
    static final String RUTA_LOGOUT = "/api/admin/logout";
    static final String RUTA_SESION = "/api/admin/sesion";
    static final String RUTA_DASHBOARD = "/api/admin/dashboard";
    static final String RUTA_MARCAS = "/api/admin/marcas";
    static final String RUTA_TIPOS_VEHICULO = "/api/admin/tipos-vehiculo";
    static final String RUTA_MODELOS = "/api/admin/modelos";
    static final String RUTA_CONSOLA = "/api/admin/consola";
    static final String RUTA_VEHICULOS = "/api/admin/vehiculos";
    static final String RUTA_CONDICIONES = "/api/admin/condiciones";
    static final String RUTA_ESTADOS = "/api/admin/estados";

    static final String ERROR_CONSOLA_REMOTA = "El menú de consola solo se abre desde la PC del servidor.";
    static final String ERROR_CONSOLA_SISTEMA = "El menú de consola solo se abre en Windows.";
    static final String ERROR_CONSOLA_LANZAR = "No se pudo abrir el menú de consola.";
    static final String ERROR_TIPO_FALTANTE =
            "Indique el tipo de vehículo: AUTOMOVIL, CAMIONETA o MOTOCICLETA.";
    static final String ERROR_TIPO_INVALIDO =
            "Tipo de vehículo inválido. Use AUTOMOVIL, CAMIONETA o MOTOCICLETA.";

    /** Largest login body accepted, in bytes. */
    static final int CUERPO_MAXIMO = 4096;

    private static final String TIPO_FORMULARIO = "application/x-www-form-urlencoded";
    private static final String OK = "{\"ok\":true}";
    private static final String RECHAZO = "{\"ok\":false}";

    private final ServicioAutenticacion autenticacion;
    private final RepositorioPanel repositorioPanel;
    private final RepositorioCatalogo repositorioCatalogo;
    private final LanzadorConsola lanzadorConsola;
    private final Predicate<InetAddress> esDireccionLocal;
    private final ServicioStock servicioStock;
    private final AbmVehiculosAdmin abmVehiculos;
    private final AbmEmpleadosAdmin abmEmpleados;
    private final AbmMarcasAdmin abmMarcas;

    /** @param autenticacion login service, or null for no endpoints (all 404) */
    ManejadorApiAdmin(ServicioAutenticacion autenticacion) {
        this(autenticacion, null);
    }

    /**
     * @param autenticacion    login service, or null for no endpoints (all 404)
     * @param repositorioPanel dashboard counts, or null for no dashboard endpoint (404)
     */
    ManejadorApiAdmin(ServicioAutenticacion autenticacion, RepositorioPanel repositorioPanel) {
        this(autenticacion, repositorioPanel, null);
    }

    /**
     * @param autenticacion       login service, or null for no endpoints (all 404)
     * @param repositorioPanel    dashboard counts, or null for no dashboard endpoint (404)
     * @param repositorioCatalogo catalog lists, or null for no catalog endpoints (404)
     */
    ManejadorApiAdmin(ServicioAutenticacion autenticacion, RepositorioPanel repositorioPanel,
                      RepositorioCatalogo repositorioCatalogo) {
        this(autenticacion, repositorioPanel, repositorioCatalogo, null, InetAddress::isLoopbackAddress);
    }

    /**
     * @param autenticacion       login service, or null for no endpoints (all 404)
     * @param repositorioPanel    dashboard counts, or null for no dashboard endpoint (404)
     * @param repositorioCatalogo catalog lists, or null for no catalog endpoints (404)
     * @param lanzadorConsola     console menu launcher, or null for no console endpoint (404)
     * @param esDireccionLocal    accepts the remote addresses allowed to open the console
     */
    ManejadorApiAdmin(ServicioAutenticacion autenticacion, RepositorioPanel repositorioPanel,
                      RepositorioCatalogo repositorioCatalogo, LanzadorConsola lanzadorConsola,
                      Predicate<InetAddress> esDireccionLocal) {
        this(autenticacion, repositorioPanel, repositorioCatalogo, lanzadorConsola, esDireccionLocal, null);
    }

    /**
     * @param autenticacion       login service, or null for no endpoints (all 404)
     * @param repositorioPanel    dashboard counts, or null for no dashboard endpoint (404)
     * @param repositorioCatalogo catalog lists, or null for no catalog endpoints (404)
     * @param lanzadorConsola     console menu launcher, or null for no console endpoint (404)
     * @param esDireccionLocal    accepts the remote addresses allowed to open the console
     * @param servicioStock       stock business layer, or null for no vehicle endpoint (404)
     */
    ManejadorApiAdmin(ServicioAutenticacion autenticacion, RepositorioPanel repositorioPanel,
                      RepositorioCatalogo repositorioCatalogo, LanzadorConsola lanzadorConsola,
                      Predicate<InetAddress> esDireccionLocal, ServicioStock servicioStock) {
        this(autenticacion, repositorioPanel, repositorioCatalogo, lanzadorConsola, esDireccionLocal, servicioStock,
                null);
    }

    /**
     * @param autenticacion       login service, or null for no endpoints (all 404)
     * @param repositorioPanel    dashboard counts, or null for no dashboard endpoint (404)
     * @param repositorioCatalogo catalog lists, or null for no catalog endpoints (404)
     * @param lanzadorConsola     console menu launcher, or null for no console endpoint (404)
     * @param esDireccionLocal    accepts the remote addresses allowed to open the console
     * @param servicioStock       stock business layer, or null for no vehicle endpoint (404)
     * @param servicioEmpleados   employees business layer, or null for no employee endpoint (404)
     */
    ManejadorApiAdmin(ServicioAutenticacion autenticacion, RepositorioPanel repositorioPanel,
                      RepositorioCatalogo repositorioCatalogo, LanzadorConsola lanzadorConsola,
                      Predicate<InetAddress> esDireccionLocal, ServicioStock servicioStock,
                      ServicioEmpleados servicioEmpleados) {
        this(autenticacion, repositorioPanel, repositorioCatalogo, lanzadorConsola, esDireccionLocal, servicioStock,
                servicioEmpleados, null, null, null);
    }

    /**
     * @param autenticacion       login service, or null for no endpoints (all 404)
     * @param repositorioPanel    dashboard counts, or null for no dashboard endpoint (404)
     * @param repositorioCatalogo catalog lists, or null for no catalog endpoints (404)
     * @param lanzadorConsola     console menu launcher, or null for no console endpoint (404)
     * @param esDireccionLocal    accepts the remote addresses allowed to open the console
     * @param servicioStock       stock business layer, or null for no vehicle endpoint (404)
     * @param servicioEmpleados   employees business layer, or null for no employee endpoint (404)
     * @param habilitacionMarcas  brand enabling, or null for no brand change endpoint (404)
     * @param imagenesUnidad      vehicle web images, or null for no vehicle image endpoint (404)
     * @param almacenImagenes     where uploaded images are written, or null for no upload endpoint (404)
     */
    ManejadorApiAdmin(ServicioAutenticacion autenticacion, RepositorioPanel repositorioPanel,
                      RepositorioCatalogo repositorioCatalogo, LanzadorConsola lanzadorConsola,
                      Predicate<InetAddress> esDireccionLocal, ServicioStock servicioStock,
                      ServicioEmpleados servicioEmpleados, HabilitacionMarcas habilitacionMarcas,
                      RepositorioImagenesUnidad imagenesUnidad, AlmacenImagenes almacenImagenes) {
        this.abmMarcas = habilitacionMarcas == null || almacenImagenes == null ? null
                : new AbmMarcasAdmin(habilitacionMarcas, almacenImagenes);
        this.abmEmpleados = servicioEmpleados == null ? null : new AbmEmpleadosAdmin(servicioEmpleados);
        this.autenticacion = autenticacion;
        this.repositorioPanel = repositorioPanel;
        this.repositorioCatalogo = repositorioCatalogo;
        this.lanzadorConsola = lanzadorConsola;
        this.esDireccionLocal = esDireccionLocal;
        this.servicioStock = servicioStock;
        this.abmVehiculos = servicioStock == null ? null : new AbmVehiculosAdmin(servicioStock,
                almacenImagenes == null ? null : imagenesUnidad, almacenImagenes);
    }

    @Override
    public void handle(HttpExchange intercambio) throws IOException {
        try (intercambio) {
            intercambio.getResponseHeaders().set("Cache-Control", "no-store");
            String ruta = intercambio.getRequestURI().getPath();
            if (autenticacion == null) {
                noEncontrado(intercambio);
            } else if (RUTA_LOGIN.equals(ruta)) {
                iniciarSesion(intercambio);
            } else if (RUTA_LOGOUT.equals(ruta)) {
                cerrarSesion(intercambio);
            } else if (RUTA_SESION.equals(ruta)) {
                consultarSesion(intercambio);
            } else if (RUTA_DASHBOARD.equals(ruta) && repositorioPanel != null) {
                consultarDashboard(intercambio);
            } else if (RUTA_MARCAS.equals(ruta) && repositorioCatalogo != null) {
                consultarLista(intercambio, "brands", () -> jsonMarcas(repositorioCatalogo.listarMarcas()));
            } else if (RUTA_TIPOS_VEHICULO.equals(ruta) && repositorioCatalogo != null) {
                consultarLista(intercambio, "vehicle types",
                        () -> jsonTipos(repositorioCatalogo.listarTiposVehiculo()));
            } else if (RUTA_MODELOS.equals(ruta) && repositorioCatalogo != null) {
                consultarLista(intercambio, "models", () -> jsonModelos(repositorioCatalogo.listarModelos()));
            } else if (RUTA_CONSOLA.equals(ruta) && lanzadorConsola != null) {
                abrirConsola(intercambio);
            } else if (abmMarcas != null && abmMarcas.atender(ruta, intercambio)) {
                return;
            } else if (abmVehiculos != null && abmVehiculos.atender(ruta, intercambio)) {
                return;
            } else if (abmEmpleados != null && abmEmpleados.atender(ruta, intercambio)) {
                return;
            } else if (RUTA_VEHICULOS.equals(ruta) && servicioStock != null) {
                consultarVehiculos(intercambio);
            } else if (RUTA_CONDICIONES.equals(ruta) && servicioStock != null) {
                consultarCondiciones(intercambio);
            } else if (RUTA_ESTADOS.equals(ruta) && servicioStock != null) {
                consultarEstados(intercambio);
            } else {
                noEncontrado(intercambio);
            }
        }
    }

    private void iniciarSesion(HttpExchange intercambio) throws IOException {
        if (!soloMetodo(intercambio, "POST")) {
            return;
        }
        if (!esFormulario(intercambio.getRequestHeaders().getFirst("Content-Type"))) {
            Respuestas.enviarJson(intercambio, 415, RECHAZO);
            return;
        }
        byte[] cuerpo;
        try (InputStream entrada = intercambio.getRequestBody()) {
            cuerpo = entrada.readNBytes(CUERPO_MAXIMO + 1);
        }
        if (cuerpo.length > CUERPO_MAXIMO) {
            Respuestas.enviarJson(intercambio, 413, RECHAZO);
            return;
        }
        Map<String, String> campos = leerFormulario(new String(cuerpo, StandardCharsets.UTF_8));
        String usuario = campos == null ? null : campos.get("usuario");
        String contrasena = campos == null ? null : campos.get("contrasena");
        if (usuario == null || usuario.isEmpty() || contrasena == null || contrasena.isEmpty()) {
            Respuestas.enviarJson(intercambio, 400, RECHAZO);
            return;
        }
        char[] clave = contrasena.toCharArray();
        Optional<String> token;
        try {
            token = autenticacion.iniciarSesion(usuario, clave);
        } catch (SQLException e) {
            // Never log the request: it carries the password.
            System.err.println("Admin login: database error (SQLState " + e.getSQLState() + ")");
            Respuestas.enviarJson(intercambio, 500, RECHAZO);
            return;
        } catch (IllegalStateException e) {
            System.err.println("Admin login: " + e.getMessage());
            Respuestas.enviarJson(intercambio, 500, RECHAZO);
            return;
        } finally {
            Arrays.fill(clave, '\0');
        }
        if (token.isEmpty()) {
            Respuestas.enviarJson(intercambio, 401, RECHAZO);
            return;
        }
        // A fresh token on every login: a session id planted before login is discarded.
        CookieSesion.leer(intercambio).ifPresent(autenticacion::cerrarSesion);
        CookieSesion.escribir(intercambio, token.get());
        Respuestas.enviarJson(intercambio, 200, OK);
    }

    private void cerrarSesion(HttpExchange intercambio) throws IOException {
        if (!soloMetodo(intercambio, "POST")) {
            return;
        }
        CookieSesion.leer(intercambio).ifPresent(autenticacion::cerrarSesion);
        CookieSesion.borrar(intercambio);
        Respuestas.enviarJson(intercambio, 200, OK);
    }

    private void consultarSesion(HttpExchange intercambio) throws IOException {
        if (!soloMetodo(intercambio, "GET")) {
            return;
        }
        // Checked here too, not only in the filter, so this endpoint never trusts its wiring.
        Optional<String> usuario = CookieSesion.leer(intercambio).flatMap(autenticacion::usuarioDeSesion);
        if (usuario.isEmpty()) {
            Respuestas.noAutorizado(intercambio);
            return;
        }
        Respuestas.enviarJson(intercambio, 200, "{\"usuario\":" + Respuestas.textoJson(usuario.get()) + "}");
    }

    private void consultarDashboard(HttpExchange intercambio) throws IOException {
        if (!soloMetodo(intercambio, "GET")) {
            return;
        }
        ResumenPanel resumen;
        try {
            resumen = repositorioPanel.obtenerResumen();
        } catch (SQLException e) {
            System.err.println("Admin dashboard: database error (SQLState " + e.getSQLState() + ")");
            Respuestas.enviarJson(intercambio, 500, RECHAZO);
            return;
        } catch (IllegalStateException e) {
            System.err.println("Admin dashboard: " + e.getMessage());
            Respuestas.enviarJson(intercambio, 500, RECHAZO);
            return;
        }
        Respuestas.enviarJson(intercambio, 200, "{\"unidadesDisponibles\":" + resumen.unidadesDisponibles()
                + ",\"unidadesReservadas\":" + resumen.unidadesReservadas()
                + ",\"unidadesVendidas\":" + resumen.unidadesVendidas()
                + ",\"ventasConfirmadas\":" + resumen.ventasConfirmadas()
                + ",\"clientes\":" + resumen.clientes()
                + ",\"empleados\":" + resumen.empleados() + "}");
    }

    /**
     * Opens the console menu. The session was already checked by the admin filter; the
     * launcher only runs for loopback requests on a supported OS and receives no request data.
     */
    private void abrirConsola(HttpExchange intercambio) throws IOException {
        if (!soloMetodo(intercambio, "POST")) {
            return;
        }
        InetSocketAddress remota = intercambio.getRemoteAddress();
        if (remota == null || remota.getAddress() == null || !esDireccionLocal.test(remota.getAddress())) {
            enviarError(intercambio, 403, ERROR_CONSOLA_REMOTA);
            return;
        }
        if (!lanzadorConsola.esSistemaSoportado()) {
            enviarError(intercambio, 501, ERROR_CONSOLA_SISTEMA);
            return;
        }
        try {
            lanzadorConsola.abrir();
        } catch (IOException | RuntimeException e) {
            System.err.println("Admin console menu: could not start the terminal: " + e.getMessage());
            enviarError(intercambio, 500, ERROR_CONSOLA_LANZAR);
            return;
        }
        Respuestas.enviarJson(intercambio, 200, OK);
    }

    /**
     * Lists the active vehicles of the type in the {@code tipo} query parameter through the
     * same business layer as the console menu (S11). The session was already checked by the
     * admin filter.
     */
    private void consultarVehiculos(HttpExchange intercambio) throws IOException {
        if (!soloMetodo(intercambio, "GET")) {
            return;
        }
        String consulta = intercambio.getRequestURI().getRawQuery();
        Map<String, String> parametros = leerFormulario(consulta == null ? "" : consulta);
        if (parametros == null) {
            enviarError(intercambio, 400, ERROR_TIPO_INVALIDO);
            return;
        }
        String valor = parametros.get("tipo");
        if (valor == null || valor.isEmpty()) {
            enviarError(intercambio, 400, ERROR_TIPO_FALTANTE);
            return;
        }
        Optional<com.ada.dominio.TipoVehiculo> tipo = Arrays.stream(com.ada.dominio.TipoVehiculo.values())
                .filter(candidato -> candidato.name().equals(valor))
                .findFirst();
        if (tipo.isEmpty()) {
            enviarError(intercambio, 400, ERROR_TIPO_INVALIDO);
            return;
        }
        String json;
        try {
            json = jsonVehiculos(servicioStock.listarPorTipo(tipo.get()));
        } catch (PersistenciaException | IllegalStateException e) {
            System.err.println("Admin vehicles: " + e.getMessage());
            Respuestas.enviarJson(intercambio, 500, RECHAZO);
            return;
        }
        Respuestas.enviarJson(intercambio, 200, json);
    }

    /**
     * Lists the unit conditions with their mileage rule and how many active vehicles have each
     * one, through the same business layer as the console menu (S12). The session was already
     * checked by the admin filter.
     */
    private void consultarCondiciones(HttpExchange intercambio) throws IOException {
        if (!soloMetodo(intercambio, "GET")) {
            return;
        }
        String json;
        try {
            json = jsonCondiciones(servicioStock.contarPorCondicion());
        } catch (PersistenciaException | IllegalStateException e) {
            System.err.println("Admin conditions: " + e.getMessage());
            Respuestas.enviarJson(intercambio, 500, RECHAZO);
            return;
        }
        Respuestas.enviarJson(intercambio, 200, json);
    }

    /** Renders the conditions, in enum order, with their mileage rule (RN17) and vehicle count. */
    static String jsonCondiciones(Map<Condicion, Long> conteo) {
        StringBuilder json = new StringBuilder("[");
        for (Map.Entry<Condicion, Long> entrada : conteo.entrySet()) {
            Condicion condicion = entrada.getKey();
            separar(json);
            json.append("{\"codigo\":").append(Respuestas.textoJson(condicion.name()))
                    .append(",\"descripcion\":").append(Respuestas.textoJson(condicion.getDescripcion()))
                    .append(",\"reglaKilometraje\":").append(Respuestas.textoJson(reglaKilometraje(condicion)))
                    .append(",\"vehiculos\":").append(entrada.getValue()).append('}');
        }
        return json.append(']').toString();
    }

    /**
     * Lists the unit states with how many active vehicles have each one, through the same
     * business layer as the console menu (S13). The session was already checked by the admin
     * filter.
     */
    private void consultarEstados(HttpExchange intercambio) throws IOException {
        if (!soloMetodo(intercambio, "GET")) {
            return;
        }
        String json;
        try {
            json = jsonEstados(servicioStock.contarPorEstado());
        } catch (PersistenciaException | IllegalStateException e) {
            System.err.println("Admin states: " + e.getMessage());
            Respuestas.enviarJson(intercambio, 500, RECHAZO);
            return;
        }
        Respuestas.enviarJson(intercambio, 200, json);
    }

    /** Renders the states, in enum order, with their vehicle count. */
    static String jsonEstados(Map<EstadoUnidad, Long> conteo) {
        StringBuilder json = new StringBuilder("[");
        for (Map.Entry<EstadoUnidad, Long> entrada : conteo.entrySet()) {
            EstadoUnidad estado = entrada.getKey();
            separar(json);
            json.append("{\"codigo\":").append(Respuestas.textoJson(estado.name()))
                    .append(",\"descripcion\":").append(Respuestas.textoJson(estado.getDescripcion()))
                    .append(",\"vehiculos\":").append(entrada.getValue()).append('}');
        }
        return json.append(']').toString();
    }

    /** Mileage rule of the condition (RN17): new units have 0 km, used units more. */
    private static String reglaKilometraje(Condicion condicion) {
        return switch (condicion) {
            case NUEVA -> "0 km";
            case USADA -> "Más de 0 km";
        };
    }

    /**
     * Renders vehicles as a JSON array: the common fields plus the ones of each type, enums as
     * their descriptions (e.g. "Sedán", "4x4"). The internal id is never included (S10, S11).
     */
    static String jsonVehiculos(List<Vehiculo> vehiculos) {
        StringBuilder json = new StringBuilder("[");
        for (Vehiculo vehiculo : vehiculos) {
            separar(json);
            json.append("{\"numeroSerie\":").append(textoONulo(vehiculo.getNumeroSerie()))
                    .append(",\"marca\":").append(textoONulo(vehiculo.getMarca()))
                    .append(",\"modelo\":").append(textoONulo(vehiculo.getModelo()))
                    .append(",\"anio\":").append(vehiculo.getAnio())
                    .append(",\"color\":").append(textoONulo(vehiculo.getColor()))
                    .append(",\"condicion\":").append(descripcion(vehiculo.getCondicion()))
                    .append(",\"kilometraje\":").append(vehiculo.getKilometraje())
                    .append(",\"precio\":")
                    .append(vehiculo.getPrecio() == null ? "null" : vehiculo.getPrecio().toPlainString())
                    .append(",\"estado\":").append(descripcion(vehiculo.getEstado()))
                    .append(",\"transmision\":").append(descripcion(vehiculo.getTransmision()));
            if (vehiculo instanceof Automovil auto) {
                json.append(",\"carroceria\":").append(descripcion(auto.getCarroceria()));
            } else if (vehiculo instanceof Camioneta camioneta) {
                json.append(",\"cabina\":").append(descripcion(camioneta.getCabina()))
                        .append(",\"traccion\":").append(descripcion(camioneta.getTraccion()));
            } else if (vehiculo instanceof Motocicleta moto) {
                json.append(",\"estilo\":").append(descripcion(moto.getEstilo()))
                        .append(",\"cilindrada\":").append(moto.getCilindrada());
            }
            json.append('}');
        }
        return json.append(']').toString();
    }

    /** JSON string of the text, or {@code null}. */
    private static String textoONulo(String texto) {
        return texto == null ? "null" : Respuestas.textoJson(texto);
    }

    /** JSON string of the enum description, or {@code null}. */
    private static String descripcion(Descriptible valor) {
        return valor == null ? "null" : Respuestas.textoJson(valor.getDescripcion());
    }

    private static void enviarError(HttpExchange intercambio, int codigo, String mensaje) throws IOException {
        Respuestas.enviarJson(intercambio, codigo, "{\"error\":" + Respuestas.textoJson(mensaje) + "}");
    }

    /** Reads one catalog list already rendered as JSON. */
    @FunctionalInterface
    private interface ConsultaJson {
        String ejecutar() throws SQLException;
    }

    private void consultarLista(HttpExchange intercambio, String descripcion, ConsultaJson consulta)
            throws IOException {
        if (!soloMetodo(intercambio, "GET")) {
            return;
        }
        String json;
        try {
            json = consulta.ejecutar();
        } catch (SQLException e) {
            System.err.println("Admin " + descripcion + ": database error (SQLState " + e.getSQLState() + ")");
            Respuestas.enviarJson(intercambio, 500, RECHAZO);
            return;
        } catch (IllegalStateException e) {
            System.err.println("Admin " + descripcion + ": " + e.getMessage());
            Respuestas.enviarJson(intercambio, 500, RECHAZO);
            return;
        }
        Respuestas.enviarJson(intercambio, 200, json);
    }

    static String jsonMarcas(List<Marca> marcas) {
        StringBuilder json = new StringBuilder("[");
        for (Marca marca : marcas) {
            separar(json);
            json.append("{\"id\":").append(marca.id())
                    .append(",\"makeIdVpic\":").append(marca.makeIdVpic())
                    .append(",\"nombre\":").append(Respuestas.textoJson(marca.nombre()))
                    .append(",\"tipos\":[");
            for (int i = 0; i < marca.tipos().size(); i++) {
                json.append(i == 0 ? "" : ",").append(Respuestas.textoJson(marca.tipos().get(i)));
            }
            json.append("],\"habilitada\":").append(marca.habilitada())
                    .append(",\"baja\":").append(marca.baja())
                    .append(",\"logoRuta\":").append(textoONulo(marca.logoRuta())).append('}');
        }
        return json.append(']').toString();
    }

    static String jsonTipos(List<TipoVehiculo> tipos) {
        StringBuilder json = new StringBuilder("[");
        for (TipoVehiculo tipo : tipos) {
            separar(json);
            json.append("{\"id\":").append(tipo.id())
                    .append(",\"nombre\":").append(Respuestas.textoJson(tipo.nombre()))
                    .append(",\"tipoVpic\":")
                    .append(tipo.tipoVpic() == null ? "null" : Respuestas.textoJson(tipo.tipoVpic()))
                    .append(",\"marcas\":").append(tipo.marcas())
                    .append(",\"modelos\":").append(tipo.modelos()).append('}');
        }
        return json.append(']').toString();
    }

    static String jsonModelos(List<Modelo> modelos) {
        StringBuilder json = new StringBuilder("[");
        for (Modelo modelo : modelos) {
            separar(json);
            json.append("{\"id\":").append(modelo.id())
                    .append(",\"modelIdVpic\":").append(modelo.modelIdVpic())
                    .append(",\"nombre\":").append(Respuestas.textoJson(modelo.nombre()))
                    .append(",\"marca\":").append(Respuestas.textoJson(modelo.marca()))
                    .append(",\"tipo\":").append(Respuestas.textoJson(modelo.tipo()))
                    .append(",\"baja\":").append(modelo.baja()).append('}');
        }
        return json.append(']').toString();
    }

    private static void separar(StringBuilder json) {
        if (json.length() > 1) {
            json.append(',');
        }
    }

    private static boolean soloMetodo(HttpExchange intercambio, String metodo) throws IOException {
        if (metodo.equals(intercambio.getRequestMethod())) {
            return true;
        }
        intercambio.getResponseHeaders().set("Allow", metodo);
        Respuestas.enviarJson(intercambio, 405, "{\"error\":\"metodo no permitido\"}");
        return false;
    }

    private static void noEncontrado(HttpExchange intercambio) throws IOException {
        Respuestas.enviarJson(intercambio, 404, "{\"error\":\"no encontrado\"}");
    }

    /** True for {@code application/x-www-form-urlencoded}, with or without parameters. */
    static boolean esFormulario(String tipoContenido) {
        if (tipoContenido == null) {
            return false;
        }
        int puntoYComa = tipoContenido.indexOf(';');
        String tipo = puntoYComa < 0 ? tipoContenido : tipoContenido.substring(0, puntoYComa);
        return TIPO_FORMULARIO.equals(tipo.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * Decodes a UTF-8 form body. Returns null when it is malformed (bad percent
     * encoding) or repeats a field, so ambiguous input is rejected.
     */
    static Map<String, String> leerFormulario(String cuerpo) {
        Map<String, String> campos = new HashMap<>();
        for (String par : cuerpo.split("&")) {
            if (par.isEmpty()) {
                continue;
            }
            int igual = par.indexOf('=');
            String clave = igual < 0 ? par : par.substring(0, igual);
            String valor = igual < 0 ? "" : par.substring(igual + 1);
            try {
                clave = URLDecoder.decode(clave, StandardCharsets.UTF_8);
                valor = URLDecoder.decode(valor, StandardCharsets.UTF_8);
            } catch (IllegalArgumentException e) {
                return null;
            }
            if (campos.putIfAbsent(clave, valor) != null) {
                return null;
            }
        }
        return campos;
    }
}
