// Paquete "main": contiene únicamente el punto de entrada de la aplicación.
package main;

// Importa el almacén de sesiones en memoria del panel /admin.
import web.AlmacenSesiones;
// Importa el servicio que valida usuario/contraseña y crea sesiones.
import web.ServicioAutenticacion;
// Importa la consulta JDBC del catálogo público (frontoffice).
import catalogo.CatalogoPublicoJdbc;
// Importa la consulta JDBC que habilita o deshabilita marcas.
import catalogo.HabilitacionMarcasJdbc;
// Importa el repositorio JDBC de marcas y modelos del catálogo.
import catalogo.RepositorioCatalogoJdbc;
// Importa el repositorio JDBC que lee las credenciales de los empleados.
import empleados.RepositorioCredencialesJdbc;
// Importa el repositorio JDBC del ABM de empleados.
import empleados.RepositorioEmpleadosJdbc;
// Importa la capa de negocio de empleados.
import servicio.ServicioEmpleados;
// Importa el repositorio JDBC con los datos del panel de administración.
import web.RepositorioPanelJdbc;
// Importa el catálogo JDBC de vehículos (marcas/modelos usados al cargar stock).
import persistencia.CatalogoVehiculosJdbc;
// Importa el repositorio JDBC de imágenes de cada unidad.
import persistencia.RepositorioImagenesUnidadJdbc;
// Importa el repositorio JDBC de vehículos (stock).
import persistencia.RepositorioVehiculosJdbc;
// Importa la capa de negocio del stock de vehículos.
import servicio.ServicioStock;
// Importa el filtro HTTP que exige sesión iniciada en /admin.
import web.FiltroSesion;
// Importa el lanzador que abre el menú de consola en una ventana de Windows.
import web.LanzadorConsolaWindows;
// Importa el servidor web basado en el HttpServer del JDK.
import web.ServidorWeb;

// Importa la excepción de entrada/salida que puede lanzar el servidor al iniciar.
import java.io.IOException;
// Importa el reloj del sistema, usado para el vencimiento de las sesiones.
import java.time.Clock;

/**
 * Punto de entrada de la aplicación: solo arma las dependencias e inicia el servidor HTTP
 * (aquí no hay lógica de ningún módulo).
 *
 * <p>[Patrón de diseño: Inyección de dependencias manual / Composition Root] este es el único
 * lugar donde se crean los objetos concretos (repositorios JDBC, servicios, filtros) y se
 * entregan por constructor o por métodos {@code configurarXxx} a quien los usa. Así el resto
 * del código depende de abstracciones y no crea sus propias dependencias.
 *
 * <p>No es POJO ni JavaBean: es una clase utilitaria {@code final} con constructor privado
 * que no se instancia.
 */
// Clase final: no puede heredarse; solo expone el método main.
public final class Main {

    // Constructor privado: impide crear instancias de esta clase utilitaria.
    private Main() {
    }

    /**
     * Arranca la aplicación: arma los servicios y repositorios, configura el servidor web, lo
     * inicia y registra su detención ordenada al cerrar la JVM.
     *
     * @param args argumentos de la línea de comandos (no se usan)
     * @throws IOException si no se puede iniciar el servidor web
     */
    // Método de arranque que invoca la JVM; propaga IOException si el puerto no se puede abrir.
    public static void main(String[] args) throws IOException {
        // Crea el servicio de autenticación con el repositorio de credenciales (JDBC)
        // y un almacén de sesiones que usa la hora UTC del sistema.
        ServicioAutenticacion autenticacion = new ServicioAutenticacion(
                new RepositorioCredencialesJdbc(), new AlmacenSesiones(Clock.systemUTC()));
        // Crea el servidor web: puerto leído del entorno, carpeta del frontend por defecto,
        // servicio de autenticación, repositorio del panel y repositorio del catálogo.
        ServidorWeb servidor = new ServidorWeb(
                ServidorWeb.leerPuertoDelEntorno(), ServidorWeb.FRONTEND_POR_DEFECTO, autenticacion,
                new RepositorioPanelJdbc(), new RepositorioCatalogoJdbc(),
                // Misma capa de negocio que el menú de consola (S11): la web lista lo que carga la consola.
                new ServicioStock(new RepositorioVehiculosJdbc(), new CatalogoVehiculosJdbc()));
        // Registra el lanzador que abre el menú de consola desde el panel web.
        servidor.configurarMenuConsola(new LanzadorConsolaWindows());
        // Registra el servicio de empleados (ABM) con su repositorio JDBC.
        servidor.configurarEmpleados(new ServicioEmpleados(new RepositorioEmpleadosJdbc()));
        // Registra la consulta que habilita o deshabilita marcas.
        servidor.configurarMarcas(new HabilitacionMarcasJdbc());
        // Registra el repositorio de imágenes de los vehículos.
        servidor.configurarImagenesVehiculos(new RepositorioImagenesUnidadJdbc());
        // Registra el catálogo público que consume el frontoffice.
        servidor.configurarCatalogoPublico(new CatalogoPublicoJdbc());
        // Agrega el filtro que protege las rutas de /admin exigiendo una sesión válida.
        servidor.agregarFiltroAdmin(new FiltroSesion(autenticacion));
        // Inicia el servidor HTTP y empieza a atender pedidos.
        servidor.iniciar();
        // Registra un hilo que detiene el servidor de forma ordenada al cerrar la JVM
        // (servidor::detener es una referencia a método usada como Runnable).
        Runtime.getRuntime().addShutdownHook(new Thread(servidor::detener));
        // Informa por consola la URL en la que quedó escuchando el servidor.
        System.out.println("Servidor iniciado en http://localhost:" + servidor.obtenerPuerto() + "/");
    }
}
