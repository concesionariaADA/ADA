package com.ada.servidor;

import java.io.IOException;

/**
 * Opens the TFI console menu ({@code com.ada.consola.AppConsola}) in a terminal window of
 * the server PC (T6, S8). The admin API depends only on this interface, so tests inject a
 * fake and never start a real process.
 */
public interface LanzadorConsola {

    /** True when this launcher can open a terminal on the current operating system. */
    boolean esSistemaSoportado();

    /**
     * Opens a new terminal window running the console menu. Only called when
     * {@link #esSistemaSoportado()} is true.
     *
     * @throws IOException when the terminal process cannot be started
     */
    void abrir() throws IOException;
}
