package web;

import web.ServicioAutenticacion;
import catalogo.CatalogoPublico;
import catalogo.HabilitacionMarcas;
import catalogo.RepositorioCatalogo;
import web.RepositorioPanel;
import servicio.ServicioEmpleados;
import persistencia.RepositorioImagenesUnidad;
import servicio.ServicioStock;
import com.sun.net.httpserver.Filter;
import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpServer;
import io.github.cdimascio.dotenv.Dotenv;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Predicate;

/**
 * Servidor HTTP de la aplicación, construido solo sobre el {@link HttpServer} del JDK (D03b).
 *
 * <p>El mismo servidor entrega las páginas de {@code frontend/} y la API, así no hace falta
 * configurar CORS. Las rutas se dividen en dos áreas:
 * <ul>
 *   <li>Área pública: {@code /}, {@code /marca}, {@code /css/**}, {@code /js/**},
 *       {@code /img/**}, {@code /api/salud} y la API de solo lectura {@code /api/publico/**}
 *       (ver {@link #configurarCatalogoPublico(CatalogoPublico)}).</li>
 *   <li>Área de admin: {@code /admin} y {@code /api/admin}, registradas únicamente en
 *       {@link #registrarContextosAdmin(HttpServer)}.</li>
 * </ul>
 *
 * <p><b>Punto de extensión para la autenticación:</b> cada {@link Filter} que se pasa a
 * {@link #agregarFiltroAdmin(Filter)} antes de {@link #iniciar()} se agrega a todos los contextos
 * de admin (y a ninguno de los públicos). El login de admin conecta ahí su {@link FiltroSesion};
 * esta clase no implementa autenticación por sí misma. Cuando se le da un
 * {@link ServicioAutenticacion}, {@code /api/admin} atiende los endpoints de login, logout y
 * sesión, y el servidor se niega a iniciar sin al menos un filtro de admin. Si además se le da un
 * {@link RepositorioPanel}, {@code /api/admin} también atiende el panel de inicio, y con un
 * {@link RepositorioCatalogo} atiende los listados de marcas, tipos de vehículo y modelos. Con un
 * {@link ServicioStock} atiende los listados de vehículos por tipo (S11). Con
 * {@link #configurarMenuConsola(LanzadorConsola)} también abre el menú de consola.
 *
 * <p>[Capa de presentación: web] punto de entrada de la capa web.
 * [Patrón de diseño: Front Controller] cada contexto ({@code /}, {@code /api/publico},
 * {@code /admin}, {@code /api/admin}) tiene un único manejador que recibe todas sus peticiones y
 * las rutea. [Patrón de diseño: Chain of Responsibility] los {@link Filter} de admin se ejecutan en
 * cadena antes del manejador.
 *
 * <p>[Patrón de diseño: Inyección de dependencias] todas las dependencias (servicios,
 * repositorios, lanzador) se reciben por constructor o por métodos {@code configurar...} antes de
 * iniciar; nada se crea aquí adentro salvo los manejadores. Diseño vs. Negocio: los manejadores
 * web solo traducen HTTP; las reglas viven en {@link ServicioStock} y {@link ServicioEmpleados}.
 *
 * <p>[Seguridad] el servidor escucha solo en la interfaz de loopback y falla en modo cerrado si
 * el login está activo sin un filtro de admin.
 */
public final class ServidorWeb {

    /** Clave del archivo {@code .env} que contiene el puerto del servidor. */
    public static final String CLAVE_PUERTO = "SERVIDOR_PUERTO";
    /** Puerto que se usa cuando {@value #CLAVE_PUERTO} no está definido. */
    public static final int PUERTO_POR_DEFECTO = 8080;
    /** Ubicación por defecto del frontend, relativa al directorio de trabajo. */
    public static final Path FRONTEND_POR_DEFECTO = Path.of("frontend");

    /** Contexto de las páginas de admin. */
    private static final String RUTA_ADMIN = "/admin";
    /** Contexto de la API de admin. */
    private static final String RUTA_API_ADMIN = "/api/admin";
    /** Peticiones atendidas en paralelo; suficiente para un servidor de desarrollo. */
    private static final int HILOS = 8;

