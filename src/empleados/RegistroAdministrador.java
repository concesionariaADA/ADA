package empleados;

import web.HashContrasena;

import java.sql.SQLException;
import java.util.Arrays;

/**
 * Reglas para crear un administrador (RN04, RN19), independientes de la consola y de la base de
 * datos: datos obligatorios, confirmación y longitud mínima de la contraseña, hash PBKDF2 y
 * resultados claros ante un legajo o un nombre de usuario repetido.
 *
 * <p>[Capa de negocio] no lee ni muestra nada: devuelve un {@link Resultado} y la consola
 * ({@link CrearAdministrador}) decide cómo mostrarlo (separación "Diseño vs. Negocio").
 *
 * <p>[Patrón de diseño: Inyección de dependencias] recibe el {@link AltaAdministrador} por
 * constructor; en los tests es una lambda sin base de datos.
 *
 * <p>[Excepciones] traduce la violación de clave única (SQLState 23505) a un resultado; las
 * demás {@link SQLException} se propagan.
 */
public final class RegistroAdministrador {

    /** Longitud mínima de la contraseña, en caracteres. */
    public static final int LONGITUD_MINIMA = 8;

    /** SQLState de una violación de restricción única. */
    private static final String VIOLACION_UNICA = "23505";

    /**
     * Resultado de {@link #registrar}, con el mensaje que se le muestra al operador.
     *
     * <p>[Enum] cada constante guarda su propio mensaje.
     */
    public enum Resultado {
        /** El administrador se guardó. */
        CREADO("Administrador creado."),
        /** Falta un dato obligatorio o el usuario tiene espacios. */
        DATOS_INVALIDOS("Legajo, nombre, apellido y usuario son obligatorios; el usuario no puede tener espacios."),
        /** La contraseña y su confirmación no coinciden. */
        CONTRASENAS_DISTINTAS("Las contraseñas no coinciden."),
        /** La contraseña tiene menos de {@link #LONGITUD_MINIMA} caracteres. */
        CONTRASENA_CORTA("La contraseña debe tener al menos " + LONGITUD_MINIMA + " caracteres."),
        /** Ya existe un empleado con ese legajo. */
        LEGAJO_DUPLICADO("Ya existe un empleado con ese legajo."),
        /** Ya existe un empleado con ese nombre de usuario. */
        USUARIO_DUPLICADO("Ya existe un empleado con ese nombre de usuario."),
        /** Clave única violada sin poder identificar cuál. */
        DUPLICADO("Ya existe un empleado con ese legajo o nombre de usuario.");

        /** Mensaje para el operador. */
        private final String mensaje;

        /**
         * Constructor del enum.
         *
         * @param mensaje mensaje para el operador
         */
        Resultado(String mensaje) {
            this.mensaje = mensaje;
        }

        /**
         * Devuelve el mensaje para el operador.
         *
         * @return el mensaje
         */
        public String mensaje() {
            return mensaje;
        }

        /**
         * Indica si el registro salió bien.
         *
         * @return {@code true} solo para {@link #CREADO}
         */
        public boolean exitoso() {
            return this == CREADO;
        }
    }

    /** Dónde se guarda el administrador (inyectado por el constructor). */
    private final AltaAdministrador alta;

    /**
     * Crea el registro con el alta indicada.
     *
     * @param alta dónde se guarda el administrador
     */
    public RegistroAdministrador(AltaAdministrador alta) {
        this.alta = alta;
    }

    /**
     * Valida los datos e inserta el administrador. Los dos arreglos de contraseña se borran
     * antes de terminar, cualquiera sea el resultado.
     *
     * @param legajo       legajo (RN21)
     * @param nombre       nombre
     * @param apellido     apellido
     * @param usuario      nombre de usuario, sin espacios
     * @param contrasena   contraseña
     * @param confirmacion la contraseña repetida
     * @return el resultado del registro
     * @throws SQLException ante errores de la base de datos distintos de un legajo o usuario
     *                      repetido
     */
    public Resultado registrar(String legajo, String nombre, String apellido, String usuario,
                               char[] contrasena, char[] confirmacion) throws SQLException {
        try {
            // Datos obligatorios; el usuario no puede tener ningún espacio (se revisa cada carácter).
            if (vacio(legajo) || vacio(nombre) || vacio(apellido) || vacio(usuario)
                    || usuario.codePoints().anyMatch(Character::isWhitespace)) {
                return Resultado.DATOS_INVALIDOS;
            }
            if (contrasena == null || confirmacion == null || !Arrays.equals(contrasena, confirmacion)) {
                return Resultado.CONTRASENAS_DISTINTAS;
            }
            if (contrasena.length < LONGITUD_MINIMA) {
                return Resultado.CONTRASENA_CORTA;
            }
            // Solo se guarda el hash PBKDF2 (con sal), nunca la contraseña en texto plano.
            String hash = HashContrasena.generar(contrasena);
            try {
                alta.insertar(legajo.trim(), nombre.trim(), apellido.trim(), usuario, hash);
            } catch (SQLException e) {
                // Un duplicado se convierte en resultado; cualquier otro error se relanza.
                if (!VIOLACION_UNICA.equals(e.getSQLState())) {
                    throw e;
                }
                return duplicado(e.getMessage());
            }
            return Resultado.CREADO;
        } finally {
            // finally: se ejecuta siempre, así la contraseña no queda en memoria.
            borrar(contrasena);
            borrar(confirmacion);
        }
    }

    /**
     * Identifica qué restricción única se violó, por su nombre en el esquema.
     *
     * @param mensaje mensaje de la {@link SQLException}
     * @return {@link Resultado#LEGAJO_DUPLICADO}, {@link Resultado#USUARIO_DUPLICADO} o
     *         {@link Resultado#DUPLICADO}
     */
    private static Resultado duplicado(String mensaje) {
        if (mensaje != null && mensaje.contains("uk_empleado_legajo")) {
            return Resultado.LEGAJO_DUPLICADO;
        }
        if (mensaje != null && mensaje.contains("uk_empleado_nombre_usuario")) {
            return Resultado.USUARIO_DUPLICADO;
        }
        return Resultado.DUPLICADO;
    }

    /**
     * Indica si el texto falta o está en blanco.
     *
     * @param valor texto a revisar
     * @return {@code true} si es {@code null} o solo tiene espacios
     */
    private static boolean vacio(String valor) {
        return valor == null || valor.isBlank();
    }

    /**
     * Sobrescribe el arreglo con caracteres nulos para no dejar la contraseña en memoria.
     *
     * @param valor arreglo a borrar, o {@code null}
     */
    private static void borrar(char[] valor) {
        if (valor != null) {
            Arrays.fill(valor, '\0');
        }
    }
}
