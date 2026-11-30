package consola;

import persistencia.CatalogoVehiculosJdbc;
import persistencia.RepositorioVehiculosJdbc;
import servicio.ServicioStock;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/**
 * Punto de entrada del menú de consola: conecta la capa de negocio con la base de datos
 * PostgreSQL configurada en {@code .env} (la misma que usa la web) y ejecuta
 * {@link MenuConsola} en la terminal, leyendo y escribiendo en UTF-8.
 *
 * <p>[Capa de presentación: consola] "Diseño vs. Negocio": aquí solo se arman los objetos; las
 * reglas están en {@link ServicioStock} y el acceso a datos en los repositorios JDBC.
 *
 * <p>[Patrón de diseño: Inyección de dependencias] es la "raíz de composición": crea los
 * repositorios JDBC, se los pasa por constructor a {@link ServicioStock}, y este y la entrada y
 * salida estándar a {@link MenuConsola}.
 *
 * <p>[Excepciones] captura {@link IllegalStateException} (falta configuración del {@code .env})
 * para mostrar un mensaje claro en lugar de un stack trace.
 */
public final class AppConsola {

    /** Constructor privado: la clase solo tiene el método {@code main}. */
    private AppConsola() {
    }

    /**
     * Ejecuta el menú de consola del stock hasta que el usuario sale.
     *
     * @param args no se usan
     */
    public static void main(String[] args) {
        // Salida estándar en UTF-8 con autoflush, para que los acentos y los símbolos ⚠ ✔ se vean bien.
        PrintStream salida = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
        ServicioStock servicio = new ServicioStock(new RepositorioVehiculosJdbc(), new CatalogoVehiculosJdbc());
        try {
            new MenuConsola(servicio, System.in, salida).ejecutar();
        } catch (IllegalStateException e) {
            // Falta configuración de la base de datos: se explica en lugar de mostrar un stack trace.
            salida.println("⚠ No se pudo conectar a la base de datos: " + e.getMessage());
            System.exit(1);
        }
    }
}
