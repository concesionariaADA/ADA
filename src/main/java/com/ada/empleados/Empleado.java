package com.ada.empleados;

/**
 * An employee as the {@code /admin} shows it: identified by its legajo (RN21), never by its
 * internal id. {@code nombreUsuario} is null for a seller (no login, D05). A disabled employee
 * is one with {@code baja} set (RN24): it stays in the database and can be enabled again.
 * The password hash is never part of it.
 */
public record Empleado(String legajo, String nombre, String apellido, FuncionEmpleado funcion,
                       String nombreUsuario, boolean baja) {

    /** "Habilitado" or "Deshabilitado": the label of {@code baja} in the {@code /admin}. */
    public boolean habilitado() {
        return !baja;
    }
}
