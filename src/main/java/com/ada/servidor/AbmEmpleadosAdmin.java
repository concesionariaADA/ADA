package com.ada.servidor;

import com.ada.dominio.DatoInvalidoException;
import com.ada.dominio.ExcepcionNegocio;
import com.ada.empleados.Empleado;
import com.ada.empleados.EmpleadoNoEncontradoException;
import com.ada.empleados.FuncionEmpleado;
import com.ada.empleados.ServicioEmpleados;
import com.ada.persistencia.PersistenciaException;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Employees of the {@code /admin} Vendedores, Administrativos and Empleados pages, through
 * {@link ServicioEmpleados}. An employee is always identified by its legajo; its internal id
 * and its password hash are never sent. There is no delete: an employee is enabled or disabled
 * (logical baja) in the edit. The session was already checked by the admin filter, which also
 * names the logged-in administrator.
 * <ul>
 *   <li>{@code GET /api/admin/empleados[?funcion=VENTA|ADMINISTRATIVA]} — employees of the
 *       función, or all of them, enabled and disabled alike.</li>
 *   <li>{@code GET /api/admin/empleados/detalle?legajo=} — one employee; 404 when there is none.</li>
 *   <li>{@code POST /api/admin/empleados/alta} — form fields legajo, nombre, apellido, funcion
 *       and, for an administrator, nombreUsuario, contrasena and confirmacion; 201
 *       {@code {"ok":true,"legajo"}}, 400 {@code {"error","campo"}} when a field is invalid or
 *       the legajo or user name is taken.</li>
 *   <li>{@code POST /api/admin/empleados/editar} — same fields plus habilitado ({@code true} or
 *       {@code false}); legajo picks the employee and cannot change, an empty password keeps the
 *       current one; 200, 400, or 404 when no employee has the legajo.</li>
 * </ul>
 * A database error answers 500 {@code {"ok":false}}. Passwords are never logged.
 */
final class AbmEmpleadosAdmin {

    static final String RUTA_LISTA = "/api/admin/empleados";
    static final String RUTA_DETALLE = "/api/admin/empleados/detalle";
    static final String RUTA_ALTA = "/api/admin/empleados/alta";
    static final String RUTA_EDITAR = "/api/admin/empleados/editar";

    static final String ERROR_FORMULARIO = "Datos del formulario inválidos.";
    static final String ERROR_FUNCION = "Función inválida. Use VENTA o ADMINISTRATIVA.";

    private static final String RECHAZO = "{\"ok\":false}";

    private final ServicioEmpleados servicio;

    AbmEmpleadosAdmin(ServicioEmpleados servicio) {
        this.servicio = servicio;
    }

    /** Answers the request when the path is one of these endpoints; false otherwise. */
    boolean atender(String ruta, HttpExchange intercambio) throws IOException {
        switch (ruta) {
            case RUTA_LISTA -> ejecutar(intercambio, "GET", () -> listar(parametros(intercambio)));
            case RUTA_DETALLE -> ejecutar(intercambio, "GET", () -> detalle(parametros(intercambio)));
            case RUTA_ALTA -> ejecutar(intercambio, "POST", () -> alta(formulario(intercambio)));
            case RUTA_EDITAR -> ejecutar(intercambio, "POST", () -> editar(formulario(intercambio), usuario(intercambio)));
            default -> {
                return false;
            }
        }
        return true;
    }

    private record Respuesta(int codigo, String json) {
    }

    @FunctionalInterface
    private interface Operacion {
        Respuesta ejecutar() throws IOException, ExcepcionNegocio, SolicitudInvalida;
    }

    /** A request that cannot be read (bad encoding, too large, not a form), with its status. */
    private static final class SolicitudInvalida extends Exception {
        private final int codigo;

        SolicitudInvalida(int codigo, String mensaje) {
            super(mensaje);
            this.codigo = codigo;
        }
    }

    private static void ejecutar(HttpExchange intercambio, String metodo, Operacion operacion) throws IOException {
        if (!metodo.equals(intercambio.getRequestMethod())) {
            intercambio.getResponseHeaders().set("Allow", metodo);
            Respuestas.enviarJson(intercambio, 405, "{\"error\":\"metodo no permitido\"}");
            return;
        }
        Respuesta respuesta;
        try {
            respuesta = operacion.ejecutar();
        } catch (SolicitudInvalida e) {
            respuesta = new Respuesta(e.codigo, error(e.getMessage(), null));
        } catch (DatoInvalidoException e) {
            respuesta = new Respuesta(400, error(e.getMessage(), e.getCampo()));
        } catch (EmpleadoNoEncontradoException e) {
            respuesta = new Respuesta(404, error(e.getMessage(), null));
        } catch (ExcepcionNegocio e) {
            respuesta = new Respuesta(400, error(e.getMessage(), null));
        } catch (PersistenciaException | IllegalStateException e) {
            // Only the path and the cause: the body may carry a password.
            System.err.println("Admin employee " + intercambio.getRequestURI().getPath() + ": " + e.getMessage());
            respuesta = new Respuesta(500, RECHAZO);
        }
        Respuestas.enviarJson(intercambio, respuesta.codigo(), respuesta.json());
    }

    // --- Endpoints ---

    private Respuesta listar(Map<String, String> parametros) throws DatoInvalidoException {
        String valor = parametros.get("funcion");
        FuncionEmpleado funcion = valor == null || valor.isEmpty() ? null : funcion(valor);
        return new Respuesta(200, jsonLista(servicio.listar(funcion)));
    }

