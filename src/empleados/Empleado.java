package empleados;

/**
 * Un empleado tal como lo muestra el {@code /admin}: se identifica por su legajo (RN21), nunca
 * por su id interno. {@code nombreUsuario} es {@code null} para un vendedor (no tiene ingreso,
 * D05). Un empleado deshabilitado es uno con {@code baja} marcada (RN24): sigue en la base de
 * datos y se puede volver a habilitar. El hash de la contraseña nunca forma parte de él.
 *
 * <p>[Record] clase inmutable: Java genera el constructor, los accesores, {@code equals},
 * {@code hashCode} y {@code toString}.
 *
 * @param legajo        legajo del empleado (RN21)
 * @param nombre        nombre
 * @param apellido      apellido
 * @param funcion       función del empleado (RN04)
 * @param nombreUsuario nombre de usuario, o {@code null} para un vendedor
 * @param baja          {@code true} si está deshabilitado (baja lógica, RN24)
 */
public record Empleado(String legajo, String nombre, String apellido, FuncionEmpleado funcion,
                       String nombreUsuario, boolean baja) {

    /**
     * Indica si el empleado está habilitado; en el {@code /admin} se muestra como "Habilitado" o
     * "Deshabilitado".
     *
     * @return {@code true} si no está dado de baja
     */
    public boolean habilitado() {
        return !baja;
    }
}
