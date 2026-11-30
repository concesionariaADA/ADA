package com.ada.servidor;

import com.ada.dominio.Automovil;
import com.ada.dominio.Camioneta;
import com.ada.dominio.Condicion;
import com.ada.dominio.DatoInvalidoException;
import com.ada.dominio.Descriptible;
import com.ada.dominio.EstadoUnidad;
import com.ada.dominio.EstiloMotocicleta;
import com.ada.dominio.ExcepcionNegocio;
import com.ada.dominio.Motocicleta;
import com.ada.dominio.TipoCabina;
import com.ada.dominio.TipoCarroceria;
import com.ada.dominio.TipoVehiculo;
import com.ada.dominio.Traccion;
import com.ada.dominio.Transmision;
import com.ada.dominio.Vehiculo;
import com.ada.dominio.VehiculoDuplicadoException;
import com.ada.dominio.VehiculoNoEncontradoException;
import com.ada.persistencia.ElementoCatalogo;
import com.ada.persistencia.PersistenciaException;
import com.ada.persistencia.RepositorioImagenesUnidad;
import com.ada.servicio.ServicioStock;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Alta, edición and visualización of vehicles (automóviles, camionetas, motocicletas) from the
 * {@code /admin} vehicle pages, through the same {@link ServicioStock} as the console menu, so
 * every change is saved in the database and the console sees it. A vehicle is always identified
 * by its serial number (VIN, or frame number for a motorcycle, RN22); its internal id is never
 * read from nor sent to the browser. There is no delete: a vehicle leaves the sale through its
 * state (Vendida, Fuera de exhibición), set in the edit. The session was already checked by the
 * admin filter.
 * <ul>
 *   <li>{@code GET /api/admin/vehiculos/opciones?tipo=AUTOMOVIL|CAMIONETA|MOTOCICLETA} — brands of
 *       the type and the values of every choice of its form, each as
 *       {@code {"codigo","descripcion"}}: carrocerias for a car, cabinas and tracciones for a
 *       pickup, estilos for a motorcycle.</li>
 *   <li>{@code GET /api/admin/vehiculos/modelos?tipo=&marcaId=} — models of the brand in the type.</li>
 *   <li>{@code GET /api/admin/vehiculos/detalle?numeroSerie=} — one active vehicle, with the
 *       description and the code of every choice; 404 when there is none.</li>
 *   <li>{@code POST /api/admin/vehiculos/alta} — form fields of a new vehicle, with its
 *       {@code tipo}; 201 {@code {"ok":true,"numeroSerie"}}, 400 {@code {"error","campo"}} when a
 *       field is invalid, 409 when the serial number is taken.</li>
 *   <li>{@code POST /api/admin/vehiculos/editar} — same fields, {@code numeroSerie} picks the
 *       vehicle, whose type and serial number cannot change; 200, 400, or 404 when there is no
 *       active vehicle with it.</li>
 *   <li>{@code POST /api/admin/vehiculos/imagen?numeroSerie=} — raw image body: the web image of
 *       the vehicle (S7), checked by its content in {@link AlmacenImagenes}, stored in
 *       {@code imagen_unidad} with {@code orden} 1 (replacing the previous one, whose file is
 *       kept); 200 {@code {"ok":true,"numeroSerie","imagen"}}, 404 when there is no active vehicle
 *       with it, 400/413/415 {@code {"error","campo":"imagen"}} for an empty, too large or not
 *       accepted image. Only when the image repository is configured.</li>
 * </ul>
 * The detalle carries {@code "imagen"}: the public path of the web image, or null.
 * A database error answers 500 {@code {"ok":false}}.
 */
final class AbmVehiculosAdmin {

    static final String RUTA_OPCIONES = "/api/admin/vehiculos/opciones";
    static final String RUTA_MODELOS = "/api/admin/vehiculos/modelos";
    static final String RUTA_DETALLE = "/api/admin/vehiculos/detalle";
    static final String RUTA_ALTA = "/api/admin/vehiculos/alta";
    static final String RUTA_EDITAR = "/api/admin/vehiculos/editar";
    static final String RUTA_IMAGEN = "/api/admin/vehiculos/imagen";

