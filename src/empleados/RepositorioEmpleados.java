package empleados;

import exception.DatoInvalidoException;

import java.util.List;
import java.util.Optional;

/**
 * Empleados de la tabla {@code empleado}, habilitados y deshabilitados por igual, buscados por
 * legajo. Los fallos de la base de datos se informan como {@link exception.PersistenciaException}.
 *
 * <p>[Interfaz] [Patrón de diseño: Repository/DAO] contrato que usa {@code ServicioEmpleados};
 * la implementación es {@link RepositorioEmpleadosJdbc}.
 *
 * <p>[Colecciones] el listado devuelve {@link List}; la búsqueda, {@link Optional}.
 */
public interface RepositorioEmpleados {

    /**
     * Lista los empleados de la función, o todos si es {@code null}, ordenados por apellido,
     * nombre y legajo.
     *
     * @param funcion función a filtrar, o {@code null} para todos
     * @return empleados encontrados (lista vacía si no hay)
     */
    List<Empleado> listar(FuncionEmpleado funcion);

    /**
     * Busca un empleado (habilitado o no) por su legajo.
     *
     * @param legajo legajo exacto
     * @return el empleado, o vacío si no existe
     */
    Optional<Empleado> buscarPorLegajo(String legajo);

    /**
     * Guarda un empleado nuevo.
     *
     * @param empleado       datos del empleado
     * @param hashContrasena hash de la contraseña, solo para un administrador; {@code null} para
     *                       un vendedor
     * @throws DatoInvalidoException si el legajo o el nombre de usuario ya están en uso
     */
    void insertar(Empleado empleado, String hashContrasena) throws DatoInvalidoException;

    /**
     * Guarda los cambios del empleado con el mismo legajo.
     *
     * @param empleado       datos nuevos (el legajo identifica al empleado)
     * @param hashContrasena hash de la nueva contraseña, o {@code null} para conservar la actual;
     *                       las credenciales de un vendedor siempre se borran
     * @return {@code false} si ningún empleado tiene ese legajo
     * @throws DatoInvalidoException si el nombre de usuario ya lo usa otro empleado
     */
    boolean actualizar(Empleado empleado, String hashContrasena) throws DatoInvalidoException;
}
