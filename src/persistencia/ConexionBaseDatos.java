// Paquete "persistencia": acceso a la base de datos PostgreSQL mediante JDBC.
package persistencia;

// Librería dotenv-java: lee las claves del archivo .env (y de las variables de entorno).
import io.github.cdimascio.dotenv.Dotenv;

// Interfaz JDBC que representa una conexión abierta con la base de datos.
import java.sql.Connection;
// Clase JDBC que elige el driver según la URL y abre la conexión.
import java.sql.DriverManager;
// Excepción verificada de JDBC para errores de conexión o de SQL.
import java.sql.SQLException;

/**
 * Abre conexiones JDBC con la base de datos PostgreSQL.
 *
 * <p>La configuración de la conexión se lee del archivo {@code .env} del proyecto (copiado de
 * {@code .env.example}); también se respetan las variables de entorno del sistema operativo con
 * el mismo nombre. Ningún valor está escrito en el código.
 *
 * <p><b>Cómo se conecta, paso a paso:</b>
 * <ol>
 *   <li>Al cargarse la clase se inicializa la constante {@code ENTORNO}: dotenv-java lee el
 *       archivo {@code .env} de la carpeta de trabajo; con {@code ignoreIfMissing()} no falla si
 *       el archivo no existe (por ejemplo, cuando los valores vienen de variables de entorno).</li>
 *   <li>{@link #obtenerUrl()} arma la URL JDBC
 *       {@code jdbc:postgresql://POSTGRES_HOST:POSTGRES_PORT/POSTGRES_DB}; el prefijo
 *       {@code jdbc:postgresql:} indica qué driver usar.</li>
 *   <li>{@link #obtenerConexion()} pasa esa URL, {@code POSTGRES_USER} y
 *       {@code POSTGRES_PASSWORD} a {@link DriverManager#getConnection(String, String, String)}.
 *       {@code DriverManager} encuentra el driver de PostgreSQL (dependencia del pom, registrado
 *       automáticamente por JDBC 4) y devuelve una {@link Connection} nueva.</li>
 *   <li>Manejo de errores: si falta una clave o está vacía, {@code leer} lanza
 *       {@link IllegalStateException} con un mensaje que explica cómo crear el {@code .env}; si la
 *       base no responde o las credenciales son incorrectas, el driver lanza
 *       {@link SQLException}, que se propaga a quien llamó.</li>
 * </ol>
 *
 * <p><b>Quién la usa:</b> los repositorios JDBC (por ejemplo {@code RepositorioCatalogoJdbc},
 * {@code CatalogoPublicoJdbc}, {@code HabilitacionMarcasJdbc}) reciben una
 * {@link FuenteConexiones} y, en producción, usan la referencia a método
 * {@code ConexionBaseDatos::obtenerConexion} como implementación de esa interfaz funcional; en
 * los tests se pasa otra fuente (una conexión dentro de una transacción que se deshace). Otros,
 * como {@code RepositorioCredencialesJdbc} y {@code AltaAdministradorJdbc}, llaman directamente a
 * {@link #obtenerConexion()} dentro de un try-with-resources que cierra la conexión.
 *
 * <p>[Patrón de diseño: Factory Method estático] {@link #obtenerConexion()} es un método de
 * fábrica estático: oculta cómo se crea la conexión y devuelve un objeto nuevo en cada llamada.
 * Es una clase utilitaria ({@code final}, constructor privado, solo miembros estáticos).
 * <b>No es un Singleton</b>: no guarda ni comparte una única conexión; cada llamada abre una
 * conexión distinta que el que la pidió debe cerrar. Lo único que se crea una sola vez es la
 * configuración {@code ENTORNO}.
 *
 * <p>No es POJO ni JavaBean: no tiene estado de instancia ni getters/setters.
 */
// Clase final con constructor privado: clase utilitaria que no se instancia ni se hereda.
public final class ConexionBaseDatos {

    // Configuración leída una sola vez al cargar la clase (static final), compartida por todas las llamadas.
    private static final Dotenv ENTORNO = Dotenv.configure()
            // No lanza error si no existe el archivo .env (se usarán las variables de entorno del sistema).
            .ignoreIfMissing()
            // Lee el .env y devuelve el objeto Dotenv con las claves cargadas.
            .load();

    // Constructor privado: impide crear instancias de esta clase utilitaria.
    private ConexionBaseDatos() {
    }

    /**
     * Devuelve una conexión nueva; quien llama debe cerrarla.
     *
     * @return conexión abierta a la base de datos configurada
     * @throws SQLException si no se puede abrir la conexión
     */
    // [Patrón de diseño: Factory Method estático] fabrica una Connection; propaga SQLException si la base falla.
    public static Connection obtenerConexion() throws SQLException {
        // DriverManager abre la conexión con la URL armada, el usuario y la contraseña leídos del .env.
        return DriverManager.getConnection(obtenerUrl(), leer("POSTGRES_USER"), leer("POSTGRES_PASSWORD"));
    }

    /**
     * Arma la URL JDBC con el host, el puerto y la base leídos de la configuración.
     *
     * @return URL JDBC, por ejemplo {@code jdbc:postgresql://localhost:5432/nombre_base}
     */
    // Arma la URL JDBC; visibilidad de paquete (sin modificador): solo accesible desde el paquete persistencia.
    static String obtenerUrl() {
        // Concatena protocolo jdbc:postgresql, host y puerto...
        return "jdbc:postgresql://" + leer("POSTGRES_HOST") + ":" + leer("POSTGRES_PORT")
                // ...y el nombre de la base de datos, por ejemplo jdbc:postgresql://localhost:5432/nombre_base.
                + "/" + leer("POSTGRES_DB");
    }

    // Lee una clave obligatoria de la configuración; privado: solo lo usa esta clase.
    private static String leer(String clave) {
        // Obtiene el valor del .env o de la variable de entorno con ese nombre (null si no existe).
        String valor = ENTORNO.get(clave);
        // Controla que la clave exista y no esté vacía.
        if (valor == null || valor.isBlank()) {
            // Falta la configuración: lanza una excepción no verificada con la instrucción para corregirlo.
            throw new IllegalStateException(
                    "Missing setting " + clave + ": copy .env.example to .env and fill it in.");
        }
        // Devuelve el valor leído.
        return valor;
    }
}
