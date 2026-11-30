package web;

import empleados.CredencialEmpleado;
import empleados.RepositorioCredenciales;

import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

/**
 * Reglas del login de admin (Issue #3, RN19): solo un empleado ADMINISTRATIVA activo con la
 * contraseña correcta obtiene una sesión. Un usuario incorrecto y una contraseña incorrecta son
 * indistinguibles para quien llama, incluso en el tiempo de respuesta.
 *
 * <p>[Seguridad] verifica la contraseña con {@link HashContrasena} (PBKDF2) y abre la sesión en
 * {@link AlmacenSesiones}. [Patrón de diseño: Inyección de dependencias] recibe el repositorio de
 * credenciales y el almacén de sesiones por constructor.
 */
public final class ServicioAutenticacion {

    /**
     * Hash que se verifica cuando el usuario no existe, para que ese caso cueste el mismo trabajo
     * PBKDF2 que una contraseña incorrecta. Se arma una sola vez, al cargarse la clase, a partir de
     * una contraseña aleatoria descartable que nadie conoce.
     */
    private static final String HASH_FICTICIO = HashContrasena.generar(
            UUID.randomUUID().toString().toCharArray());

    /** Busca las credenciales de los empleados administrativos activos. */
    private final RepositorioCredenciales repositorio;
    /** Sesiones abiertas en memoria. */
    private final AlmacenSesiones sesiones;

    /**
     * Crea el servicio.
     *
     * @param repositorio repositorio de credenciales de empleados
     * @param sesiones    almacén de sesiones
     */
    public ServicioAutenticacion(RepositorioCredenciales repositorio, AlmacenSesiones sesiones) {
        this.repositorio = repositorio;
        this.sesiones = sesiones;
    }

    /**
     * Verifica las credenciales y, si son válidas, abre una sesión.
     *
     * @param usuario    nombre de usuario ingresado
     * @param contrasena contraseña ingresada
     * @return el token de la nueva sesión, o vacío cuando el usuario o la contraseña son incorrectos
     * @throws SQLException cuando falla la búsqueda del empleado
     */
    public Optional<String> iniciarSesion(String usuario, char[] contrasena) throws SQLException {
        Optional<CredencialEmpleado> credencial = repositorio.buscarAdministrativoActivo(usuario);
        // Si el usuario no existe se verifica contra el hash ficticio: mismo costo, mismo resultado.
        String hash = credencial.map(CredencialEmpleado::hashContrasena).orElse(HASH_FICTICIO);
        boolean valida = HashContrasena.verificar(contrasena, hash);
        if (!valida || credencial.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(sesiones.crear(credencial.get().nombreUsuario()));
    }

    /**
     * Devuelve el usuario de una sesión vigente (y la renueva), o vacío.
     *
     * @param token token de la cookie de sesión
     * @return el nombre de usuario, o {@link Optional#empty()} si la sesión no existe o venció
     */
    public Optional<String> usuarioDeSesion(String token) {
        return sesiones.usuarioDe(token);
    }

    /**
     * Cierra la sesión, si existe.
     *
     * @param token token de la cookie de sesión
     */
    public void cerrarSesion(String token) {
        sesiones.invalidar(token);
    }
}
