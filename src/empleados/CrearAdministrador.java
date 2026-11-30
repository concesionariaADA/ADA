package empleados;

import java.io.Console;
import java.io.PrintStream;
import java.sql.SQLException;

/**
 * Comando de consola que crea un administrador (un empleado ADMINISTRATIVA), necesario para el
 * primer ingreso al {@code /admin} mientras no exista la pantalla de empleados (#4).
 *
 * <p>Uso: {@code CrearAdministrador <legajo> <nombre> <apellido> <usuario>}. La contraseña se
 * escribe dos veces sin eco, así nunca aparece en los argumentos, en el historial de la terminal
 * ni en la salida.
 *
 * <p>[Capa de presentación: consola] solo lee los datos y muestra el resultado; las reglas están
 * en {@link RegistroAdministrador} (separación "Diseño vs. Negocio").
 *
 * <p>[Patrón de diseño: Inyección de dependencias] {@link #ejecutar} recibe el lector de
 * contraseñas, el alta y las salidas como parámetros, para poder probarlo sin terminal ni base.
 *
 * <p>[Excepciones] captura {@link SQLException} e {@link IllegalStateException} y las convierte
 * en mensajes claros, sin stack traces.
 */
public final class CrearAdministrador {

    /**
     * Lee una contraseña sin eco; en producción, {@link Console#readPassword}.
     *
     * <p>[Interfaz] interfaz funcional: se implementa con una lambda.
     */
    @FunctionalInterface
    interface LectorContrasena {
        /**
         * Muestra el mensaje y lee la contraseña.
         *
         * @param mensaje texto que se le muestra al operador
         * @return la contraseña como arreglo de caracteres (se puede borrar después de usarla)
         */
        char[] leer(String mensaje);
    }

    /** Mensaje de uso cuando los argumentos no son los cuatro esperados. */
    private static final String USO = "Uso: CrearAdministrador <legajo> <nombre> <apellido> <usuario>";

    /** Constructor privado: la clase solo tiene métodos estáticos. */
    private CrearAdministrador() {
    }

    /**
     * Punto de entrada: arma las dependencias reales y termina el proceso con el código de
     * salida de {@link #ejecutar}.
     *
     * @param args legajo, nombre, apellido y usuario
     */
    public static void main(String[] args) {
        // System.console() es null si no hay terminal interactiva (IDE o entrada redirigida).
        Console consola = System.console();
        LectorContrasena lector = consola == null ? null : mensaje -> consola.readPassword("%s", mensaje);
        System.exit(ejecutar(args, lector, new AltaAdministradorJdbc(), System.out, System.err));
    }

    /**
     * Ejecuta el comando y devuelve el código de salida: 0 si se creó el administrador, 1 en
     * cualquier otro caso. Los errores se informan como mensajes simples, nunca como stack
     * traces.
     *
     * @param args    legajo, nombre, apellido y usuario
     * @param lector  lector de contraseñas, o {@code null} si no hay terminal interactiva
     * @param alta    dónde se guarda el administrador
     * @param salida  salida para el mensaje de éxito
     * @param errores salida para los mensajes de error
     * @return 0 si se creó el administrador; 1 si no
     */
    static int ejecutar(String[] args, LectorContrasena lector, AltaAdministrador alta,
                        PrintStream salida, PrintStream errores) {
        if (args == null || args.length != 4) {
            errores.println(USO);
            return 1;
        }
        if (lector == null) {
            errores.println("No hay una terminal interactiva para leer la contraseña."
                    + " Ejecutá este comando desde una terminal (no desde el IDE ni con la entrada redirigida).");
            return 1;
        }
        // Se pide dos veces para confirmar; RegistroAdministrador compara y luego borra ambos arreglos.
        char[] contrasena = lector.leer("Contraseña: ");
        char[] confirmacion = lector.leer("Repetí la contraseña: ");
        try {
            RegistroAdministrador.Resultado resultado = new RegistroAdministrador(alta)
                    .registrar(args[0], args[1], args[2], args[3], contrasena, confirmacion);
            if (resultado.exitoso()) {
                salida.println(resultado.mensaje());
                return 0;
            }
            errores.println(resultado.mensaje());
            return 1;
        } catch (SQLException e) {
            errores.println("No se pudo guardar el administrador en la base de datos (SQLState "
                    + e.getSQLState() + "). Verificá que la base esté levantada y el .env configurado.");
            return 1;
        } catch (IllegalStateException e) {
            // ConexionBaseDatos informa así una clave faltante del .env.
            errores.println(e.getMessage());
            return 1;
        }
    }
}
