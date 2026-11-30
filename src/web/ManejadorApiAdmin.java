package web;

import web.ServicioAutenticacion;
import catalogo.HabilitacionMarcas;
import catalogo.Marca;
import catalogo.Modelo;
import catalogo.RepositorioCatalogo;
import catalogo.TipoVehiculo;
import modelo.Automovil;
import modelo.Camioneta;
import modelo.Condicion;
import modelo.Descriptible;
import modelo.EstadoUnidad;
import modelo.Motocicleta;
import modelo.Vehiculo;
import servicio.ServicioEmpleados;
import web.RepositorioPanel;
import web.ResumenPanel;
import exception.PersistenciaException;
import persistencia.RepositorioImagenesUnidad;
import servicio.ServicioStock;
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
 * API de administración ({@code /api/admin/**}). Endpoints de sesión (Issue #3):
 * <ul>
 *   <li>{@code POST /api/admin/login} — campos de formulario {@code usuario} y {@code contrasena};
 *       200 {@code {"ok":true}} más la cookie de sesión, o 401 {@code {"ok":false}} tanto para un
 *       usuario como para una contraseña incorrectos.</li>
 *   <li>{@code POST /api/admin/logout} — cierra la sesión (si existe) y borra la cookie.</li>
 *   <li>{@code GET /api/admin/sesion} — {@code {"usuario":"..."}} de la sesión actual, o 401.</li>
 *   <li>{@code GET /api/admin/dashboard} — contadores del panel en JSON (solo cuando se da un
 *       {@link RepositorioPanel}); 500 {@code {"ok":false}} ante un error de base de datos. El
 *       filtro de sesión lo protege como a cualquier otra ruta de {@code /api/admin}.</li>
 *   <li>Listados del catálogo, solo cuando se da un {@link RepositorioCatalogo}; cada uno responde
 *       un arreglo JSON, o 500 {@code {"ok":false}} ante un error de base de datos:
 *     <ul>
 *       <li>{@code GET /api/admin/marcas} — marcas con sus tipos de vehículo y la ruta de su logo
 *           ({@code logoRuta}, o null), ordenadas por nombre.</li>
 *       <li>{@code GET /api/admin/tipos-vehiculo} — tipos de vehículo con la cantidad de marcas y
 *           modelos.</li>
 *       <li>{@code GET /api/admin/modelos} — modelos con su marca y su tipo.</li>
 *     </ul></li>
 *   <li>{@code POST /api/admin/consola} — abre el menú de consola del TFI en una ventana de
 *       terminal de la PC servidor (T6, S8), solo cuando se da un {@link LanzadorConsola}: 200
 *       {@code {"ok":true}}, 403 cuando la dirección remota no es loopback, 501 cuando el sistema
 *       operativo no es compatible y 500 cuando falla el lanzamiento, cada uno con un mensaje
 *       {@code error}.</li>
 *   <li>{@code GET /api/admin/vehiculos?tipo=AUTOMOVIL|CAMIONETA|MOTOCICLETA} — listado de solo
 *       lectura de los vehículos activos de ese tipo (S11), solo cuando se da un
 *       {@link ServicioStock}: un arreglo JSON con los campos de cada vehículo más los de su tipo,
 *       los enums como sus descripciones y nunca el id interno; 400 con un mensaje {@code error}
 *       cuando el tipo falta o es inválido, 500 {@code {"ok":false}} ante un error de base de
 *       datos.</li>
 *   <li>{@code /api/admin/vehiculos/opciones|modelos|detalle|alta|editar} — alta, edición y
 *       visualización de un vehículo por su número de serie, ver {@link AbmVehiculosAdmin}; solo
 *       cuando se da un {@link ServicioStock}.</li>
 *   <li>{@code POST /api/admin/marcas/habilitar|logo|deshabilitar} — habilita una marca con su
 *       logo, cambia su logo o la deshabilita (S3, S4), ver {@link AbmMarcasAdmin}; solo cuando se
 *       dan una {@link HabilitacionMarcas} y un {@link AlmacenImagenes}.</li>
 *   <li>{@code POST /api/admin/vehiculos/imagen?numeroSerie=} — imagen web de un vehículo (S7), ver
 *       {@link AbmVehiculosAdmin}; solo cuando además se da un {@link RepositorioImagenesUnidad}.</li>
 *   <li>{@code /api/admin/empleados[/detalle|alta|editar]} — listado, alta, edición y
 *       visualización de empleados por legajo, ver {@link AbmEmpleadosAdmin}; solo cuando se da un
 *       {@link ServicioEmpleados}.</li>
 *   <li>{@code GET /api/admin/condiciones} — listado de solo lectura de las condiciones de unidad
 *       (S12), solo cuando se da un {@link ServicioStock}: un arreglo JSON con codigo,
 *       descripcion, reglaKilometraje y la cantidad de vehículos activos de cada una; 500
 *       {@code {"ok":false}} ante un error de base de datos.</li>
 *   <li>{@code GET /api/admin/estados} — listado de solo lectura de los estados de unidad (S13),
 *       solo cuando se da un {@link ServicioStock}: un arreglo JSON con codigo, descripcion y la
 *       cantidad de vehículos activos de cada uno; 500 {@code {"ok":false}} ante un error de base
 *       de datos.</li>
 * </ul>
 * Cualquier otra ruta responde 404 en JSON. Sin un {@link ServicioAutenticacion} todas las rutas
 * responden 404. Las contraseñas nunca se registran en el log.
 *
 * <p>[Capa de presentación: web] [Polimorfismo] implementa {@link HttpHandler}.
 * [Patrón de diseño: Front Controller] es el único manejador del contexto {@code /api/admin}:
 * resuelve los endpoints propios y delega el resto en los módulos {@link AbmMarcasAdmin},
 * {@link AbmVehiculosAdmin} y {@link AbmEmpleadosAdmin}.
 *
 * <p>Diseño vs. Negocio: los listados de vehículos, condiciones y estados se piden a
 * {@link ServicioStock}, la misma capa de negocio que usa el menú de consola; esta clase solo
 * traduce entre HTTP/JSON y esa capa.
 *
 * <p>[Patrón de diseño: Inyección de dependencias] todas las dependencias llegan por constructor;
 * las que son null desactivan sus endpoints (404).
 *
 * <p>[Seguridad] limita el tamaño del cuerpo ({@link #CUERPO_MAXIMO}), exige
 * {@code application/x-www-form-urlencoded}, rechaza formularios ambiguos, borra la contraseña de
 * memoria tras usarla, renueva el token en cada login (evita la fijación de sesión) y marca las
 * respuestas {@code Cache-Control: no-store}.
 */
final class ManejadorApiAdmin implements HttpHandler {

    /** Ruta del login. */
    static final String RUTA_LOGIN = "/api/admin/login";
    /** Ruta del logout. */
    static final String RUTA_LOGOUT = "/api/admin/logout";
    /** Ruta de consulta de la sesión actual. */
    static final String RUTA_SESION = "/api/admin/sesion";
    /** Ruta del panel de inicio. */
    static final String RUTA_DASHBOARD = "/api/admin/dashboard";
    /** Ruta del listado de marcas. */
    static final String RUTA_MARCAS = "/api/admin/marcas";
    /** Ruta del listado de tipos de vehículo. */
    static final String RUTA_TIPOS_VEHICULO = "/api/admin/tipos-vehiculo";
    /** Ruta del listado de modelos. */
    static final String RUTA_MODELOS = "/api/admin/modelos";
    /** Ruta que abre el menú de consola. */
    static final String RUTA_CONSOLA = "/api/admin/consola";
    /** Ruta del listado de vehículos por tipo. */
    static final String RUTA_VEHICULOS = "/api/admin/vehiculos";
    /** Ruta del listado de condiciones. */
    static final String RUTA_CONDICIONES = "/api/admin/condiciones";
    /** Ruta del listado de estados. */
    static final String RUTA_ESTADOS = "/api/admin/estados";

    /** Mensaje 403: el menú de consola se pidió desde otra PC. */
    static final String ERROR_CONSOLA_REMOTA = "El menú de consola solo se abre desde la PC del servidor.";
    /** Mensaje 501: sistema operativo no compatible. */
    static final String ERROR_CONSOLA_SISTEMA = "El menú de consola solo se abre en Windows.";
    /** Mensaje 500: no se pudo iniciar la terminal. */
    static final String ERROR_CONSOLA_LANZAR = "No se pudo abrir el menú de consola.";
    /** Mensaje 400: falta el tipo de vehículo. */
    static final String ERROR_TIPO_FALTANTE =
            "Indique el tipo de vehículo: AUTOMOVIL, CAMIONETA o MOTOCICLETA.";
    /** Mensaje 400: tipo de vehículo desconocido. */
    static final String ERROR_TIPO_INVALIDO =
            "Tipo de vehículo inválido. Use AUTOMOVIL, CAMIONETA o MOTOCICLETA.";

    /** Cuerpo de login (y de formulario) más grande aceptado, en bytes. */
    static final int CUERPO_MAXIMO = 4096;

    /** Único tipo de contenido aceptado para los formularios. */
    private static final String TIPO_FORMULARIO = "application/x-www-form-urlencoded";
    /** Cuerpo de éxito. */
    private static final String OK = "{\"ok\":true}";
    /** Cuerpo de rechazo. */
    private static final String RECHAZO = "{\"ok\":false}";

    /** Servicio de login, o null. */
    private final ServicioAutenticacion autenticacion;
    /** Contadores del panel, o null. */
    private final RepositorioPanel repositorioPanel;
    /** Listados del catálogo, o null. */
    private final RepositorioCatalogo repositorioCatalogo;
    /** Lanzador del menú de consola, o null. */
    private final LanzadorConsola lanzadorConsola;
    /** Decide qué direcciones remotas pueden abrir la consola. */
    private final Predicate<InetAddress> esDireccionLocal;
    /** Capa de negocio del stock, o null. */
    private final ServicioStock servicioStock;
    /** Módulo de vehículos, o null. */
    private final AbmVehiculosAdmin abmVehiculos;
    /** Módulo de empleados, o null. */
    private final AbmEmpleadosAdmin abmEmpleados;
    /** Módulo de marcas, o null. */
    private final AbmMarcasAdmin abmMarcas;

    /**
     * Crea la API solo con login.
     *
     * @param autenticacion servicio de login, o null para no tener endpoints (todo 404)
     */
    ManejadorApiAdmin(ServicioAutenticacion autenticacion) {
        this(autenticacion, null);
    }

    /**
     * Crea la API con login y panel.
     *
     * @param autenticacion    servicio de login, o null para no tener endpoints (todo 404)
     * @param repositorioPanel contadores del panel, o null para no tener endpoint de panel (404)
     */
    ManejadorApiAdmin(ServicioAutenticacion autenticacion, RepositorioPanel repositorioPanel) {
        this(autenticacion, repositorioPanel, null);
    }

    /**
     * Crea la API con login, panel y listados del catálogo.
     *
     * @param autenticacion       servicio de login, o null para no tener endpoints (todo 404)
     * @param repositorioPanel    contadores del panel, o null para no tener endpoint de panel (404)
     * @param repositorioCatalogo listados del catálogo, o null para no tener endpoints de catálogo (404)
     */
    ManejadorApiAdmin(ServicioAutenticacion autenticacion, RepositorioPanel repositorioPanel,
                      RepositorioCatalogo repositorioCatalogo) {
        this(autenticacion, repositorioPanel, repositorioCatalogo, null, InetAddress::isLoopbackAddress);
    }

    /**
     * Crea la API con login, panel, listados del catálogo y menú de consola.
     *
     * @param autenticacion       servicio de login, o null para no tener endpoints (todo 404)
     * @param repositorioPanel    contadores del panel, o null para no tener endpoint de panel (404)
     * @param repositorioCatalogo listados del catálogo, o null para no tener endpoints de catálogo (404)
     * @param lanzadorConsola     lanzador del menú de consola, o null para no tener endpoint de consola (404)
     * @param esDireccionLocal    acepta las direcciones remotas que pueden abrir la consola
     */
    ManejadorApiAdmin(ServicioAutenticacion autenticacion, RepositorioPanel repositorioPanel,
                      RepositorioCatalogo repositorioCatalogo, LanzadorConsola lanzadorConsola,
                      Predicate<InetAddress> esDireccionLocal) {
        this(autenticacion, repositorioPanel, repositorioCatalogo, lanzadorConsola, esDireccionLocal, null);
    }

    /**
     * Crea la API con todo lo anterior más los vehículos.
     *
     * @param autenticacion       servicio de login, o null para no tener endpoints (todo 404)
     * @param repositorioPanel    contadores del panel, o null para no tener endpoint de panel (404)
     * @param repositorioCatalogo listados del catálogo, o null para no tener endpoints de catálogo (404)
     * @param lanzadorConsola     lanzador del menú de consola, o null para no tener endpoint de consola (404)
     * @param esDireccionLocal    acepta las direcciones remotas que pueden abrir la consola
     * @param servicioStock       capa de negocio del stock, o null para no tener endpoint de vehículos (404)
     */
    ManejadorApiAdmin(ServicioAutenticacion autenticacion, RepositorioPanel repositorioPanel,
                      RepositorioCatalogo repositorioCatalogo, LanzadorConsola lanzadorConsola,
                      Predicate<InetAddress> esDireccionLocal, ServicioStock servicioStock) {
        this(autenticacion, repositorioPanel, repositorioCatalogo, lanzadorConsola, esDireccionLocal, servicioStock,
                null);
    }

    /**
     * Crea la API con todo lo anterior más los empleados.
     *
     * @param autenticacion       servicio de login, o null para no tener endpoints (todo 404)
     * @param repositorioPanel    contadores del panel, o null para no tener endpoint de panel (404)
     * @param repositorioCatalogo listados del catálogo, o null para no tener endpoints de catálogo (404)
     * @param lanzadorConsola     lanzador del menú de consola, o null para no tener endpoint de consola (404)
     * @param esDireccionLocal    acepta las direcciones remotas que pueden abrir la consola
     * @param servicioStock       capa de negocio del stock, o null para no tener endpoint de vehículos (404)
     * @param servicioEmpleados   capa de negocio de empleados, o null para no tener endpoint de empleados (404)
     */
    ManejadorApiAdmin(ServicioAutenticacion autenticacion, RepositorioPanel repositorioPanel,
                      RepositorioCatalogo repositorioCatalogo, LanzadorConsola lanzadorConsola,
                      Predicate<InetAddress> esDireccionLocal, ServicioStock servicioStock,
                      ServicioEmpleados servicioEmpleados) {
        this(autenticacion, repositorioPanel, repositorioCatalogo, lanzadorConsola, esDireccionLocal, servicioStock,
                servicioEmpleados, null, null, null);
    }

    /**
     * Crea la API completa. Los constructores anteriores delegan en este con {@code this(...)}.
     *
     * @param autenticacion       servicio de login, o null para no tener endpoints (todo 404)
     * @param repositorioPanel    contadores del panel, o null para no tener endpoint de panel (404)
     * @param repositorioCatalogo listados del catálogo, o null para no tener endpoints de catálogo (404)
     * @param lanzadorConsola     lanzador del menú de consola, o null para no tener endpoint de consola (404)
     * @param esDireccionLocal    acepta las direcciones remotas que pueden abrir la consola
     * @param servicioStock       capa de negocio del stock, o null para no tener endpoint de vehículos (404)
     * @param servicioEmpleados   capa de negocio de empleados, o null para no tener endpoint de empleados (404)
     * @param habilitacionMarcas  habilitación de marcas, o null para no tener endpoint de cambio de marca (404)
     * @param imagenesUnidad      imágenes web de vehículos, o null para no tener endpoint de imagen de vehículo (404)
     * @param almacenImagenes     dónde se escriben las imágenes subidas, o null para no tener endpoint de subida (404)
     */
    ManejadorApiAdmin(ServicioAutenticacion autenticacion, RepositorioPanel repositorioPanel,
                      RepositorioCatalogo repositorioCatalogo, LanzadorConsola lanzadorConsola,
                      Predicate<InetAddress> esDireccionLocal, ServicioStock servicioStock,
                      ServicioEmpleados servicioEmpleados, HabilitacionMarcas habilitacionMarcas,
                      RepositorioImagenesUnidad imagenesUnidad, AlmacenImagenes almacenImagenes) {
        // Cada módulo existe solo si llegaron sus dependencias; si no, sus rutas responden 404.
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

    /**
     * Rutea la petición al endpoint propio o al módulo que corresponde según su ruta exacta.
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla la lectura o el envío
     */
    @Override
    public void handle(HttpExchange intercambio) throws IOException {
        try (intercambio) {
            // Ninguna respuesta de la API de admin debe quedar en la caché del navegador.
            intercambio.getResponseHeaders().set("Cache-Control", "no-store");
            String ruta = intercambio.getRequestURI().getPath();
            // Ruteo: primero los endpoints propios; luego cada módulo ABM responde si la ruta es suya.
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

    /**
     * {@code POST /api/admin/login}: verifica las credenciales y, si son válidas, escribe la cookie
     * de sesión.
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla la lectura o el envío
     */
    private void iniciarSesion(HttpExchange intercambio) throws IOException {
        if (!soloMetodo(intercambio, "POST")) {
            return;
        }
        if (!esFormulario(intercambio.getRequestHeaders().getFirst("Content-Type"))) {
            Respuestas.enviarJson(intercambio, 415, RECHAZO);
            return;
        }
        // Límite de tamaño: se lee un byte más que el máximo para detectar un cuerpo demasiado grande.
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
        // La contraseña se pasa como char[] para poder borrarla de memoria en el finally.
        char[] clave = contrasena.toCharArray();
        Optional<String> token;
        try {
            token = autenticacion.iniciarSesion(usuario, clave);
        } catch (SQLException e) {
            // Nunca registrar la petición: contiene la contraseña.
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
        // Un token nuevo en cada login: se descarta un id de sesión plantado antes del login.
        CookieSesion.leer(intercambio).ifPresent(autenticacion::cerrarSesion);
        CookieSesion.escribir(intercambio, token.get());
        Respuestas.enviarJson(intercambio, 200, OK);
    }

    /**
     * {@code POST /api/admin/logout}: cierra la sesión y borra la cookie.
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla el envío
     */
    private void cerrarSesion(HttpExchange intercambio) throws IOException {
        if (!soloMetodo(intercambio, "POST")) {
            return;
        }
        CookieSesion.leer(intercambio).ifPresent(autenticacion::cerrarSesion);
        CookieSesion.borrar(intercambio);
        Respuestas.enviarJson(intercambio, 200, OK);
    }

    /**
     * {@code GET /api/admin/sesion}: devuelve el usuario de la sesión actual, o 401.
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla el envío
     */
    private void consultarSesion(HttpExchange intercambio) throws IOException {
        if (!soloMetodo(intercambio, "GET")) {
            return;
        }
        // Se verifica también aquí, no solo en el filtro, así este endpoint nunca depende de cómo se conectó.
        Optional<String> usuario = CookieSesion.leer(intercambio).flatMap(autenticacion::usuarioDeSesion);
        if (usuario.isEmpty()) {
            Respuestas.noAutorizado(intercambio);
            return;
        }
        Respuestas.enviarJson(intercambio, 200, "{\"usuario\":" + Respuestas.textoJson(usuario.get()) + "}");
    }

    /**
     * {@code GET /api/admin/dashboard}: devuelve los contadores del panel.
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla el envío
     */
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
     * Abre el menú de consola. La sesión ya la verificó el filtro de admin; el lanzador solo se
     * ejecuta para peticiones desde loopback en un sistema operativo compatible y no recibe ningún
     * dato de la petición.
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla el envío
     */
    private void abrirConsola(HttpExchange intercambio) throws IOException {
        if (!soloMetodo(intercambio, "POST")) {
            return;
        }
        // [Seguridad] solo se acepta una petición hecha desde la misma PC del servidor.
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
     * Lista los vehículos activos del tipo indicado en el parámetro {@code tipo} a través de la
     * misma capa de negocio que el menú de consola (S11). La sesión ya la verificó el filtro de
     * admin.
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla el envío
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
        // Nombre completo modelo.TipoVehiculo: el import TipoVehiculo de este archivo es el record de catalogo.
        Optional<modelo.TipoVehiculo> tipo = Arrays.stream(modelo.TipoVehiculo.values())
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
     * Lista las condiciones de unidad con su regla de kilometraje y cuántos vehículos activos tiene
     * cada una, a través de la misma capa de negocio que el menú de consola (S12). La sesión ya la
     * verificó el filtro de admin.
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla el envío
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

    /**
     * Convierte las condiciones, en el orden del enum, con su regla de kilometraje (RN17) y la
     * cantidad de vehículos.
     *
     * @param conteo [Colecciones] cantidad de vehículos activos por condición
     * @return el arreglo JSON
     */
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
     * Lista los estados de unidad con cuántos vehículos activos tiene cada uno, a través de la
     * misma capa de negocio que el menú de consola (S13). La sesión ya la verificó el filtro de
     * admin.
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla el envío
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

    /**
     * Convierte los estados, en el orden del enum, con su cantidad de vehículos.
     *
     * @param conteo [Colecciones] cantidad de vehículos activos por estado
     * @return el arreglo JSON
     */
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

    /**
     * Regla de kilometraje de la condición (RN17): las unidades nuevas tienen 0 km, las usadas más.
     *
     * @param condicion condición de la unidad
     * @return el texto de la regla
     */
    private static String reglaKilometraje(Condicion condicion) {
        return switch (condicion) {
            case NUEVA -> "0 km";
            case USADA -> "Más de 0 km";
        };
    }

    /**
     * Convierte vehículos en un arreglo JSON: los campos comunes más los de cada tipo, los enums
     * como sus descripciones (p. ej. "Sedán", "4x4"). Nunca incluye el id interno (S10, S11).
     *
     * <p>[Polimorfismo] recibe una lista de {@link Vehiculo} (superclase) y usa {@code instanceof}
     * con pattern matching para agregar los campos de cada subclase.
     *
     * @param vehiculos vehículos a convertir
     * @return el arreglo JSON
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

    /**
     * Cadena JSON del texto, o {@code null}.
     *
     * @param texto texto, o null
     * @return el texto JSON, o {@code null} literal
     */
    private static String textoONulo(String texto) {
        return texto == null ? "null" : Respuestas.textoJson(texto);
    }

    /**
     * Cadena JSON de la descripción del enum, o {@code null}.
     *
     * <p>[Polimorfismo] acepta cualquier valor que implemente la [Interfaz] {@link Descriptible}.
     *
     * @param valor valor a describir, o null
     * @return el texto JSON, o {@code null} literal
     */
    private static String descripcion(Descriptible valor) {
        return valor == null ? "null" : Respuestas.textoJson(valor.getDescripcion());
    }

    /**
     * Envía un error JSON {@code {"error":"..."}}.
     *
     * @param intercambio petición y respuesta HTTP
     * @param codigo      código de estado HTTP
     * @param mensaje     mensaje para el usuario
     * @throws IOException si falla el envío
     */
    private static void enviarError(HttpExchange intercambio, int codigo, String mensaje) throws IOException {
        Respuestas.enviarJson(intercambio, codigo, "{\"error\":" + Respuestas.textoJson(mensaje) + "}");
    }

    /**
     * Lee un listado del catálogo ya convertido a JSON.
     *
     * <p>[Interfaz] funcional: se implementa con una lambda; existe porque los métodos del
     * repositorio lanzan {@link SQLException}, que un {@code Supplier} común no admite.
     */
    @FunctionalInterface
    private interface ConsultaJson {
        /**
         * Ejecuta la consulta y la convierte a JSON.
         *
         * @return el JSON
         * @throws SQLException si falla la consulta
         */
        String ejecutar() throws SQLException;
    }

    /**
     * Atiende un listado del catálogo: exige GET, ejecuta la consulta y envía el JSON, o 500 ante
     * un error de base de datos.
     *
     * @param intercambio petición y respuesta HTTP
     * @param descripcion nombre del listado, para el log
     * @param consulta    consulta que produce el JSON
     * @throws IOException si falla el envío
     */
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

    /**
     * Convierte las marcas en un arreglo JSON.
     *
     * @param marcas marcas a convertir
     * @return el arreglo JSON
     */
    static String jsonMarcas(List<Marca> marcas) {
        StringBuilder json = new StringBuilder("[");
        for (Marca marca : marcas) {
            separar(json);
            json.append("{\"id\":").append(marca.id())
                    .append(",\"makeIdVpic\":").append(marca.makeIdVpic())
                    .append(",\"nombre\":").append(Respuestas.textoJson(marca.nombre()))
                    .append(",\"tipos\":[");
            // Arreglo JSON anidado con los nombres de los tipos de la marca.
            for (int i = 0; i < marca.tipos().size(); i++) {
                json.append(i == 0 ? "" : ",").append(Respuestas.textoJson(marca.tipos().get(i)));
            }
            json.append("],\"habilitada\":").append(marca.habilitada())
                    .append(",\"baja\":").append(marca.baja())
                    .append(",\"logoRuta\":").append(textoONulo(marca.logoRuta())).append('}');
        }
        return json.append(']').toString();
    }

    /**
     * Convierte los tipos de vehículo en un arreglo JSON.
     *
     * @param tipos tipos a convertir
     * @return el arreglo JSON
     */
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

    /**
     * Convierte los modelos en un arreglo JSON.
     *
     * @param modelos modelos a convertir
     * @return el arreglo JSON
     */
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

    /**
     * Agrega una coma si el arreglo JSON ya tiene algún elemento (es decir, si no es solo "[").
     *
     * @param json arreglo JSON en construcción
     */
    private static void separar(StringBuilder json) {
        if (json.length() > 1) {
            json.append(',');
        }
    }

    /**
     * Exige un método HTTP; si no coincide responde 405 con la cabecera {@code Allow}.
     *
     * @param intercambio petición y respuesta HTTP
     * @param metodo      método exigido
     * @return true si el método coincide; false si ya se respondió 405
     * @throws IOException si falla el envío
     */
    private static boolean soloMetodo(HttpExchange intercambio, String metodo) throws IOException {
        if (metodo.equals(intercambio.getRequestMethod())) {
            return true;
        }
        intercambio.getResponseHeaders().set("Allow", metodo);
        Respuestas.enviarJson(intercambio, 405, "{\"error\":\"metodo no permitido\"}");
        return false;
    }

    /**
     * Envía 404 en JSON.
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla el envío
     */
    private static void noEncontrado(HttpExchange intercambio) throws IOException {
        Respuestas.enviarJson(intercambio, 404, "{\"error\":\"no encontrado\"}");
    }

    /**
     * Es true para {@code application/x-www-form-urlencoded}, con o sin parámetros.
     *
     * @param tipoContenido valor de la cabecera {@code Content-Type}, o null
     * @return true si es un formulario
     */
    static boolean esFormulario(String tipoContenido) {
        if (tipoContenido == null) {
            return false;
        }
        // Se ignora lo que sigue al ";" (p. ej. "; charset=UTF-8") y se compara sin mayúsculas.
        int puntoYComa = tipoContenido.indexOf(';');
        String tipo = puntoYComa < 0 ? tipoContenido : tipoContenido.substring(0, puntoYComa);
        return TIPO_FORMULARIO.equals(tipo.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * Decodifica un cuerpo de formulario en UTF-8. Devuelve null cuando está mal formado
     * (codificación porcentual incorrecta) o repite un campo, así se rechaza la entrada ambigua.
     *
     * <p>[Colecciones] arma un {@link HashMap} de campo a valor.
     *
     * @param cuerpo texto {@code clave=valor&clave=valor} (también sirve para una query string)
     * @return los campos decodificados, o null si el texto es inválido
     */
    static Map<String, String> leerFormulario(String cuerpo) {
        Map<String, String> campos = new HashMap<>();
        // Cada par "clave=valor" va separado por "&"; un par sin "=" es una clave con valor vacío.
        for (String par : cuerpo.split("&")) {
            if (par.isEmpty()) {
                continue;
            }
            int igual = par.indexOf('=');
            String clave = igual < 0 ? par : par.substring(0, igual);
            String valor = igual < 0 ? "" : par.substring(igual + 1);
            try {
                // URLDecoder convierte "%C3%B1" en "ñ" y "+" en espacio.
                clave = URLDecoder.decode(clave, StandardCharsets.UTF_8);
                valor = URLDecoder.decode(valor, StandardCharsets.UTF_8);
            } catch (IllegalArgumentException e) {
                return null;
            }
            // putIfAbsent devuelve el valor previo: si ya existía, el campo está repetido.
            if (campos.putIfAbsent(clave, valor) != null) {
                return null;
            }
        }
        return campos;
    }
}
