package com.ada.catalogo;

import com.ada.persistencia.ConexionBaseDatos;
import com.ada.persistencia.FuenteConexiones;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Objects;

/** {@link HabilitacionMarcas} with plain JDBC: each change is one single {@code UPDATE}. */
public final class HabilitacionMarcasJdbc implements HabilitacionMarcas {

    private static final String HABILITAR =
            "UPDATE marca SET habilitada = true, logo_ruta = ? WHERE id = ? AND NOT baja";
    private static final String DESHABILITAR = "UPDATE marca SET habilitada = false WHERE id = ? AND NOT baja";
    private static final String CAMBIAR_LOGO =
            "UPDATE marca SET logo_ruta = ? WHERE id = ? AND habilitada AND NOT baja";

    private final FuenteConexiones fuente;

    public HabilitacionMarcasJdbc(FuenteConexiones fuente) {
        this.fuente = fuente;
    }

    /** Uses the database configured in {@code .env}. */
    public HabilitacionMarcasJdbc() {
        this(ConexionBaseDatos::obtenerConexion);
    }

    @Override
    public boolean habilitar(int marcaId, String logoRuta) throws SQLException {
        return actualizar(HABILITAR, Objects.requireNonNull(logoRuta), marcaId);
    }

    @Override
    public boolean deshabilitar(int marcaId) throws SQLException {
        return actualizar(DESHABILITAR, null, marcaId);
    }

    @Override
    public boolean cambiarLogo(int marcaId, String logoRuta) throws SQLException {
        return actualizar(CAMBIAR_LOGO, Objects.requireNonNull(logoRuta), marcaId);
    }

    /** Runs the update with the optional logo first and the brand id last; true when a row changed. */
    private boolean actualizar(String sql, String logoRuta, int marcaId) throws SQLException {
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            int indice = 1;
            if (logoRuta != null) {
                sentencia.setString(indice++, logoRuta);
            }
            sentencia.setInt(indice, marcaId);
            return sentencia.executeUpdate() > 0;
        }
    }
}
