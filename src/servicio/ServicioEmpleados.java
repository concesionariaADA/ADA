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
 * Business layer of the employees managed from the {@code /admin}: alta, edición and lookup
 * by legajo (RN21). An employee is never deleted: it is enabled or disabled through its logical
 * baja (RN24), set in the edit. A seller has no credentials (D05); an administrator always has a
 * user name and a password (RN19), hashed with {@link HashContrasena}. Rule violations are
 * reported with {@link DatoInvalidoException}, whose message is ready to show and whose field
 * names the form input.
 */
public class ServicioEmpleados {

    /** Shortest accepted password, as in the console command that creates administrators. */
    public static final int LONGITUD_MINIMA_CONTRASENA = RegistroAdministrador.LONGITUD_MINIMA;

    public static final String ERROR_LEGAJO_REPETIDO = "Ya existe un empleado con ese legajo.";
    public static final String ERROR_USUARIO_REPETIDO = "Ya existe un empleado con ese usuario.";
    public static final String ERROR_PROPIA_BAJA = "No puede deshabilitarse a sí mismo.";
    public static final String ERROR_PROPIA_FUNCION = "No puede cambiar su propia función.";
    public static final String ERROR_PROPIO_USUARIO = "No puede cambiar su propio usuario.";

    private static final Pattern LEGAJO = Pattern.compile("[A-Za-z0-9-]{1,20}");
    private static final Pattern USUARIO = Pattern.compile("\\S{1,40}");
    private static final int LONGITUD_MAXIMA_NOMBRE = 60;

    private final RepositorioEmpleados repositorio;

    public ServicioEmpleados(RepositorioEmpleados repositorio) {
        this.repositorio = Objects.requireNonNull(repositorio);
    }

    /** Employees of the función (every employee when null), enabled and disabled alike. */
    public List<Empleado> listar(FuncionEmpleado funcion) {
        return repositorio.listar(funcion);
    }

    /**
     * @throws DatoInvalidoException        if the legajo is blank
     * @throws EmpleadoNoEncontradoException if no employee has it
     */
    public Empleado buscarPorLegajo(String legajo) throws ExcepcionNegocio {
        String normalizado = legajo == null ? "" : legajo.trim();
        if (normalizado.isEmpty()) {
            throw new DatoInvalidoException("legajo", "El legajo es obligatorio.");
        }
        return repositorio.buscarPorLegajo(normalizado)
                .orElseThrow(() -> new EmpleadoNoEncontradoException(normalizado));
    }

    /**
     * Registers a new, enabled employee. An administrator needs a user name and a password typed
     * twice; a seller's user name and password are ignored. Both password arrays are wiped.
     *
     * @throws DatoInvalidoException if a field is invalid or the legajo or user name is taken
     */
    public Empleado registrar(String legajo, String nombre, String apellido, FuncionEmpleado funcion,
                              String nombreUsuario, char[] contrasena, char[] confirmacion)
            throws DatoInvalidoException {
        try {
            String legajoValido = validarLegajo(legajo);
            Empleado empleado = armar(legajoValido, nombre, apellido, funcion, nombreUsuario, false);
            String hash = null;
            if (funcion == FuncionEmpleado.ADMINISTRATIVA) {
                hash = hash(contrasena, confirmacion, true);
            }
            repositorio.insertar(empleado, hash);
            return empleado;
        } finally {
            borrar(contrasena, confirmacion);
        }
    }

    /**
     * Saves the changes of the employee with the legajo, which cannot change. {@code habilitado}
     * false gives it the logical baja, true takes it away. An administrator's password is only
     * changed when one is typed; it is required when a seller becomes an administrator. The
     * logged-in administrator cannot disable themself nor change their own función or user name,
     * so nobody locks themself out of the {@code /admin}. Both password arrays are wiped.
     *
     * @param usuarioSesion user name of the logged-in administrator
     * @throws EmpleadoNoEncontradoException if no employee has the legajo
     * @throws DatoInvalidoException         if a field is invalid or the user name is taken
     */
    public Empleado modificar(String legajo, String nombre, String apellido, FuncionEmpleado funcion,
                              String nombreUsuario, boolean habilitado, char[] contrasena, char[] confirmacion,
                              String usuarioSesion) throws ExcepcionNegocio {
        try {
            Empleado actual = buscarPorLegajo(legajo);
            boolean esElMismo = actual.nombreUsuario() != null && actual.nombreUsuario().equals(usuarioSesion);
            if (esElMismo && !habilitado) {
                throw new DatoInvalidoException("habilitado", ERROR_PROPIA_BAJA);
            }
            if (esElMismo && funcion != actual.funcion()) {
                throw new DatoInvalidoException("funcion", ERROR_PROPIA_FUNCION);
            }
            // The session knows the administrator by user name: renaming oneself would make the
            // next edit no longer recognize them, and they could then disable themself.
            if (esElMismo && !actual.nombreUsuario().equals(nombreUsuario == null ? null : nombreUsuario.trim())) {
                throw new DatoInvalidoException("nombreUsuario", ERROR_PROPIO_USUARIO);
            }
            Empleado empleado = armar(actual.legajo(), nombre, apellido, funcion, nombreUsuario, !habilitado);
            String hash = null;
            if (funcion == FuncionEmpleado.ADMINISTRATIVA) {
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

    /** Checks the common fields; a seller gets no user name. */
    private static Empleado armar(String legajo, String nombre, String apellido, FuncionEmpleado funcion,
                                  String nombreUsuario, boolean baja) throws DatoInvalidoException {
        String nombreValido = texto(nombre, "nombre", "El nombre es obligatorio.");
        String apellidoValido = texto(apellido, "apellido", "El apellido es obligatorio.");
        if (funcion == null) {
            throw new DatoInvalidoException("funcion", "Elija la función: Vendedor o Administrador.");
        }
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
     * Hash of the typed password, or null when it may be left empty to keep the current one.
     *
     * @param obligatoria true when there is no current password to keep
     */
    private static String hash(char[] contrasena, char[] confirmacion, boolean obligatoria)
            throws DatoInvalidoException {
        boolean vacia = contrasena == null || contrasena.length == 0;
        boolean confirmacionVacia = confirmacion == null || confirmacion.length == 0;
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
        return HashContrasena.generar(contrasena);
    }

    private static void borrar(char[] contrasena, char[] confirmacion) {
        if (contrasena != null) {
            Arrays.fill(contrasena, '\0');
        }
        if (confirmacion != null) {
            Arrays.fill(confirmacion, '\0');
        }
    }
}
