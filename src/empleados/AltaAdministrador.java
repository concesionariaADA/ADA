package empleados;

import java.sql.SQLException;

/**
 * Guarda un empleado nuevo con función ADMINISTRATIVA; está separada para poder probar las
 * reglas de {@link RegistroAdministrador} sin base de datos.
 *
 * <p>[Interfaz] interfaz funcional ({@code @FunctionalInterface}): en los tests se implementa con
 * una lambda; en producción con {@link AltaAdministradorJdbc}.
 *
 * <p>[Patrón de diseño: Inyección de dependencias] {@link RegistroAdministrador} la recibe por
 * constructor.
 */
@FunctionalInterface
public interface AltaAdministrador {

    /**
     * Inserta el empleado con función ADMINISTRATIVA.
     *
     * @param legajo   legajo del empleado (RN21)
     * @param nombre   nombre
     * @param apellido apellido
     * @param usuario  nombre de usuario para ingresar al {@code /admin}
     * @param hash     hash de la contraseña generado por {@code HashContrasena}; nunca una
     *                 contraseña en texto plano
     * @throws SQLException ante errores de la base de datos, incluidas las violaciones de clave
     *                      única (SQLState 23505)
     */
    void insertar(String legajo, String nombre, String apellido, String usuario, String hash) throws SQLException;
}
