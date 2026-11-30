package com.ada.empleados;

import com.ada.dominio.Descriptible;

/**
 * Función of an employee (RN04), stored in {@code empleado.funcion}. Shown in the
 * {@code /admin} as "Vendedor" and "Administrador".
 */
public enum FuncionEmpleado implements Descriptible {

    /** Seller: manages sales (RN05); has no /admin login (D05). */
    VENTA("Vendedor"),
    /** Administrator: logs in to /admin with a user name and password (RN19). */
    ADMINISTRATIVA("Administrador");

    private final String descripcion;

    FuncionEmpleado(String descripcion) {
        this.descripcion = descripcion;
    }

    @Override
    public String getDescripcion() {
        return descripcion;
    }
}
