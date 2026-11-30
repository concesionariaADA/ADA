package servicio;

import empleados.Empleado;
import empleados.FuncionEmpleado;
import empleados.RegistroAdministrador;
import empleados.RepositorioEmpleados;
import exception.EmpleadoNoEncontradoException;

import web.HashContrasena;
import exception.DatoInvalidoException;
import exception.ExcepcionNegocio;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Capa de negocio de los empleados que se gestionan desde el {@code /admin}: alta, edición y
 * búsqueda por legajo (RN21). Un empleado nunca se borra: se habilita o deshabilita con su baja
 * lógica (RN24), que se define al editarlo. Un vendedor no tiene credenciales (D05); un
 * administrador siempre tiene nombre de usuario y contraseña (RN19), guardada como hash con
 * {@link HashContrasena}. Las violaciones de reglas se informan con
 * {@link DatoInvalidoException}, cuyo mensaje está listo para mostrar y cuyo campo indica el
 * dato del formulario.
 *
 * <p>[Capa de negocio] "Diseño vs. Negocio": esta clase no sabe nada de HTML, HTTP ni consola;
 * solo valida y aplica las reglas. La presentación (las pantallas del {@code /admin}) le pasa
 * los datos tal como se escribieron y muestra el mensaje de la excepción si algo no cumple.
 *
 * <p>[Patrón de diseño: Inyección de dependencias] recibe el {@link RepositorioEmpleados} por
 * constructor (en los tests, uno en memoria o con una transacción que se deshace).
 *
 * <p>[Excepciones] lanza las excepciones propias {@link DatoInvalidoException} y
 * {@link EmpleadoNoEncontradoException}, ambas subclases de {@link ExcepcionNegocio}.
 */
public class ServicioEmpleados {

    /** Contraseña más corta aceptada, la misma que en el comando de consola que crea administradores. */
    public static final int LONGITUD_MINIMA_CONTRASENA = RegistroAdministrador.LONGITUD_MINIMA;

    /** Mensaje cuando el legajo ya está en uso. */
    public static final String ERROR_LEGAJO_REPETIDO = "Ya existe un empleado con ese legajo.";
    /** Mensaje cuando el nombre de usuario ya está en uso. */
    public static final String ERROR_USUARIO_REPETIDO = "Ya existe un empleado con ese usuario.";
    /** Mensaje cuando el administrador conectado intenta deshabilitarse a sí mismo. */
    public static final String ERROR_PROPIA_BAJA = "No puede deshabilitarse a sí mismo.";
    /** Mensaje cuando el administrador conectado intenta cambiar su propia función. */
    public static final String ERROR_PROPIA_FUNCION = "No puede cambiar su propia función.";
    /** Mensaje cuando el administrador conectado intenta cambiar su propio usuario. */
    public static final String ERROR_PROPIO_USUARIO = "No puede cambiar su propio usuario.";

    // Legajo: de 1 a 20 letras, números o guiones (RN21).
    private static final Pattern LEGAJO = Pattern.compile("[A-Za-z0-9-]{1,20}");
    // Usuario: de 1 a 40 caracteres sin espacios (\S = cualquier carácter que no sea espacio).
    private static final Pattern USUARIO = Pattern.compile("\\S{1,40}");
    // Largo máximo de nombre y apellido.
    private static final int LONGITUD_MAXIMA_NOMBRE = 60;

    /** Acceso a los datos de empleados (inyectado por el constructor). */
    private final RepositorioEmpleados repositorio;

    /**
     * Crea el servicio con el repositorio indicado.
     *
     * @param repositorio acceso a los empleados
     * @throws NullPointerException si {@code repositorio} es {@code null}
     */
    public ServicioEmpleados(RepositorioEmpleados repositorio) {
        this.repositorio = Objects.requireNonNull(repositorio);
    }

    /**
     * Lista los empleados de la función (todos si es {@code null}), habilitados y deshabilitados
     * por igual.
     *
     * @param funcion función a filtrar, o {@code null}
     * @return empleados ordenados por apellido, nombre y legajo
     */
    public List<Empleado> listar(FuncionEmpleado funcion) {
        return repositorio.listar(funcion);
    }

    /**
     * Busca un empleado por su legajo, sin tener en cuenta los espacios alrededor.
     *
     * @param legajo legajo ingresado
     * @return el empleado encontrado
     * @throws DatoInvalidoException         si el legajo está vacío
     * @throws EmpleadoNoEncontradoException si ningún empleado lo tiene
     * @throws ExcepcionNegocio              tipo común de las dos anteriores
     */
    public Empleado buscarPorLegajo(String legajo) throws ExcepcionNegocio {
        String normalizado = legajo == null ? "" : legajo.trim();
        if (normalizado.isEmpty()) {
            throw new DatoInvalidoException("legajo", "El legajo es obligatorio.");
        }
        // orElseThrow: si el Optional está vacío, lanza la excepción que crea la lambda.
        return repositorio.buscarPorLegajo(normalizado)
                .orElseThrow(() -> new EmpleadoNoEncontradoException(normalizado));
    }

