package com.ada.servidor;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

/**
 * Real {@link LanzadorConsola}: opens a new Windows terminal window running
 * {@code com.ada.consola.AppConsola} (T6, S8).
 *
 * <p>The command is fixed and never contains request data:
 * {@code cmd /c start "ADA - Menú consola" cmd /k "chcp 65001 >nul & "<java.home>\bin\java"
 * -cp "<java.class.path>" com.ada.consola.AppConsola"}. The inner command is passed as one
 * quoted argument so the outer {@code cmd} does not run the {@code &} part itself; the
 * inner {@code cmd /k} strips those outer quotes and runs it in the new window. The java
 * executable and the classpath are the ones of the server process, and the working
 * directory is {@code user.dir} so the menu finds the {@code .env} file.
 */
public final class LanzadorConsolaWindows implements LanzadorConsola {

    /** Title of the new terminal window. */
    static final String TITULO_VENTANA = "ADA - Menú consola";
    /** Entry point of the console menu. */
    static final String CLASE_CONSOLA = "com.ada.consola.AppConsola";

    private final String javaHome;
    private final String classpath;
    private final File directorio;
    private final String sistemaOperativo;

    /** Launcher for the running server: its own java, classpath, working directory and OS. */
    public LanzadorConsolaWindows() {
        this(System.getProperty("java.home"), System.getProperty("java.class.path"),
                new File(System.getProperty("user.dir")), System.getProperty("os.name", ""));
    }

    /**
     * @param javaHome         JDK/JRE home whose {@code bin\java} runs the menu
     * @param classpath        classpath given to {@code -cp}
     * @param directorio       working directory of the new terminal
     * @param sistemaOperativo value of {@code os.name}
     */
    LanzadorConsolaWindows(String javaHome, String classpath, File directorio, String sistemaOperativo) {
        this.javaHome = javaHome;
        this.classpath = classpath;
        this.directorio = directorio;
        this.sistemaOperativo = sistemaOperativo;
    }

    /** True only on Windows, the only system with the {@code cmd start} command used here. */
    @Override
    public boolean esSistemaSoportado() {
        return sistemaOperativo.toLowerCase(Locale.ROOT).startsWith("windows");
    }

    /**
     * Builds, without starting it, the fixed process of S8.
     *
     * @return process builder with the fixed command and {@code user.dir} as working directory
     */
    ProcessBuilder construirProceso() {
        String java = javaHome + "\\bin\\java";
        String comandoInterno = "chcp 65001 >nul & \"" + java + "\" -cp \"" + classpath + "\" " + CLASE_CONSOLA;
        List<String> comando = List.of("cmd", "/c", "start", "\"" + TITULO_VENTANA + "\"",
                "cmd", "/k", "\"" + comandoInterno + "\"");
        return new ProcessBuilder(comando).directory(directorio);
    }

    /** Starts the terminal; it is not waited for, the window lives on its own. */
    @Override
    public void abrir() throws IOException {
        construirProceso().start();
    }
}
