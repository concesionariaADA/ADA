package com.ada.empleados;

import com.ada.dominio.DatoInvalidoException;

import java.util.List;
import java.util.Optional;

/**
 * Employees of the {@code empleado} table, enabled and disabled alike, looked up by legajo.
 * Database failures surface as {@link com.ada.persistencia.PersistenciaException}.
 */
public interface RepositorioEmpleados {

    /** Employees of the función, or every employee when it is null, by apellido, nombre and legajo. */
    List<Empleado> listar(FuncionEmpleado funcion);

    Optional<Empleado> buscarPorLegajo(String legajo);

    /**
     * Saves a new employee.
     *
     * @param hashContrasena password hash, only for an administrator; null for a seller
     * @throws DatoInvalidoException if the legajo or the user name is already taken
     */
    void insertar(Empleado empleado, String hashContrasena) throws DatoInvalidoException;

    /**
     * Saves the changes of the employee with the same legajo.
     *
     * @param hashContrasena new password hash, or null to keep the current one; a seller's
     *                       credentials are always cleared
     * @return false when no employee has the legajo
     * @throws DatoInvalidoException if the user name is already taken by another employee
     */
    boolean actualizar(Empleado empleado, String hashContrasena) throws DatoInvalidoException;
}