    /**
     * Registra un empleado nuevo y habilitado. Un administrador necesita nombre de usuario y la
     * contraseña escrita dos veces; para un vendedor se ignoran el usuario y la contraseña. Los
     * dos arreglos de contraseña se borran al terminar.
     *
     * @param legajo        legajo (RN21)
     * @param nombre        nombre
     * @param apellido      apellido
     * @param funcion       función (RN04)
     * @param nombreUsuario usuario (solo administradores)
     * @param contrasena    contraseña (solo administradores)
     * @param confirmacion  contraseña repetida
     * @return el empleado guardado
     * @throws DatoInvalidoException si un dato es inválido o el legajo o el usuario ya están en
     *                               uso
     */
    public Empleado registrar(String legajo, String nombre, String apellido, FuncionEmpleado funcion,
                              String nombreUsuario, char[] contrasena, char[] confirmacion)
            throws DatoInvalidoException {
        try {
            String legajoValido = validarLegajo(legajo);
            Empleado empleado = armar(legajoValido, nombre, apellido, funcion, nombreUsuario, false);
            // Solo el administrador tiene contraseña; para el vendedor el hash queda en null (D05).
            String hash = null;
            if (funcion == FuncionEmpleado.ADMINISTRATIVA) {
                hash = hash(contrasena, confirmacion, true);
            }
            repositorio.insertar(empleado, hash);
            return empleado;
        } finally {
            // Siempre, aunque haya error: no dejar la contraseña en memoria.
            borrar(contrasena, confirmacion);
        }
    }

    /**
     * Guarda los cambios del empleado con ese legajo, que no se puede cambiar. {@code habilitado}
     * en {@code false} le pone la baja lógica; en {@code true}, se la quita. La contraseña de un
     * administrador solo cambia cuando se escribe una; es obligatoria cuando un vendedor pasa a
     * ser administrador. El administrador conectado no puede deshabilitarse a sí mismo ni cambiar
     * su propia función o usuario, así nadie se deja afuera del {@code /admin}. Los dos arreglos
     * de contraseña se borran al terminar.
     *
     * @param legajo        legajo del empleado a modificar
     * @param nombre        nombre
     * @param apellido      apellido
     * @param funcion       función
     * @param nombreUsuario usuario (solo administradores)
     * @param habilitado    {@code false} para darlo de baja
     * @param contrasena    contraseña nueva, o vacía para conservar la actual
     * @param confirmacion  contraseña repetida
     * @param usuarioSesion nombre de usuario del administrador conectado
     * @return el empleado con los cambios
     * @throws EmpleadoNoEncontradoException si ningún empleado tiene el legajo
     * @throws DatoInvalidoException         si un dato es inválido o el usuario ya está en uso
     * @throws ExcepcionNegocio              tipo común de las dos anteriores
     */
    public Empleado modificar(String legajo, String nombre, String apellido, FuncionEmpleado funcion,
                              String nombreUsuario, boolean habilitado, char[] contrasena, char[] confirmacion,
                              String usuarioSesion) throws ExcepcionNegocio {
        try {
            Empleado actual = buscarPorLegajo(legajo);
            // ¿El empleado que se edita es el administrador que está usando el sistema?
            boolean esElMismo = actual.nombreUsuario() != null && actual.nombreUsuario().equals(usuarioSesion);
            if (esElMismo && !habilitado) {
                throw new DatoInvalidoException("habilitado", ERROR_PROPIA_BAJA);
            }
            if (esElMismo && funcion != actual.funcion()) {
                throw new DatoInvalidoException("funcion", ERROR_PROPIA_FUNCION);
            }
            // La sesión reconoce al administrador por su usuario: si se renombrara, la próxima
            // edición ya no lo reconocería y podría deshabilitarse a sí mismo.
            if (esElMismo && !actual.nombreUsuario().equals(nombreUsuario == null ? null : nombreUsuario.trim())) {
                throw new DatoInvalidoException("nombreUsuario", ERROR_PROPIO_USUARIO);
            }
            Empleado empleado = armar(actual.legajo(), nombre, apellido, funcion, nombreUsuario, !habilitado);
            String hash = null;
            if (funcion == FuncionEmpleado.ADMINISTRATIVA) {
                // Si antes era vendedor no tiene contraseña para conservar: es obligatoria.
                boolean eraVendedor = actual.funcion() != FuncionEmpleado.ADMINISTRATIVA;
                hash = hash(contrasena, confirmacion, eraVendedor);
            }
            if (!repositorio.actualizar(empleado, hash)) {
                throw new EmpleadoNoEncontradoException(actual.legajo());
            }
            return empleado;
        } finally {
            borrar(contrasena, confirmacion);
        }
    }

