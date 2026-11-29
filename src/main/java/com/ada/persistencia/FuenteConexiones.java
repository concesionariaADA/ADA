package com.ada.persistencia;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Where a repository gets its JDBC connections. Production uses
 * {@link ConexionBaseDatos#obtenerConexion()}; tests pass a connection inside a transaction
 * that is rolled back.
 */
@FunctionalInterface
public interface FuenteConexiones {

    /** Opens a connection; the caller closes it. */
    Connection abrir() throws SQLException;
}