    /** Puerto configurado ({@code 0} elige uno libre). */
    private final int puerto;
    /** Carpeta absoluta del frontend. */
    private final Path directorioFrontend;
    /** Servicio de login de admin, o null. */
    private final ServicioAutenticacion autenticacion;
    /** Contadores del panel, o null. */
    private final RepositorioPanel repositorioPanel;
    /** Listados del catálogo, o null. */
    private final RepositorioCatalogo repositorioCatalogo;
    /** Capa de negocio del stock, o null. */
    private final ServicioStock servicioStock;
    /** [Colecciones] filtros que se agregan a cada contexto de admin. */
    private final List<Filter> filtrosAdmin = new ArrayList<>();
    /** Capa de negocio de empleados, o null. */
    private ServicioEmpleados servicioEmpleados;
    /** Habilitación de marcas, o null. */
    private HabilitacionMarcas habilitacionMarcas;
    /** Imágenes web de las unidades, o null. */
    private RepositorioImagenesUnidad imagenesUnidad;
    /** Consultas del frontoffice, o null. */
    private CatalogoPublico catalogoPublico;
    /** Lanzador del menú de consola, o null. */
    private LanzadorConsola lanzadorConsola;
    /** Decide si una dirección remota es local; por defecto, solo loopback. */
    private Predicate<InetAddress> esDireccionLocal = InetAddress::isLoopbackAddress;
    /** Servidor en ejecución, o null si no se inició. */
    private HttpServer servidor;
    /** Hilos que atienden las peticiones. */
    private ExecutorService ejecutor;

    /**
     * Crea un servidor en el puerto indicado que sirve la carpeta {@code frontend/} por defecto.
     *
     * @param puerto puerto a escuchar; {@code 0} elige un puerto libre
     */
    public ServidorWeb(int puerto) {
        this(puerto, FRONTEND_POR_DEFECTO);
    }

    /**
     * Crea un servidor sin login de admin: toda ruta de {@code /api/admin} responde 404.
     *
     * @param puerto             puerto a escuchar; {@code 0} elige un puerto libre
     * @param directorioFrontend carpeta base de los archivos del frontend
     */
    public ServidorWeb(int puerto, Path directorioFrontend) {
        this(puerto, directorioFrontend, null);
    }

    /**
     * Crea un servidor con los endpoints de login de admin. Se usa junto con
     * {@code agregarFiltroAdmin(new FiltroSesion(autenticacion))}.
     *
     * @param puerto             puerto a escuchar; {@code 0} elige un puerto libre
     * @param directorioFrontend carpeta base de los archivos del frontend
     * @param autenticacion      servicio de login de admin, o null para no tener endpoints de login
     */
    public ServidorWeb(int puerto, Path directorioFrontend, ServicioAutenticacion autenticacion) {
        this(puerto, directorioFrontend, autenticacion, null);
    }

    /**
     * Crea un servidor con los endpoints de login de admin y el panel
     * ({@code GET /api/admin/dashboard}), que los filtros de admin protegen como a cualquier otra
     * ruta de {@code /api/admin}.
     *
     * @param puerto             puerto a escuchar; {@code 0} elige un puerto libre
     * @param directorioFrontend carpeta base de los archivos del frontend
     * @param autenticacion      servicio de login de admin, o null para no tener endpoints de login
     * @param repositorioPanel   contadores del panel, o null para no tener endpoint de panel (404)
     */
    public ServidorWeb(int puerto, Path directorioFrontend, ServicioAutenticacion autenticacion,
                       RepositorioPanel repositorioPanel) {
        this(puerto, directorioFrontend, autenticacion, repositorioPanel, null);
    }