    static final String ERROR_FORMULARIO = "Datos del formulario inválidos.";
    static final String ERROR_MODELO = "Elija la marca y un modelo de la lista.";
    static final String ERROR_GUARDAR_IMAGEN = "No se pudo guardar la imagen.";

    private static final String RECHAZO = "{\"ok\":false}";

    private final ServicioStock servicio;
    private final RepositorioImagenesUnidad imagenes;
    private final AlmacenImagenes almacen;

    AbmVehiculosAdmin(ServicioStock servicio) {
        this(servicio, null, null);
    }

    /**
     * @param imagenes web images of the units, or null for no image endpoint (404) and
     *                 {@code "imagen":null} in the detalle
     * @param almacen  where the image files are written; required with {@code imagenes}
     */
    AbmVehiculosAdmin(ServicioStock servicio, RepositorioImagenesUnidad imagenes, AlmacenImagenes almacen) {
        this.servicio = servicio;
        this.imagenes = imagenes;
        this.almacen = almacen;
        if (imagenes != null && almacen == null) {
            throw new IllegalArgumentException("The vehicle images need an image store.");
        }
    }

    /** Answers the request when the path is one of these endpoints; false otherwise. */
    boolean atender(String ruta, HttpExchange intercambio) throws IOException {
        switch (ruta) {
            case RUTA_OPCIONES -> ejecutar(intercambio, "GET", () -> opciones(parametros(intercambio)));
            case RUTA_MODELOS -> ejecutar(intercambio, "GET", () -> modelos(parametros(intercambio)));
            case RUTA_DETALLE -> ejecutar(intercambio, "GET", () -> detalle(parametros(intercambio)));
            case RUTA_ALTA -> ejecutar(intercambio, "POST", () -> alta(formulario(intercambio)));
            case RUTA_EDITAR -> ejecutar(intercambio, "POST", () -> editar(formulario(intercambio)));
            case RUTA_IMAGEN -> {
                if (imagenes == null) {
                    return false;
                }
                ejecutar(intercambio, "POST", () -> imagen(parametros(intercambio), intercambio));
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Status and JSON body of an answer. */
    private record Respuesta(int codigo, String json) {
    }

    @FunctionalInterface
    private interface Operacion {
        Respuesta ejecutar() throws IOException, ExcepcionNegocio, SolicitudInvalida, ImagenInvalidaException;
    }

    /** A request that cannot be read (bad encoding, too large, not a form), with its status. */
    private static final class SolicitudInvalida extends Exception {
        private final int codigo;

        SolicitudInvalida(int codigo, String mensaje) {
            super(mensaje);
            this.codigo = codigo;
        }
    }

    private static void ejecutar(HttpExchange intercambio, String metodo, Operacion operacion)
            throws IOException {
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
        } catch (ImagenInvalidaException e) {
            respuesta = new Respuesta(e.getCodigo(), error(e.getMessage(), "imagen"));
        } catch (DatoInvalidoException e) {
            respuesta = new Respuesta(400, error(e.getMessage(), e.getCampo()));
        } catch (VehiculoNoEncontradoException e) {
            respuesta = new Respuesta(404, error(e.getMessage(), null));
        } catch (VehiculoDuplicadoException e) {
            respuesta = new Respuesta(409, error(e.getMessage(), "numeroSerie"));
        } catch (ExcepcionNegocio e) {
            respuesta = new Respuesta(400, error(e.getMessage(), null));
        } catch (PersistenciaException | IllegalStateException e) {
            System.err.println("Admin vehicle " + intercambio.getRequestURI().getPath() + ": " + e.getMessage());
            respuesta = new Respuesta(500, RECHAZO);
        }
        Respuestas.enviarJson(intercambio, respuesta.codigo(), respuesta.json());
    }

    // --- Endpoints ---

    private Respuesta opciones(Map<String, String> parametros) throws DatoInvalidoException {
        TipoVehiculo tipo = tipoWeb(parametros.get("tipo"));
        StringBuilder json = new StringBuilder("{\"marcas\":").append(elementos(servicio.buscarMarcas(tipo, "")))
                .append(",\"condiciones\":").append(valores(Condicion.values()))
                .append(",\"estados\":").append(valores(EstadoUnidad.values()))
                .append(",\"transmisiones\":").append(valores(Transmision.values()));
        switch (tipo) {
            case AUTOMOVIL -> json.append(",\"carrocerias\":").append(valores(TipoCarroceria.values()));
            case CAMIONETA -> json.append(",\"cabinas\":").append(valores(TipoCabina.values()))
                    .append(",\"tracciones\":").append(valores(Traccion.values()));
            case MOTOCICLETA -> json.append(",\"estilos\":").append(valores(EstiloMotocicleta.values()));
        }
        return new Respuesta(200, json.append('}').toString());
    }

    private Respuesta modelos(Map<String, String> parametros) throws DatoInvalidoException {
        TipoVehiculo tipo = tipoWeb(parametros.get("tipo"));
        int marcaId = entero(parametros.get("marcaId"), "marca", "Elija una marca de la lista.");
        return new Respuesta(200, elementos(servicio.listarModelos(marcaId, tipo)));
    }

    private Respuesta detalle(Map<String, String> parametros) throws ExcepcionNegocio {
        Vehiculo vehiculo = vehiculoWeb(parametros.get("numeroSerie"));
        String imagen = imagenes == null ? null : imagenes.buscarImagenWeb(vehiculo.getId()).orElse(null);
        return new Respuesta(200, jsonDetalle(vehiculo, imagen));
    }

    /**
     * Stores the web image of the active vehicle with the serial number (S7). The vehicle is
     * looked up before the body is read, so an unknown serial number writes no file.
     */
    private Respuesta imagen(Map<String, String> parametros, HttpExchange intercambio)
            throws IOException, ExcepcionNegocio, ImagenInvalidaException {
        Vehiculo vehiculo = vehiculoWeb(parametros.get("numeroSerie"));
        String ruta;
        try {
            ruta = almacen.guardar(AlmacenImagenes.VEHICULOS, AlmacenImagenes.leerCuerpo(intercambio));
        } catch (IOException e) {
            System.err.println("Admin vehicle image: could not write the file: " + e.getMessage());
            return new Respuesta(500, error(ERROR_GUARDAR_IMAGEN, "imagen"));
        }
        try {
            imagenes.guardarImagenWeb(vehiculo.getId(), ruta);
        } catch (PersistenciaException | IllegalStateException e) {
            almacen.descartar(ruta);
            throw e;
        }
        return new Respuesta(200, "{\"ok\":true,\"numeroSerie\":" + texto(vehiculo.getNumeroSerie())
                + ",\"imagen\":" + Respuestas.textoJson(ruta) + "}");
    }

    private Respuesta alta(Map<String, String> campos) throws ExcepcionNegocio {
        Vehiculo vehiculo = nuevo(tipoWeb(campos.get("tipo")));
        vehiculo.setNumeroSerie(campos.get("numeroSerie"));
        completar(vehiculo, campos);
        return new Respuesta(201, ok(servicio.registrar(vehiculo)));
    }

    private Respuesta editar(Map<String, String> campos) throws ExcepcionNegocio {
        Vehiculo actual = vehiculoWeb(campos.get("numeroSerie"));
        Vehiculo vehiculo = nuevo(actual.getTipo());
        vehiculo.setId(actual.getId());
        vehiculo.setNumeroSerie(actual.getNumeroSerie());
        completar(vehiculo, campos);
        servicio.modificar(vehiculo);
        return new Respuesta(200, ok(vehiculo));
    }

    // --- Form to vehicle ---

    /** The vehicle type by its code, with the same messages as the vehicle list. */
    private static TipoVehiculo tipoWeb(String tipo) throws DatoInvalidoException {
        if (tipo == null || tipo.isEmpty()) {
            throw new DatoInvalidoException("tipo", ManejadorApiAdmin.ERROR_TIPO_FALTANTE);
        }
        return Arrays.stream(TipoVehiculo.values())
                .filter(candidato -> candidato.name().equals(tipo))
                .findFirst()
                .orElseThrow(() -> new DatoInvalidoException("tipo", ManejadorApiAdmin.ERROR_TIPO_INVALIDO));
    }

    private static Vehiculo nuevo(TipoVehiculo tipo) {
        return switch (tipo) {
            case AUTOMOVIL -> new Automovil();
            case CAMIONETA -> new Camioneta();
            case MOTOCICLETA -> new Motocicleta();
        };
    }

    /** The active vehicle with the serial number (VIN, or frame number for a motorcycle). */
    private Vehiculo vehiculoWeb(String numeroSerie) throws ExcepcionNegocio {
        return servicio.buscarPorNumeroSerie(numeroSerie);
    }

    /**
     * Copies every field but the serial number. The model must be one of the brand's models in
     * the vehicle's type, as in the console; the rest is checked by {@link Vehiculo#validar()}.
     */
    private void completar(Vehiculo vehiculo, Map<String, String> campos) throws DatoInvalidoException {
        TipoVehiculo tipo = vehiculo.getTipo();
        int marcaId = entero(campos.get("marcaId"), "marca", ERROR_MODELO);
        int modeloId = entero(campos.get("modeloId"), "modelo", ERROR_MODELO);
        ElementoCatalogo modelo = servicio.listarModelos(marcaId, tipo).stream()
                .filter(elemento -> elemento.getId() == modeloId)
                .findFirst()
                .orElseThrow(() -> new DatoInvalidoException("modelo", ERROR_MODELO));
        vehiculo.setModeloId(modelo.getId());
        vehiculo.setModelo(modelo.getNombre());
        servicio.buscarMarcas(tipo, "").stream()
                .filter(marca -> marca.getId() == marcaId)
                .findFirst()
                .ifPresent(marca -> vehiculo.setMarca(marca.getNombre()));
        vehiculo.setAnio(enteroOpcional(campos.get("anio"), "anio", "El año debe ser un número entero."));
        vehiculo.setColor(campos.get("color"));
        vehiculo.setCondicion(valor(Condicion.class, campos.get("condicion"), "condicion"));
        vehiculo.setKilometraje(enteroOpcional(campos.get("kilometraje"), "kilometraje",
                "El kilometraje debe ser un número entero."));
        vehiculo.setPrecio(precio(campos.get("precio")));
        vehiculo.setEstado(valor(EstadoUnidad.class, campos.get("estado"), "estado"));
        vehiculo.setTransmision(valor(Transmision.class, campos.get("transmision"), "transmision"));
        if (vehiculo instanceof Automovil auto) {
            auto.setCarroceria(valor(TipoCarroceria.class, campos.get("carroceria"), "carroceria"));
        } else if (vehiculo instanceof Camioneta camioneta) {
            camioneta.setCabina(valor(TipoCabina.class, campos.get("cabina"), "cabina"));
            camioneta.setTraccion(valor(Traccion.class, campos.get("traccion"), "traccion"));
        } else if (vehiculo instanceof Motocicleta moto) {
            moto.setEstilo(valor(EstiloMotocicleta.class, campos.get("estilo"), "estilo"));
            moto.setCilindrada(enteroOpcional(campos.get("cilindrada"), "cilindrada",
                    "La cilindrada debe ser un número entero."));
        }
    }

    /** Enum constant by code; an empty value is null, so {@link Vehiculo#validar()} reports it. */
    private static <E extends Enum<E>> E valor(Class<E> clase, String codigo, String campo)
            throws DatoInvalidoException {
        if (codigo == null || codigo.isEmpty()) {
            return null;
        }
        return Arrays.stream(clase.getEnumConstants())
                .filter(constante -> constante.name().equals(codigo))
                .findFirst()
                .orElseThrow(() -> new DatoInvalidoException(campo, "Elija una opción de la lista."));
    }

    private static int entero(String texto, String campo, String mensaje) throws DatoInvalidoException {
        Integer valor = enteroOpcional(texto, campo, mensaje);
        if (valor == null) {
            throw new DatoInvalidoException(campo, mensaje);
        }
        return valor;
    }

    /** Whole number, or null when empty so the domain rule reports the missing value. */
    private static Integer enteroOpcional(String texto, String campo, String mensaje) throws DatoInvalidoException {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(texto.trim());
        } catch (NumberFormatException e) {
            throw new DatoInvalidoException(campo, mensaje);
        }
    }

    private static BigDecimal precio(String texto) throws DatoInvalidoException {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(texto.trim());
        } catch (NumberFormatException e) {
            throw new DatoInvalidoException("precio", "El precio debe ser un número, con punto para los decimales.");
        }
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

    /**
     * One vehicle with every field, each choice as its description plus its code, and the path of
     * its web image (or null); no internal id.
     */
    static String jsonDetalle(Vehiculo vehiculo, String imagen) {
        StringBuilder json = new StringBuilder("{\"tipo\":").append(Respuestas.textoJson(vehiculo.getTipo().name()))
                .append(",\"numeroSerie\":").append(texto(vehiculo.getNumeroSerie()))
                .append(",\"marca\":").append(texto(vehiculo.getMarca()))
                .append(",\"modelo\":").append(texto(vehiculo.getModelo()))
                .append(",\"modeloId\":").append(vehiculo.getModeloId())
                .append(",\"anio\":").append(vehiculo.getAnio())
                .append(",\"color\":").append(texto(vehiculo.getColor()))
                .append(",\"kilometraje\":").append(vehiculo.getKilometraje())
                .append(",\"precio\":")
                .append(vehiculo.getPrecio() == null ? "null" : vehiculo.getPrecio().toPlainString());
        opcion(json, "condicion", vehiculo.getCondicion());
        opcion(json, "estado", vehiculo.getEstado());
        opcion(json, "transmision", vehiculo.getTransmision());
        if (vehiculo instanceof Automovil auto) {
            opcion(json, "carroceria", auto.getCarroceria());
        } else if (vehiculo instanceof Camioneta camioneta) {
            opcion(json, "cabina", camioneta.getCabina());
            opcion(json, "traccion", camioneta.getTraccion());
        } else if (vehiculo instanceof Motocicleta moto) {
            opcion(json, "estilo", moto.getEstilo());
            json.append(",\"cilindrada\":").append(moto.getCilindrada());
        }
        return json.append(",\"imagen\":").append(texto(imagen)).append('}').toString();
    }

    /** {@code "campo":"Descripción","campoCodigo":"CODIGO"}, or nulls. */
    private static <E extends Enum<E> & Descriptible> void opcion(StringBuilder json, String campo, E valor) {
        json.append(",\"").append(campo).append("\":")
                .append(valor == null ? "null" : Respuestas.textoJson(valor.getDescripcion()))
                .append(",\"").append(campo).append("Codigo\":")
                .append(valor == null ? "null" : Respuestas.textoJson(valor.name()));
    }

    @SafeVarargs
    private static <E extends Enum<E> & Descriptible> String valores(E... constantes) {
        StringBuilder json = new StringBuilder("[");
        for (E constante : constantes) {
            json.append(json.length() > 1 ? "," : "")
                    .append("{\"codigo\":").append(Respuestas.textoJson(constante.name()))
                    .append(",\"descripcion\":").append(Respuestas.textoJson(constante.getDescripcion())).append('}');
        }
        return json.append(']').toString();
    }

    private static String elementos(List<ElementoCatalogo> elementos) {
        StringBuilder json = new StringBuilder("[");
        for (ElementoCatalogo elemento : elementos) {
            json.append(json.length() > 1 ? "," : "")
                    .append("{\"id\":").append(elemento.getId())
                    .append(",\"nombre\":").append(Respuestas.textoJson(elemento.getNombre())).append('}');
        }
        return json.append(']').toString();
    }

    private static String ok(Vehiculo vehiculo) {
        return "{\"ok\":true,\"numeroSerie\":" + texto(vehiculo.getNumeroSerie()) + "}";
    }

    private static String error(String mensaje, String campo) {
        return "{\"error\":" + Respuestas.textoJson(mensaje)
                + (campo == null ? "" : ",\"campo\":" + Respuestas.textoJson(campo)) + "}";
    }

    private static String texto(String valor) {
        return valor == null ? "null" : Respuestas.textoJson(valor);
    }
}
