package com.ada.empleados;

import com.ada.dominio.ExcepcionNegocio;

/** No employee has the legajo. */
public class EmpleadoNoEncontradoException extends ExcepcionNegocio {

    private static final long serialVersionUID = 1L;

    public EmpleadoNoEncontradoException(String legajo) {
        super("No existe un empleado con legajo " + legajo + ".");
    }
}