    private Respuesta detalle(Map<String, String> parametros) throws ExcepcionNegocio {
        return new Respuesta(200, json(servicio.buscarPorLegajo(parametros.get("legajo"))));
    }

    private Respuesta alta(Map<String, String> campos) throws ExcepcionNegocio {
        Empleado empleado = servicio.registrar(campos.get("legajo"), campos.get("nombre"), campos.get("apellido"),
                funcionDelFormulario(campos.get("funcion")), campos.get("nombreUsuario"),
                clave(campos.get("contrasena")), clave(campos.get("confirmacion")));
        return new Respuesta(201, ok(empleado));
    }

    private Respuesta editar(Map<String, String> campos, String usuarioSesion) throws ExcepcionNegocio {
        Empleado empleado = servicio.modificar(campos.get("legajo"), campos.get("nombre"), campos.get("apellido"),
                funcionDelFormulario(campos.get("funcion")), campos.get("nombreUsuario"),
                habilitado(campos.get("habilitado")), clave(campos.get("contrasena")),
                clave(campos.get("confirmacion")), usuarioSesion);
        return new Respuesta(200, ok(empleado));
    }

    // --- Form values ---

    private static FuncionEmpleado funcion(String valor) throws DatoInvalidoException {
        return Arrays.stream(FuncionEmpleado.values())
                .filter(funcion -> funcion.name().equals(valor))
                .findFirst()
                .orElseThrow(() -> new DatoInvalidoException("funcion", ERROR_FUNCION));
    }

    /** Función of the form; empty is null so the service reports it as missing. */
    private static FuncionEmpleado funcionDelFormulario(String valor) throws DatoInvalidoException {
        return valor == null || valor.isEmpty() ? null : funcion(valor);
    }

    private static boolean habilitado(String valor) throws DatoInvalidoException {
        if ("true".equals(valor)) {
            return true;
        }
        if ("false".equals(valor)) {
            return false;
        }
        throw new DatoInvalidoException("habilitado", "Elija Habilitado o Deshabilitado.");
    }

    private static char[] clave(String valor) {
        return valor == null ? new char[0] : valor.toCharArray();
    }

    /** User name of the logged-in administrator, set by {@link FiltroSesion}. */
    private static String usuario(HttpExchange intercambio) {
        Object usuario = intercambio.getAttribute(FiltroSesion.ATRIBUTO_USUARIO);
        return usuario instanceof String texto ? texto : null;
    }

    // --- Request reading ---

    private static Map<String, String> parametros(HttpExchange intercambio) throws SolicitudInvalida {
        String consulta = intercambio.getRequestURI().getRawQuery();
        Map<String, String> parametros = ManejadorApiAdmin.leerFormulario(consulta == null ? "" : consulta);
        if (parametros == null) {
            throw new SolicitudInvalida(400, ERROR_FORMULARIO);
        }
        return parametros;
    }

    private static Map<String, String> formulario(HttpExchange intercambio) throws IOException, SolicitudInvalida {
        if (!ManejadorApiAdmin.esFormulario(intercambio.getRequestHeaders().getFirst("Content-Type"))) {
            throw new SolicitudInvalida(415, ERROR_FORMULARIO);
        }
        byte[] cuerpo;
        try (InputStream entrada = intercambio.getRequestBody()) {
            cuerpo = entrada.readNBytes(ManejadorApiAdmin.CUERPO_MAXIMO + 1);
        }
        if (cuerpo.length > ManejadorApiAdmin.CUERPO_MAXIMO) {
            throw new SolicitudInvalida(413, ERROR_FORMULARIO);
        }
        Map<String, String> campos = ManejadorApiAdmin.leerFormulario(new String(cuerpo, StandardCharsets.UTF_8));
        if (campos == null) {
            throw new SolicitudInvalida(400, ERROR_FORMULARIO);
        }
        return campos;
    }

    // --- JSON ---

    static String jsonLista(List<Empleado> empleados) {
        StringBuilder json = new StringBuilder("[");
        for (Empleado empleado : empleados) {
            json.append(json.length() > 1 ? "," : "").append(json(empleado));
        }
        return json.append(']').toString();
    }

    /** One employee: no internal id and never the password hash. */
    static String json(Empleado empleado) {
        return "{\"legajo\":" + Respuestas.textoJson(empleado.legajo())
                + ",\"nombre\":" + Respuestas.textoJson(empleado.nombre())
                + ",\"apellido\":" + Respuestas.textoJson(empleado.apellido())
                + ",\"funcion\":" + Respuestas.textoJson(empleado.funcion().getDescripcion())
                + ",\"funcionCodigo\":" + Respuestas.textoJson(empleado.funcion().name())
                + ",\"nombreUsuario\":" + (empleado.nombreUsuario() == null ? "null" : Respuestas.textoJson(empleado.nombreUsuario()))
                + ",\"habilitado\":" + empleado.habilitado()
                + ",\"estado\":" + Respuestas.textoJson(empleado.habilitado() ? "Habilitado" : "Deshabilitado") + "}";
    }

    private static String ok(Empleado empleado) {
        return "{\"ok\":true,\"legajo\":" + Respuestas.textoJson(empleado.legajo()) + "}";
    }

    private static String error(String mensaje, String campo) {
        return "{\"error\":" + Respuestas.textoJson(mensaje)
                + (campo == null ? "" : ",\"campo\":" + Respuestas.textoJson(campo)) + "}";
    }
}
