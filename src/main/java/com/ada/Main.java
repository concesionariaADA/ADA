package com.ada;

import com.ada.autenticacion.AlmacenSesiones;
import com.ada.autenticacion.ServicioAutenticacion;
import com.ada.catalogo.CatalogoPublicoJdbc;
import com.ada.catalogo.HabilitacionMarcasJdbc;
import com.ada.catalogo.RepositorioCatalogoJdbc;
import com.ada.empleados.RepositorioCredencialesJdbc;
import com.ada.empleados.RepositorioEmpleadosJdbc;
import com.ada.empleados.ServicioEmpleados;
import com.ada.panel.RepositorioPanelJdbc;
import com.ada.persistencia.CatalogoVehiculosJdbc;
import com.ada.persistencia.RepositorioImagenesUnidadJdbc;
import com.ada.persistencia.RepositorioVehiculosJdbc;
import com.ada.servicio.ServicioStock;
import com.ada.servidor.FiltroSesion;
import com.ada.servidor.LanzadorConsolaWindows;
import com.ada.servidor.ServidorWeb;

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
