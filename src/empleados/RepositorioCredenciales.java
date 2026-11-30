package empleados;

import java.sql.SQLException;
import java.util.Optional;

/**
 * Busca los empleados que pueden ingresar al Backoffice ({@code /admin}).
 *
 * <p>[Interfaz] interfaz funcional; la implementación real es
 * {@link RepositorioCredencialesJdbc}.
 */
@FunctionalInterface
public interface RepositorioCredenciales {

    /**
     * Busca las credenciales del empleado ADMINISTRATIVA activo ({@code baja = false}) con ese
     * nombre de usuario exacto (RN19, RN04). Nunca devuelve vendedores (VENTA): su ingreso está
     * pendiente (D05).
     *
     * @param nombreUsuario nombre de usuario ingresado
     * @return las credenciales, o vacío si no hay un administrador activo con ese usuario
     * @throws SQLException si falla la base de datos
     */
    Optional<CredencialEmpleado> buscarAdministrativoActivo(String nombreUsuario) throws SQLException;
}
