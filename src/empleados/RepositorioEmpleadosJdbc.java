package empleados;

import servicio.ServicioEmpleados;

import exception.DatoInvalidoException;
import persistencia.ConexionBaseDatos;
import persistencia.FuenteConexiones;
import exception.PersistenciaException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Implementación de {@link RepositorioEmpleados} sobre la tabla {@code empleado} con JDBC puro.
 *
 * <p>[Capa de datos] [Persistencia: PostgreSQL/JDBC] {@link PreparedStatement} con parámetros y
 * try-with-resources.
 *
 * <p>[Polimorfismo] implementa los métodos de {@link RepositorioEmpleados}.
 * [Patrón de diseño: Repository/DAO] [Patrón de diseño: Inyección de dependencias] recibe la
 * {@link FuenteConexiones} por constructor.
 *
 * <p>[Excepciones] un legajo o usuario repetido se traduce a la excepción propia
 * {@link DatoInvalidoException} (mensaje para el usuario); los demás errores, a
 * {@link PersistenciaException}.
 *
 * <p>[Colecciones] el listado se arma en un {@link ArrayList}.
 */
public final class RepositorioEmpleadosJdbc implements RepositorioEmpleados {

    // Columnas que se leen; el hash de la contraseña nunca se selecciona.
    private static final String COLUMNAS = "SELECT legajo, nombre, apellido, funcion, nombre_usuario, baja FROM empleado";
    private static final String ORDEN = " ORDER BY apellido, nombre, legajo";
    private static final String INSERTAR = "INSERT INTO empleado"
            + " (legajo, nombre, apellido, funcion, nombre_usuario, hash_contrasena, baja) VALUES (?, ?, ?, ?, ?, ?, ?)";
    // Se borran las credenciales de un vendedor; un administrador conserva el hash cuando no se
    // da uno nuevo (COALESCE toma el primer valor no nulo).
    private static final String ACTUALIZAR = "UPDATE empleado SET nombre = ?, apellido = ?, funcion = ?,"
            + " nombre_usuario = ?, hash_contrasena = CASE WHEN ? = 'VENTA' THEN NULL ELSE COALESCE(?, hash_contrasena) END,"
            + " baja = ? WHERE legajo = ?";

    /** SQLState de una violación de restricción única en PostgreSQL. */
    private static final String VIOLACION_UNICA = "23505";

    /** Origen de las conexiones JDBC (inyectado por el constructor). */
    private final FuenteConexiones fuente;

    /**
     * Crea el repositorio con la fuente de conexiones indicada.
     *
     * @param fuente de dónde obtener las conexiones
     */
    public RepositorioEmpleadosJdbc(FuenteConexiones fuente) {
        this.fuente = fuente;
    }

    /** Crea el repositorio usando la base de datos configurada en {@code .env}. */
    public RepositorioEmpleadosJdbc() {
        this(ConexionBaseDatos::obtenerConexion);
    }

    /**
     * {@inheritDoc}
     *
     * @throws PersistenciaException si falla la consulta
     */
    @Override
    public List<Empleado> listar(FuncionEmpleado funcion) {
        // El WHERE se agrega solo si hay filtro; el valor igual va como parámetro, no concatenado.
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

    /**
     * {@inheritDoc}
     *
     * @throws PersistenciaException si falla la consulta
     */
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

    /**
     * {@inheritDoc}
     *
     * @throws PersistenciaException si falla la base de datos por otro motivo
     */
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

    /**
     * {@inheritDoc}
     *
     * @throws PersistenciaException si falla la base de datos por otro motivo
     */
    @Override
    public boolean actualizar(Empleado empleado, String hashContrasena) throws DatoInvalidoException {
        try (Connection conexion = fuente.abrir();
             PreparedStatement sentencia = conexion.prepareStatement(ACTUALIZAR)) {
            sentencia.setString(1, empleado.nombre());
            sentencia.setString(2, empleado.apellido());
            sentencia.setString(3, empleado.funcion().name());
            sentencia.setString(4, empleado.nombreUsuario());
            // La función se carga dos veces: la segunda es la del CASE que decide si se borra el hash.
            sentencia.setString(5, empleado.funcion().name());
            sentencia.setString(6, hashContrasena);
            sentencia.setBoolean(7, empleado.baja());
            sentencia.setString(8, empleado.legajo());
            return sentencia.executeUpdate() == 1;
        } catch (SQLException e) {
            throw traducir(e, "Could not update the employee");
        }
    }

    /**
     * Convierte la fila actual en un {@link Empleado}.
     *
     * @param fila fila actual del resultado
     * @return el empleado leído
     * @throws SQLException si falla la lectura de una columna
     */
    private static Empleado leer(ResultSet fila) throws SQLException {
        return new Empleado(fila.getString("legajo"), fila.getString("nombre"), fila.getString("apellido"),
                FuncionEmpleado.valueOf(fila.getString("funcion")), fila.getString("nombre_usuario"),
                fila.getBoolean("baja"));
    }

    /**
     * Un legajo o nombre de usuario repetido se convierte en un mensaje para el usuario;
     * cualquier otro error, en un error de base de datos.
     *
     * @param e       error de la base de datos
     * @param mensaje mensaje técnico para la {@link PersistenciaException}
     * @return la {@link DatoInvalidoException} que quien llama debe lanzar
     * @throws PersistenciaException si el error no es un legajo ni un usuario repetido
     */
    private static DatoInvalidoException traducir(SQLException e, String mensaje) {
        if (VIOLACION_UNICA.equals(e.getSQLState())) {
            // El nombre de la restricción en el mensaje indica qué dato está repetido.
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