    /**
     * Valida el legajo: obligatorio y con el formato de {@code LEGAJO}.
     *
     * @param legajo legajo ingresado
     * @return el legajo sin espacios alrededor
     * @throws DatoInvalidoException si está vacío o tiene un formato inválido
     */
    private static String validarLegajo(String legajo) throws DatoInvalidoException {
        String valor = legajo == null ? "" : legajo.trim();
        if (valor.isEmpty()) {
            throw new DatoInvalidoException("legajo", "El legajo es obligatorio.");
        }
        if (!LEGAJO.matcher(valor).matches()) {
            throw new DatoInvalidoException("legajo",
                    "El legajo admite hasta 20 letras, números o guiones, sin espacios.");
        }
        return valor;
    }

    /**
     * Valida los datos comunes y arma el {@link Empleado}; un vendedor queda sin nombre de
     * usuario.
     *
     * @param legajo        legajo ya validado
     * @param nombre        nombre
     * @param apellido      apellido
     * @param funcion       función
     * @param nombreUsuario usuario (solo se usa para administradores)
     * @param baja          {@code true} si queda deshabilitado
     * @return el empleado armado
     * @throws DatoInvalidoException si algún dato no cumple las reglas
     */
    private static Empleado armar(String legajo, String nombre, String apellido, FuncionEmpleado funcion,
                                  String nombreUsuario, boolean baja) throws DatoInvalidoException {
        String nombreValido = texto(nombre, "nombre", "El nombre es obligatorio.");
        String apellidoValido = texto(apellido, "apellido", "El apellido es obligatorio.");
        if (funcion == null) {
            throw new DatoInvalidoException("funcion", "Elija la función: Vendedor o Administrador.");
        }
        // El usuario solo se valida y se guarda para un administrador (RN19); el vendedor queda en null.
        String usuario = null;
        if (funcion == FuncionEmpleado.ADMINISTRATIVA) {
            usuario = nombreUsuario == null ? "" : nombreUsuario.trim();
            if (usuario.isEmpty()) {
                throw new DatoInvalidoException("nombreUsuario", "El administrador necesita un usuario para entrar al sistema.");
            }
            if (!USUARIO.matcher(usuario).matches()) {
                throw new DatoInvalidoException("nombreUsuario", "El usuario admite hasta 40 caracteres, sin espacios.");
            }
        }
        return new Empleado(legajo, nombreValido, apellidoValido, funcion, usuario, baja);
    }

    /**
     * Valida un texto obligatorio (nombre o apellido) y su largo máximo.
     *
     * @param valor        texto ingresado
     * @param campo        nombre del campo del formulario, para el error
     * @param mensajeVacio mensaje si está vacío
     * @return el texto sin espacios alrededor
     * @throws DatoInvalidoException si está vacío o es demasiado largo
     */
    private static String texto(String valor, String campo, String mensajeVacio) throws DatoInvalidoException {
        String limpio = valor == null ? "" : valor.trim();
        if (limpio.isEmpty()) {
            throw new DatoInvalidoException(campo, mensajeVacio);
        }
        if (limpio.length() > LONGITUD_MAXIMA_NOMBRE) {
            throw new DatoInvalidoException(campo, "Admite hasta " + LONGITUD_MAXIMA_NOMBRE + " caracteres.");
        }
        return limpio;
    }

    /**
     * Calcula el hash de la contraseña escrita, o devuelve {@code null} cuando puede dejarse vacía
     * para conservar la actual.
     *
     * @param contrasena   contraseña escrita
     * @param confirmacion contraseña repetida
     * @param obligatoria  {@code true} cuando no hay una contraseña actual para conservar
     * @return el hash PBKDF2, o {@code null} si se conserva la actual
     * @throws DatoInvalidoException si falta, es corta o no coincide con la confirmación
     */
    private static String hash(char[] contrasena, char[] confirmacion, boolean obligatoria)
            throws DatoInvalidoException {
        boolean vacia = contrasena == null || contrasena.length == 0;
        boolean confirmacionVacia = confirmacion == null || confirmacion.length == 0;
        // Ambas vacías y no obligatoria: se conserva el hash actual (el UPDATE usa COALESCE).
        if (vacia && confirmacionVacia && !obligatoria) {
            return null;
        }
        if (vacia) {
            throw new DatoInvalidoException("contrasena", "El administrador necesita una contraseña.");
        }
        if (contrasena.length < LONGITUD_MINIMA_CONTRASENA) {
            throw new DatoInvalidoException("contrasena",
                    "La contraseña debe tener al menos " + LONGITUD_MINIMA_CONTRASENA + " caracteres.");
        }
        if (!Arrays.equals(contrasena, confirmacion)) {
            throw new DatoInvalidoException("confirmacion", "Las contraseñas no coinciden.");
        }
        // Hash PBKDF2 con sal: la contraseña nunca se guarda en texto plano.
        return HashContrasena.generar(contrasena);
    }

    /**
     * Sobrescribe los dos arreglos con caracteres nulos para no dejar la contraseña en memoria.
     *
     * @param contrasena   arreglo a borrar, o {@code null}
     * @param confirmacion arreglo a borrar, o {@code null}
     */
    private static void borrar(char[] contrasena, char[] confirmacion) {
        if (contrasena != null) {
            Arrays.fill(contrasena, '\0');
        }
        if (confirmacion != null) {
            Arrays.fill(confirmacion, '\0');
        }
    }
}
