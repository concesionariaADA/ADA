package com.ada.empleados;

import com.ada.dominio.DatoInvalidoException;
import com.ada.persistencia.ConexionBaseDatos;
import com.ada.persistencia.FuenteConexiones;
import com.ada.persistencia.PersistenciaException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** {@link RepositorioEmpleados} over the {@code empleado} table with plain JDBC. */
public final class RepositorioEmpleadosJdbc implements RepositorioEmpleados {

    private static final String COLUMNAS = "SELECT legajo, nombre, apellido, funcion, nombre_usuario, baja FROM empleado";
    private static final String ORDEN = " ORDER BY apellido, nombre, legajo";
    private static final String INSERTAR = "INSERT INTO empleado"
            + " (legajo, nombre, apellido, funcion, nombre_usuario, hash_contrasena, baja) VALUES (?, ?, ?, ?, ?, ?, ?)";
    // A seller's credentials are cleared; an administrator keeps the hash when none is given.
    private static final String ACTUALIZAR = "UPDATE empleado SET nombre = ?, apellido = ?, funcion = ?,"
            + " nombre_usuario = ?, hash_contrasena = CASE WHEN ? = 'VENTA' THEN NULL ELSE COALESCE(?, hash_contrasena) END,"
            + " baja = ? WHERE legajo = ?";

    /** SQLState of a unique constraint violation in PostgreSQL. */
    private static final String VIOLACION_UNICA = "23505";

    private final FuenteConexiones fuente;

    public RepositorioEmpleadosJdbc(FuenteConexiones fuente) {
        this.fuente = fuente;
    }

    /** Uses the database configured in {@code .env}. */
    public RepositorioEmpleadosJdbc() {
        this(ConexionBaseDatos::obtenerConexion);
    }

    @Override
    public List<Empleado> listar(FuncionEmpleado funcion) {
        String consulta = COLUMNAS + (funcion == null ? "" : " WHERE funcion = ?") + ORDEN;
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            if (funcion != null) {
                sentencia.setString(1, funcion.name());
            }
            List<Empleado> empleados = new ArrayList<>();
            try (ResultSet filas = sentencia.executeQuery()) {
                while (filas.next()) {
                    empleados.add(leer(filas));
                }
            }
            return empleados;
        } catch (SQLException e) {
            throw new PersistenciaException("Could not list employees", e);
        }
    }

    @Override
    public Optional<Empleado> buscarPorLegajo(String legajo) {
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(COLUMNAS + " WHERE legajo = ?")) {
            sentencia.setString(1, legajo);
            try (ResultSet fila = sentencia.executeQuery()) {
                return fila.next() ? Optional.of(leer(fila)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new PersistenciaException("Could not read the employee", e);
        }
    }

    @Override
    public void insertar(Empleado empleado, String hashContrasena) throws DatoInvalidoException {
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(INSERTAR)) {
            sentencia.setString(1, empleado.legajo());
            sentencia.setString(2, empleado.nombre());
            sentencia.setString(3, empleado.apellido());
            sentencia.setString(4, empleado.funcion().name());
            sentencia.setString(5, empleado.nombreUsuario());
            sentencia.setString(6, hashContrasena);
            sentencia.setBoolean(7, empleado.baja());
            sentencia.executeUpdate();
        } catch (SQLException e) {
            throw traducir(e, "Could not save the employee");
        }
    }

    @Override
    public boolean actualizar(Empleado empleado, String hashContrasena) throws DatoInvalidoException {
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(ACTUALIZAR)) {
            sentencia.setString(1, empleado.nombre());
            sentencia.setString(2, empleado.apellido());
            sentencia.setString(3, empleado.funcion().name());
            sentencia.setString(4, empleado.nombreUsuario());
            sentencia.setString(5, empleado.funcion().name());
            sentencia.setString(6, hashContrasena);
            sentencia.setBoolean(7, empleado.baja());
            sentencia.setString(8, empleado.legajo());
            return sentencia.executeUpdate() == 1;
        } catch (SQLException e) {
            throw traducir(e, "Could not update the employee");
        }
    }

    private static Empleado leer(ResultSet fila) throws SQLException {
        return new Empleado(fila.getString("legajo"), fila.getString("nombre"), fila.getString("apellido"),
                FuncionEmpleado.valueOf(fila.getString("funcion")), fila.getString("nombre_usuario"),
                fila.getBoolean("baja"));
    }

    /** A repeated legajo or user name becomes a message for the user; anything else a database error. */
    private static DatoInvalidoException traducir(SQLException e, String mensaje) {
        if (VIOLACION_UNICA.equals(e.getSQLState())) {
            String detalle = String.valueOf(e.getMessage());
            if (detalle.contains("uk_empleado_legajo")) {
                return new DatoInvalidoException("legajo", ServicioEmpleados.ERROR_LEGAJO_REPETIDO);
            }
            if (detalle.contains("uk_empleado_nombre_usuario")) {
                return new DatoInvalidoException("nombreUsuario", ServicioEmpleados.ERROR_USUARIO_REPETIDO);
            }
        }
        throw new PersistenciaException(mensaje, e);
    }
}
