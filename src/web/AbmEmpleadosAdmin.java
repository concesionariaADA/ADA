package web;

import exception.DatoInvalidoException;
import exception.ExcepcionNegocio;
import empleados.Empleado;
import exception.EmpleadoNoEncontradoException;
import empleados.FuncionEmpleado;
import servicio.ServicioEmpleados;
import exception.PersistenciaException;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Empleados de las páginas Vendedores, Administrativos y Empleados de {@code /admin}, a través de
 * {@link ServicioEmpleados}. Un empleado siempre se identifica por su legajo; su id interno y el
 * hash de su contraseña nunca se envían. No hay borrado: un empleado se habilita o deshabilita
 * (baja lógica) en la edición. La sesión ya la verificó el filtro de admin, que además indica qué
 * administrador inició sesión.
 * <ul>
 *   <li>{@code GET /api/admin/empleados[?funcion=VENTA|ADMINISTRATIVA]} — los empleados de la
 *       función, o todos, tanto habilitados como deshabilitados.</li>
 *   <li>{@code GET /api/admin/empleados/detalle?legajo=} — un empleado; 404 cuando no existe.</li>
 *   <li>{@code POST /api/admin/empleados/alta} — campos de formulario legajo, nombre, apellido,
 *       funcion y, para un administrador, nombreUsuario, contrasena y confirmacion; 201
 *       {@code {"ok":true,"legajo"}}, 400 {@code {"error","campo"}} cuando un campo es inválido o
 *       el legajo o el nombre de usuario ya están en uso.</li>
 *   <li>{@code POST /api/admin/empleados/editar} — los mismos campos más habilitado ({@code true}
 *       o {@code false}); el legajo elige al empleado y no puede cambiar, una contraseña vacía
 *       conserva la actual; 200, 400, o 404 cuando ningún empleado tiene ese legajo.</li>
 * </ul>
 * Un error de base de datos responde 500 {@code {"ok":false}}. Las contraseñas nunca se registran
 * en el log.
 *
 * <p>[Capa de presentación: web] Diseño vs. Negocio: esta clase solo lee la petición HTTP, arma el
 * JSON y elige el código de estado; las reglas (legajo único, contraseña obligatoria para un
 * administrador, no deshabilitarse a sí mismo, etc.) viven en la capa de negocio
 * {@link ServicioEmpleados}, que la consola también reutiliza.
 *
 * <p>[Excepciones] cada excepción del negocio se traduce a un código HTTP en
 * {@link #ejecutar(HttpExchange, String, Operacion)}: {@link DatoInvalidoException} → 400,
 * {@link EmpleadoNoEncontradoException} → 404, otra {@link ExcepcionNegocio} → 400,
 * {@link PersistenciaException} → 500.
 *
 * <p>[Patrón de diseño: Inyección de dependencias] recibe el servicio por constructor.
 */
final class AbmEmpleadosAdmin {

    /** Ruta del listado. */
    static final String RUTA_LISTA = "/api/admin/empleados";
    /** Ruta del detalle por legajo. */
    static final String RUTA_DETALLE = "/api/admin/empleados/detalle";
    /** Ruta del alta. */
    static final String RUTA_ALTA = "/api/admin/empleados/alta";
    /** Ruta de la edición. */
    static final String RUTA_EDITAR = "/api/admin/empleados/editar";

    /** Mensaje para una petición que no se puede leer como formulario. */
    static final String ERROR_FORMULARIO = "Datos del formulario inválidos.";
    /** Mensaje para una función desconocida. */
    static final String ERROR_FUNCION = "Función inválida. Use VENTA o ADMINISTRATIVA.";

    /** Cuerpo de la respuesta 500. */
    private static final String RECHAZO = "{\"ok\":false}";

    /** Capa de negocio de empleados. */
    private final ServicioEmpleados servicio;

    /**
     * Crea el módulo.
     *
     * @param servicio capa de negocio de empleados
     */
    AbmEmpleadosAdmin(ServicioEmpleados servicio) {
        this.servicio = servicio;
    }

    /**
     * Responde la petición cuando la ruta es uno de estos endpoints.
     *
     * @param ruta        ruta exacta de la petición
     * @param intercambio petición y respuesta HTTP
     * @return true si la ruta pertenece a este módulo (y ya se respondió); false en otro caso
     * @throws IOException si falla el envío
     */
    boolean atender(String ruta, HttpExchange intercambio) throws IOException {
        // Cada ruta indica su método y, como lambda, la operación que arma la respuesta.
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

    /**
     * Respuesta ya decidida: código de estado y cuerpo JSON.
     *
     * <p>[Record] inmutable.
     *
     * @param codigo código de estado HTTP
     * @param json   cuerpo JSON
     */
    private record Respuesta(int codigo, String json) {
    }

    /**
     * Operación de un endpoint.
     *
     * <p>[Interfaz] funcional: cada endpoint se pasa como lambda a
     * {@link #ejecutar(HttpExchange, String, Operacion)}.
     */
    @FunctionalInterface
    private interface Operacion {
        /**
         * Ejecuta la operación y arma su respuesta.
         *
         * @return la respuesta a enviar
         * @throws IOException        si falla la lectura de la petición
         * @throws ExcepcionNegocio   si el negocio rechaza la operación
         * @throws SolicitudInvalida  si la petición no se puede leer
         */
        Respuesta ejecutar() throws IOException, ExcepcionNegocio, SolicitudInvalida;
    }

    /**
     * Una petición que no se puede leer (codificación incorrecta, demasiado grande, no es un
     * formulario), con su código de estado.
     *
     * <p>[Herencia] [Excepciones] excepción chequeada propia que extiende {@link Exception}.
     */
    private static final class SolicitudInvalida extends Exception {
        /** Código de estado HTTP a responder. */
        private final int codigo;

        /**
         * Crea la excepción.
         *
         * @param codigo  código de estado HTTP
         * @param mensaje mensaje para el usuario
         */
        SolicitudInvalida(int codigo, String mensaje) {
            super(mensaje);
            this.codigo = codigo;
        }
    }

    /**
     * Verifica el método, ejecuta la operación y envía su respuesta, traduciendo cada excepción a
     * su código HTTP.
     *
     * @param intercambio petición y respuesta HTTP
     * @param metodo      método HTTP exigido
     * @param operacion   operación del endpoint
     * @throws IOException si falla el envío
     */
    private static void ejecutar(HttpExchange intercambio, String metodo, Operacion operacion) throws IOException {
        if (!metodo.equals(intercambio.getRequestMethod())) {
            intercambio.getResponseHeaders().set("Allow", metodo);
            Respuestas.enviarJson(intercambio, 405, "{\"error\":\"metodo no permitido\"}");
            return;
        }
        Respuesta respuesta;
        // El orden de los catch importa: primero las subclases, al final ExcepcionNegocio en general.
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
            // Solo la ruta y la causa: el cuerpo puede traer una contraseña.
            System.err.println("Admin employee " + intercambio.getRequestURI().getPath() + ": " + e.getMessage());
            respuesta = new Respuesta(500, RECHAZO);
        }
        Respuestas.enviarJson(intercambio, respuesta.codigo(), respuesta.json());
    }

    // --- Endpoints ---

    /**
     * {@code GET /api/admin/empleados}: lista los empleados, opcionalmente de una función.
     *
     * @param parametros parámetros de la query
     * @return 200 con el arreglo JSON
     * @throws DatoInvalidoException si la función es desconocida
     */
    private Respuesta listar(Map<String, String> parametros) throws DatoInvalidoException {
        String valor = parametros.get("funcion");
        FuncionEmpleado funcion = valor == null || valor.isEmpty() ? null : funcion(valor);
        return new Respuesta(200, jsonLista(servicio.listar(funcion)));
    }

    /**
     * {@code GET /api/admin/empleados/detalle}: un empleado por legajo.
     *
     * @param parametros parámetros de la query
     * @return 200 con el objeto JSON
     * @throws ExcepcionNegocio si no existe el empleado o el legajo es inválido
     */
    private Respuesta detalle(Map<String, String> parametros) throws ExcepcionNegocio {
        return new Respuesta(200, json(servicio.buscarPorLegajo(parametros.get("legajo"))));
    }

    /**
     * {@code POST /api/admin/empleados/alta}: registra un empleado.
     *
     * @param campos campos del formulario
     * @return 201 con el legajo
     * @throws ExcepcionNegocio si algún dato no cumple las reglas
     */
    private Respuesta alta(Map<String, String> campos) throws ExcepcionNegocio {
        Empleado empleado = servicio.registrar(campos.get("legajo"), campos.get("nombre"), campos.get("apellido"),
                funcionDelFormulario(campos.get("funcion")), campos.get("nombreUsuario"),
                clave(campos.get("contrasena")), clave(campos.get("confirmacion")));
        return new Respuesta(201, ok(empleado));
    }

    /**
     * {@code POST /api/admin/empleados/editar}: modifica un empleado.
     *
     * @param campos        campos del formulario
     * @param usuarioSesion usuario del administrador que inició sesión
     * @return 200 con el legajo
     * @throws ExcepcionNegocio si algún dato no cumple las reglas o no existe el empleado
     */
    private Respuesta editar(Map<String, String> campos, String usuarioSesion) throws ExcepcionNegocio {
        Empleado empleado = servicio.modificar(campos.get("legajo"), campos.get("nombre"), campos.get("apellido"),
                funcionDelFormulario(campos.get("funcion")), campos.get("nombreUsuario"),
                habilitado(campos.get("habilitado")), clave(campos.get("contrasena")),
                clave(campos.get("confirmacion")), usuarioSesion);
        return new Respuesta(200, ok(empleado));
    }

    // --- Valores del formulario ---

    /**
     * Convierte el texto en la constante de {@link FuncionEmpleado} con ese nombre exacto.
     *
     * @param valor nombre de la función
     * @return la función
     * @throws DatoInvalidoException si no hay ninguna con ese nombre
     */
    private static FuncionEmpleado funcion(String valor) throws DatoInvalidoException {
        // Stream sobre los valores del enum: el primero cuyo nombre coincide, o la excepción.
        return Arrays.stream(FuncionEmpleado.values())
                .filter(funcion -> funcion.name().equals(valor))
                .findFirst()
                .orElseThrow(() -> new DatoInvalidoException("funcion", ERROR_FUNCION));
    }

    /**
     * Función del formulario; un valor vacío es null para que el servicio la informe como faltante.
     *
     * @param valor texto del campo, o null
     * @return la función, o null
     * @throws DatoInvalidoException si el valor no es una función conocida
     */
    private static FuncionEmpleado funcionDelFormulario(String valor) throws DatoInvalidoException {
        return valor == null || valor.isEmpty() ? null : funcion(valor);
    }

    /**
     * Lee el campo {@code habilitado}.
     *
     * @param valor {@code "true"} o {@code "false"}
     * @return el valor booleano
     * @throws DatoInvalidoException si el valor es otro
     */
    private static boolean habilitado(String valor) throws DatoInvalidoException {
        if ("true".equals(valor)) {
            return true;
        }
        if ("false".equals(valor)) {
            return false;
        }
        throw new DatoInvalidoException("habilitado", "Elija Habilitado o Deshabilitado.");
    }

    /**
     * Convierte una contraseña en {@code char[]}, como espera el servicio.
     *
     * @param valor texto del campo, o null
     * @return los caracteres; vacío si el campo falta
     */
    private static char[] clave(String valor) {
        return valor == null ? new char[0] : valor.toCharArray();
    }

    /**
     * Nombre de usuario del administrador que inició sesión, guardado por {@link FiltroSesion}.
     *
     * @param intercambio petición HTTP
     * @return el nombre de usuario, o null
     */
    private static String usuario(HttpExchange intercambio) {
        Object usuario = intercambio.getAttribute(FiltroSesion.ATRIBUTO_USUARIO);
        return usuario instanceof String texto ? texto : null;
    }

    // --- Lectura de la petición ---

    /**
     * Lee los parámetros de la query.
     *
     * @param intercambio petición HTTP
     * @return los parámetros decodificados
     * @throws SolicitudInvalida 400 si la query está mal codificada
     */
    private static Map<String, String> parametros(HttpExchange intercambio) throws SolicitudInvalida {
        String consulta = intercambio.getRequestURI().getRawQuery();
        Map<String, String> parametros = ManejadorApiAdmin.leerFormulario(consulta == null ? "" : consulta);
        if (parametros == null) {
            throw new SolicitudInvalida(400, ERROR_FORMULARIO);
        }
        return parametros;
    }

    /**
     * Lee el cuerpo como formulario {@code application/x-www-form-urlencoded}.
     *
     * @param intercambio petición HTTP
     * @return los campos decodificados
     * @throws IOException       si falla la lectura del cuerpo
     * @throws SolicitudInvalida 415 si no es un formulario, 413 si es demasiado grande, 400 si está
     *                           mal codificado
     */
    private static Map<String, String> formulario(HttpExchange intercambio) throws IOException, SolicitudInvalida {
        if (!ManejadorApiAdmin.esFormulario(intercambio.getRequestHeaders().getFirst("Content-Type"))) {
            throw new SolicitudInvalida(415, ERROR_FORMULARIO);
        }
        // Se lee un byte más que el máximo para detectar un cuerpo demasiado grande.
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

    /**
     * Convierte una lista de empleados en un arreglo JSON.
     *
     * @param empleados empleados a convertir
     * @return el arreglo JSON
     */
    static String jsonLista(List<Empleado> empleados) {
        StringBuilder json = new StringBuilder("[");
        // Coma antes de cada elemento salvo el primero (cuando el texto todavía es solo "[").
        for (Empleado empleado : empleados) {
            json.append(json.length() > 1 ? "," : "").append(json(empleado));
        }
        return json.append(']').toString();
    }

    /**
     * Un empleado en JSON: sin id interno y nunca el hash de la contraseña.
     *
     * @param empleado empleado a convertir
     * @return el objeto JSON
     */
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

    /**
     * Respuesta de éxito {@code {"ok":true,"legajo":"..."}}.
     *
     * @param empleado empleado guardado
     * @return el objeto JSON
     */
    private static String ok(Empleado empleado) {
        return "{\"ok\":true,\"legajo\":" + Respuestas.textoJson(empleado.legajo()) + "}";
    }

    /**
     * Cuerpo de error {@code {"error":"...","campo":"..."}}.
     *
     * @param mensaje mensaje para el usuario
     * @param campo   campo con el error, o null
     * @return el objeto JSON
     */
    private static String error(String mensaje, String campo) {
        return "{\"error\":" + Respuestas.textoJson(mensaje)
                + (campo == null ? "" : ",\"campo\":" + Respuestas.textoJson(campo)) + "}";
    }
}