    /**
     * Crea un servidor con los endpoints de login de admin, el panel y los listados del catálogo
     * ({@code GET /api/admin/marcas}, {@code /tipos-vehiculo} y {@code /modelos}), todos protegidos
     * por los filtros de admin.
     *
     * @param puerto              puerto a escuchar; {@code 0} elige un puerto libre
     * @param directorioFrontend  carpeta base de los archivos del frontend
     * @param autenticacion       servicio de login de admin, o null para no tener endpoints de login
     * @param repositorioPanel    contadores del panel, o null para no tener endpoint de panel (404)
     * @param repositorioCatalogo listados del catálogo, o null para no tener endpoints de catálogo (404)
     */
    public ServidorWeb(int puerto, Path directorioFrontend, ServicioAutenticacion autenticacion,
                       RepositorioPanel repositorioPanel, RepositorioCatalogo repositorioCatalogo) {
        this(puerto, directorioFrontend, autenticacion, repositorioPanel, repositorioCatalogo, null);
    }

    /**
     * Crea un servidor con los endpoints de login de admin, el panel, los listados del catálogo y
     * los listados de solo lectura de vehículos por tipo ({@code GET /api/admin/vehiculos?tipo=...},
     * S11), todos protegidos por los filtros de admin. Los listados de vehículos salen de la misma
     * capa de negocio que el menú de consola, así la web muestra lo que carga la consola.
     *
     * <p>Los constructores anteriores delegan en este con {@code this(...)} (sobrecarga de
     * constructores), pasando null en lo que no usan.
     *
     * @param puerto              puerto a escuchar; {@code 0} elige un puerto libre
     * @param directorioFrontend  carpeta base de los archivos del frontend
     * @param autenticacion       servicio de login de admin, o null para no tener endpoints de login
     * @param repositorioPanel    contadores del panel, o null para no tener endpoint de panel (404)
     * @param repositorioCatalogo listados del catálogo, o null para no tener endpoints de catálogo (404)
     * @param servicioStock       capa de negocio del stock, o null para no tener endpoint de vehículos (404)
     */
    public ServidorWeb(int puerto, Path directorioFrontend, ServicioAutenticacion autenticacion,
                       RepositorioPanel repositorioPanel, RepositorioCatalogo repositorioCatalogo,
                       ServicioStock servicioStock) {
        this.puerto = puerto;
        this.directorioFrontend = directorioFrontend.toAbsolutePath().normalize();
        this.autenticacion = autenticacion;
        this.repositorioPanel = repositorioPanel;
        this.repositorioCatalogo = repositorioCatalogo;
        this.servicioStock = servicioStock;
    }

    /**
     * Agrega un filtro que se ejecuta antes de cada petición del área de admin ({@code /admin} y
     * {@code /api/admin}). Las rutas públicas nunca se filtran. Debe llamarse antes de
     * {@link #iniciar()} para que ninguna ruta de admin quede expuesta sin sus filtros.
     *
     * @param filtro filtro a agregar, p. ej. un {@link FiltroSesion}
     * @throws IllegalStateException si el servidor ya fue iniciado
     */
    public synchronized void agregarFiltroAdmin(Filter filtro) {
        if (servidor != null) {
            throw new IllegalStateException("Admin filters must be added before starting the server.");
        }
        filtrosAdmin.add(filtro);
    }

    /**
     * Habilita {@code POST /api/admin/consola} (T6, S8), que abre el menú de consola con el
     * lanzador indicado. Solo se aceptan peticiones desde una dirección de loopback. Debe llamarse
     * antes de {@link #iniciar()}; sin esto la ruta responde 404.
     *
     * @param lanzador lanzador del menú de consola
     * @throws IllegalStateException si el servidor ya fue iniciado
     */
    public void configurarMenuConsola(LanzadorConsola lanzador) {
        configurarMenuConsola(lanzador, InetAddress::isLoopbackAddress);
    }

    /**
     * Igual que {@link #configurarMenuConsola(LanzadorConsola)} pero con un control explícito de la
     * dirección remota, así las pruebas (que siempre se conectan desde loopback) pueden simular
     * otras.
     *
     * @param lanzador lanzador del menú de consola
     * @param esLocal  decide si una dirección remota se considera local
     * @throws IllegalStateException si el servidor ya fue iniciado
     */
    synchronized void configurarMenuConsola(LanzadorConsola lanzador, Predicate<InetAddress> esLocal) {
        if (servidor != null) {
            throw new IllegalStateException("The console menu must be configured before starting the server.");
        }
        this.lanzadorConsola = Objects.requireNonNull(lanzador);
        this.esDireccionLocal = Objects.requireNonNull(esLocal);
    }

