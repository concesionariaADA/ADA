package main;

import web.AlmacenSesiones;
import web.ServicioAutenticacion;
import catalogo.CatalogoPublicoJdbc;
import catalogo.HabilitacionMarcasJdbc;
import catalogo.RepositorioCatalogoJdbc;
import empleados.RepositorioCredencialesJdbc;
import empleados.RepositorioEmpleadosJdbc;
import servicio.ServicioEmpleados;
import web.RepositorioPanelJdbc;
import persistencia.CatalogoVehiculosJdbc;
import persistencia.RepositorioImagenesUnidadJdbc;
import persistencia.RepositorioVehiculosJdbc;
import servicio.ServicioStock;
import web.FiltroSesion;
import web.LanzadorConsolaWindows;
import web.ServidorWeb;

import java.io.IOException;
import java.time.Clock;

/** Entry point: only wires and starts the HTTP server (no module logic here). */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) throws IOException {
        ServicioAutenticacion autenticacion = new ServicioAutenticacion(
                new RepositorioCredencialesJdbc(), new AlmacenSesiones(Clock.systemUTC()));
        ServidorWeb servidor = new ServidorWeb(
                ServidorWeb.leerPuertoDelEntorno(), ServidorWeb.FRONTEND_POR_DEFECTO, autenticacion,
                new RepositorioPanelJdbc(), new RepositorioCatalogoJdbc(),
                // Same business layer as the console menu (S11): the web lists what the console loads.
                new ServicioStock(new RepositorioVehiculosJdbc(), new CatalogoVehiculosJdbc()));
        servidor.configurarMenuConsola(new LanzadorConsolaWindows());
        servidor.configurarEmpleados(new ServicioEmpleados(new RepositorioEmpleadosJdbc()));
        servidor.configurarMarcas(new HabilitacionMarcasJdbc());
        servidor.configurarImagenesVehiculos(new RepositorioImagenesUnidadJdbc());
        servidor.configurarCatalogoPublico(new CatalogoPublicoJdbc());
        servidor.agregarFiltroAdmin(new FiltroSesion(autenticacion));
        servidor.iniciar();
        Runtime.getRuntime().addShutdownHook(new Thread(servidor::detener));
        System.out.println("Servidor iniciado en http://localhost:" + servidor.obtenerPuerto() + "/");
    }
}
