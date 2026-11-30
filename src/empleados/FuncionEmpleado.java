package empleados;

import modelo.Descriptible;

/**
 * Función de un empleado (RN04), guardada en {@code empleado.funcion}. En el {@code /admin} se
 * muestra como "Vendedor" y "Administrador".
 *
 * <p>[Enum] [Interfaz] [Polimorfismo] implementa {@link Descriptible} y sobrescribe
 * {@link #getDescripcion()} para dar el texto que ve el usuario.
 */
public enum FuncionEmpleado implements Descriptible {

    /** Vendedor: gestiona las ventas (RN05); no tiene ingreso al /admin (D05). */
    VENTA("Vendedor"),
    /** Administrador: ingresa al /admin con nombre de usuario y contraseña (RN19). */
    ADMINISTRATIVA("Administrador");

    /** Texto que se muestra al usuario. */
    private final String descripcion;

    /**
     * Constructor del enum (implícitamente privado).
     *
     * @param descripcion texto que se muestra al usuario
     */
    FuncionEmpleado(String descripcion) {
        this.descripcion = descripcion;
    }

    /**
     * Devuelve el texto que se muestra al usuario.
     *
     * @return "Vendedor" o "Administrador"
     */
    @Override
    public String getDescripcion() {
        return descripcion;
    }
}