    /**
     * Habilita los endpoints de empleados ({@code /api/admin/empleados/**}): listado, alta,
     * edición y visualización por legajo, protegidos por los filtros de admin. Debe llamarse antes
     * de {@link #iniciar()}; sin esto esas rutas responden 404.
     *
     * @param servicio capa de negocio de empleados
     * @throws IllegalStateException si el servidor ya fue iniciado
     */
    public synchronized void configurarEmpleados(ServicioEmpleados servicio) {
        if (servidor != null) {
            throw new IllegalStateException("The employees must be configured before starting the server.");
        }
        this.servicioEmpleados = Objects.requireNonNull(servicio);
    }

    /**
     * Habilita {@code POST /api/admin/marcas/habilitar|logo|deshabilitar} (S3, S4): las marcas que
     * muestra el frontoffice, cada una con su logo guardado en {@code <frontend>/img/marcas/}. Debe
     * llamarse antes de {@link #iniciar()}; sin esto esas rutas responden 404.
     *
     * @param habilitacion habilitación de marcas en la base
     * @throws IllegalStateException si el servidor ya fue iniciado
     */
    public synchronized void configurarMarcas(HabilitacionMarcas habilitacion) {
        if (servidor != null) {
            throw new IllegalStateException("The brands must be configured before starting the server.");
        }
        this.habilitacionMarcas = Objects.requireNonNull(habilitacion);
    }

    /**
     * Habilita {@code POST /api/admin/vehiculos/imagen} (S7), la imagen web de un vehículo guardada
     * en {@code <frontend>/img/vehiculos/}, y su ruta en el detalle del vehículo. Requiere el
     * {@link ServicioStock}. Debe llamarse antes de {@link #iniciar()}; sin esto la ruta responde
     * 404 y el detalle tiene {@code "imagen":null}.
     *
     * @param imagenes repositorio de imágenes de unidades
     * @throws IllegalStateException si el servidor ya fue iniciado
     */
    public synchronized void configurarImagenesVehiculos(RepositorioImagenesUnidad imagenes) {
        if (servidor != null) {
            throw new IllegalStateException("The vehicle images must be configured before starting the server.");
        }
        this.imagenesUnidad = Objects.requireNonNull(imagenes);
    }

    /**
     * Habilita la API de solo lectura del frontoffice ({@code GET /api/publico/marcas} y
     * {@code /api/publico/vehiculos?marca=}, S2, S6). Es pública: sin sesión y sin filtro de
     * admin. Debe llamarse antes de {@link #iniciar()}; sin esto esas rutas responden 404.
     *
     * @param catalogo consultas del frontoffice
     * @throws IllegalStateException si el servidor ya fue iniciado
     */
    public synchronized void configurarCatalogoPublico(CatalogoPublico catalogo) {
        if (servidor != null) {
            throw new IllegalStateException("The public catalog must be configured before starting the server.");
        }
        this.catalogoPublico = Objects.requireNonNull(catalogo);
    }

