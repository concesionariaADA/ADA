package web;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

/**
 * {@link LanzadorConsola} real: abre una nueva ventana de terminal de Windows que ejecuta
 * {@code consola.AppConsola} (T6, S8).
 *
 * <p>[Seguridad] el comando es fijo y nunca contiene datos de la petición:
 * {@code cmd /c start "ADA - Menú consola" cmd /k "chcp 65001 >nul & "<java.home>\bin\java"
 * -cp "<java.class.path>" consola.AppConsola"}. El comando interno se pasa como un único argumento
 * entre comillas para que el {@code cmd} externo no ejecute él mismo la parte del {@code &}; el
 * {@code cmd /k} interno quita esas comillas externas y lo ejecuta en la ventana nueva. El
 * ejecutable de java y el classpath son los del proceso del servidor, y el directorio de trabajo
 * es {@code user.dir} para que el menú encuentre el archivo {@code .env}.
 *
 * <p>[Polimorfismo] implementa la [Interfaz] {@link LanzadorConsola} y sobrescribe sus métodos.
 */
public final class LanzadorConsolaWindows implements LanzadorConsola {

    /** Título de la nueva ventana de terminal. */
    static final String TITULO_VENTANA = "ADA - Menú consola";
    /** Punto de entrada del menú de consola. */
    static final String CLASE_CONSOLA = "consola.AppConsola";

    /** Carpeta del JDK/JRE cuyo {@code bin\java} ejecuta el menú. */
    private final String javaHome;
    /** Classpath que se pasa a {@code -cp}. */
    private final String classpath;
    /** Directorio de trabajo de la nueva terminal. */
    private final File directorio;
    /** Valor de la propiedad {@code os.name}. */
    private final String sistemaOperativo;

    /** Crea el lanzador para el servidor en ejecución: su propio java, classpath, directorio de trabajo y sistema operativo. */
    public LanzadorConsolaWindows() {
        this(System.getProperty("java.home"), System.getProperty("java.class.path"),
                new File(System.getProperty("user.dir")), System.getProperty("os.name", ""));
    }

    /**
     * Crea un lanzador con valores explícitos (lo usan las pruebas del paquete).
     *
     * @param javaHome         carpeta del JDK/JRE cuyo {@code bin\java} ejecuta el menú
     * @param classpath        classpath que se pasa a {@code -cp}
     * @param directorio       directorio de trabajo de la nueva terminal
     * @param sistemaOperativo valor de {@code os.name}
     */
    LanzadorConsolaWindows(String javaHome, String classpath, File directorio, String sistemaOperativo) {
        this.javaHome = javaHome;
        this.classpath = classpath;
        this.directorio = directorio;
        this.sistemaOperativo = sistemaOperativo;
    }

    /**
     * Es true solo en Windows, el único sistema con el comando {@code cmd start} que se usa aquí.
     *
     * @return true si {@code os.name} empieza con "windows"
     */
    @Override
    public boolean esSistemaSoportado() {
        return sistemaOperativo.toLowerCase(Locale.ROOT).startsWith("windows");
    }

    /**
     * Arma, sin iniciarlo, el proceso fijo de S8.
     *
     * @return el {@link ProcessBuilder} con el comando fijo y {@code user.dir} como directorio de
     *         trabajo
     */
    ProcessBuilder construirProceso() {
        String java = javaHome + "\\bin\\java";
        // chcp 65001 pone la consola en UTF-8: la entrada se lee en UTF-8 (tildes y ñ que se escriban).
        String comandoInterno = "chcp 65001 >nul & \"" + java + "\" -cp \"" + classpath + "\" " + CLASE_CONSOLA;
        // Cada elemento de la lista es un argumento separado: no hay interpretación de un shell intermedio.
        List<String> comando = List.of("cmd", "/c", "start", "\"" + TITULO_VENTANA + "\"",
                "cmd", "/k", "\"" + comandoInterno + "\"");
        return new ProcessBuilder(comando).directory(directorio);
    }

    /**
     * Inicia la terminal; no se espera a que termine, la ventana vive por su cuenta.
     *
     * @throws IOException si no se puede iniciar el proceso
     */
    @Override
    public void abrir() throws IOException {
        construirProceso().start();
    }
}
