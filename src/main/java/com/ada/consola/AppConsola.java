package com.ada.consola;

import com.ada.persistencia.CatalogoVehiculosJdbc;
import com.ada.persistencia.RepositorioVehiculosJdbc;
import com.ada.servicio.ServicioStock;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/**
 * Entry point of the console menu: wires the business layer to the PostgreSQL database
 * configured in {@code .env} (the same one the web uses) and runs {@link MenuConsola} on the
 * terminal, reading and writing UTF-8.
 */
public final class AppConsola {

    private AppConsola() {
    }

    /**
     * Runs the stock console menu until the user exits.
     *
     * @param args not used
     */
    public static void main(String[] args) {
        PrintStream salida = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
        ServicioStock servicio = new ServicioStock(new RepositorioVehiculosJdbc(), new CatalogoVehiculosJdbc());
        try {
            new MenuConsola(servicio, System.in, salida).ejecutar();
        } catch (IllegalStateException e) {
            // Missing database settings: explain instead of printing a stack trace.
            salida.println("⚠ No se pudo conectar a la base de datos: " + e.getMessage());
            System.exit(1);
        }
    }
}