    /**
     * Ocupa el puerto y empieza a atender peticiones.
     *
     * <p>{@code synchronized}: evita que dos hilos inicien o detengan el servidor a la vez.
     *
     * @throws IOException           si no se puede abrir el puerto
     * @throws IllegalStateException si ya está en ejecución o si el login está activo sin filtro de
     *                               admin
     */
    public synchronized void iniciar() throws IOException {
        if (servidor != null) {
            throw new IllegalStateException("The server is already running.");
        }
        if (autenticacion != null && filtrosAdmin.isEmpty()) {
            // Falla en modo cerrado: nunca exponer el área de admin con login activo pero sin guardia.
            throw new IllegalStateException("Admin login is enabled but no admin filter was added.");
        }
        // Solo loopback: el servidor de desarrollo no debe ser accesible desde la red local.
        HttpServer nuevo = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), puerto), 0);
        registrarContextosPublicos(nuevo);
        registrarContextosAdmin(nuevo);
        // Pool fijo de hilos: atiende hasta HILOS peticiones en paralelo.
        ejecutor = Executors.newFixedThreadPool(HILOS);
        nuevo.setExecutor(ejecutor);
        nuevo.start();
        servidor = nuevo;
    }

    /** Detiene el servidor; no hace nada si no estaba iniciado. */
    public synchronized void detener() {
        if (servidor != null) {
            servidor.stop(0);
            servidor = null;
            ejecutor.shutdown();
            ejecutor = null;
        }
    }

    /**
     * Devuelve el puerto real una vez iniciado (útil con el puerto 0), o el configurado si no.
     *
     * @return el número de puerto
     */
    public synchronized int obtenerPuerto() {
        return servidor != null ? servidor.getAddress().getPort() : puerto;
    }

    /**
     * Registra el área pública. El contexto {@code "/"} captura todo lo que no coincide con un
     * contexto más específico (el JDK elige el prefijo más largo).
     *
     * @param destino servidor donde se registran los contextos
     */
    private void registrarContextosPublicos(HttpServer destino) {
        destino.createContext("/api/salud", new ManejadorSalud());
        destino.createContext(ManejadorApiPublico.RUTA, new ManejadorApiPublico(catalogoPublico));
        destino.createContext("/", new ManejadorPublico(directorioFrontend));
    }

    /**
     * Registra el área de admin. Cada contexto creado aquí recibe los filtros de
     * {@link #agregarFiltroAdmin(Filter)}; las nuevas rutas de admin van aquí.
     *
     * @param destino servidor donde se registran los contextos
     * @return los contextos de admin creados
     */
    private List<HttpContext> registrarContextosAdmin(HttpServer destino) {
        // Inyección de dependencias: el manejador de la API recibe todo lo que configuró el servidor.
        List<HttpContext> contextos = List.of(
                destino.createContext(RUTA_ADMIN, new ManejadorAdmin(directorioFrontend)),
                destino.createContext(RUTA_API_ADMIN, new ManejadorApiAdmin(autenticacion, repositorioPanel,
                        repositorioCatalogo, lanzadorConsola, esDireccionLocal, servicioStock, servicioEmpleados,
                        habilitacionMarcas, imagenesUnidad, new AlmacenImagenes(directorioFrontend))));
        // Se arma la cadena de filtros de cada contexto de admin.
        for (HttpContext contexto : contextos) {
            contexto.getFilters().addAll(filtrosAdmin);
        }
        return contextos;
    }

    /**
     * Lee {@value #CLAVE_PUERTO} de {@code .env} (o de las variables de entorno).
     *
     * @return el puerto configurado, o {@link #PUERTO_POR_DEFECTO}
     * @throws IllegalArgumentException si el valor no es un puerto válido
     */
    public static int leerPuertoDelEntorno() {
        Dotenv entorno = Dotenv.configure().ignoreIfMissing().load();
        return interpretarPuerto(entorno.get(CLAVE_PUERTO));
    }

    /**
     * Convierte el valor crudo de {@value #CLAVE_PUERTO} en un número de puerto.
     *
     * @param valor texto leído de la configuración, o null
     * @return el puerto; {@link #PUERTO_POR_DEFECTO} cuando el valor falta o está en blanco
     * @throws IllegalArgumentException cuando el valor no es un número entre 0 y 65535
     */
    public static int interpretarPuerto(String valor) {
        if (valor == null || valor.isBlank()) {
            return PUERTO_POR_DEFECTO;
        }
        String limpio = valor.trim();
        try {
            int numero = Integer.parseInt(limpio);
            if (numero >= 0 && numero <= 65535) {
                return numero;
            }
        } catch (NumberFormatException e) {
            // Continúa hasta el error de abajo.
        }
        throw new IllegalArgumentException("Invalid setting " + CLAVE_PUERTO + ": '" + limpio
                + "' is not a port number between 0 and 65535. Fix it in .env.");
    }
}
