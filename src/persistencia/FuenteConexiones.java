package persistencia;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * De dónde obtiene un repositorio sus conexiones JDBC. En producción se usa
 * {@link ConexionBaseDatos#obtenerConexion()}; los tests pasan una conexión dentro de una
 * transacción que se deshace (rollback) al terminar.
 *
 * <p>[Interfaz] interfaz funcional ({@code @FunctionalInterface}): tiene un solo método
 * abstracto, por eso se puede implementar con una lambda o una referencia a método como
 * {@code ConexionBaseDatos::obtenerConexion}.
 *
 * <p>[Patrón de diseño: Inyección de dependencias] es la dependencia que los repositorios JDBC
 * reciben por constructor, lo que permite cambiar la base real por una de prueba.
 */
@FunctionalInterface
public interface FuenteConexiones {

    /**
     * Abre una conexión; quien la pide debe cerrarla.
     *
     * @return conexión abierta
     * @throws SQLException si no se puede conectar con la base de datos
     */
    Connection abrir() throws SQLException;
}
