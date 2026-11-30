package empleados;

/**
 * Datos de ingreso de un empleado: id, nombre de usuario y hash de la contraseña guardado.
 * Nunca contiene una contraseña en texto plano.
 *
 * <p>[Record] clase inmutable: Java genera el constructor, los accesores, {@code equals} y
 * {@code hashCode}; solo se sobrescribe {@link #toString()}.
 *
 * @param id             id interno del empleado
 * @param nombreUsuario  nombre de usuario con el que ingresa al {@code /admin}
 * @param hashContrasena hash PBKDF2 de la contraseña
 */
public record CredencialEmpleado(int id, String nombreUsuario, String hashContrasena) {

    /**
     * Deja el hash fuera de los logs y de los mensajes de error.
     *
     * @return texto con el id y el nombre de usuario, sin el hash
     */
    @Override
    public String toString() {
        return "CredencialEmpleado[id=" + id + ", nombreUsuario=" + nombreUsuario + "]";
    }
}
