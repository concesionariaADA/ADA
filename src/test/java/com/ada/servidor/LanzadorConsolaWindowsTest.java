package com.ada.servidor;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The real launcher builds the fixed S8 command; no process is ever started here. */
class LanzadorConsolaWindowsTest {

    private static final String JAVA_HOME = "C:\\Program Files\\Java\\jdk-17";
    private static final String CLASSPATH = "C:\\work Space\\ADA\\target\\classes;C:\\m2\\dotenv-java.jar";
    private static final File DIRECTORIO = new File("C:\\workSpace\\ADA");

    @Test
    void construyeElComandoFijoDeS8() {
        LanzadorConsolaWindows lanzador = new LanzadorConsolaWindows(JAVA_HOME, CLASSPATH, DIRECTORIO, "Windows 11");
        ProcessBuilder proceso = lanzador.construirProceso();
        assertEquals(List.of("cmd", "/c", "start", "\"ADA - Menú consola\"", "cmd", "/k",
                "\"chcp 65001 >nul & \"C:\\Program Files\\Java\\jdk-17\\bin\\java\" -cp "
                        + "\"C:\\work Space\\ADA\\target\\classes;C:\\m2\\dotenv-java.jar\" "
                        + "com.ada.consola.AppConsola\""),
                proceso.command());
        assertEquals("cmd /c start \"ADA - Menú consola\" cmd /k \"chcp 65001 >nul & "
                        + "\"C:\\Program Files\\Java\\jdk-17\\bin\\java\" -cp "
                        + "\"C:\\work Space\\ADA\\target\\classes;C:\\m2\\dotenv-java.jar\" "
                        + "com.ada.consola.AppConsola\"",
                String.join(" ", proceso.command()));
        assertEquals(DIRECTORIO, proceso.directory());
    }

    @Test
    void sinArgumentosUsaElJavaElClasspathYElDirectorioDelServidor() {
        ProcessBuilder proceso = new LanzadorConsolaWindows().construirProceso();
        String interno = proceso.command().get(6);
        String java = System.getProperty("java.home") + "\\bin\\java";
        assertTrue(interno.contains("\"" + java + "\" -cp \"" + System.getProperty("java.class.path") + "\""),
                interno);
        assertEquals(new File(System.getProperty("user.dir")), proceso.directory());
    }

    @Test
    void soloWindowsEsSistemaSoportado() {
        assertTrue(new LanzadorConsolaWindows(JAVA_HOME, CLASSPATH, DIRECTORIO, "Windows 11").esSistemaSoportado());
        assertTrue(new LanzadorConsolaWindows(JAVA_HOME, CLASSPATH, DIRECTORIO, "Windows 10").esSistemaSoportado());
        assertFalse(new LanzadorConsolaWindows(JAVA_HOME, CLASSPATH, DIRECTORIO, "Linux").esSistemaSoportado());
        assertFalse(new LanzadorConsolaWindows(JAVA_HOME, CLASSPATH, DIRECTORIO, "Mac OS X").esSistemaSoportado());
    }
}
