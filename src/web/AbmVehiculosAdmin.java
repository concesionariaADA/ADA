package web;

import exception.ImagenInvalidaException;

import modelo.Automovil;
import modelo.Camioneta;
import modelo.Condicion;
import exception.DatoInvalidoException;
import modelo.Descriptible;
import modelo.EstadoUnidad;
import modelo.EstiloMotocicleta;
import exception.ExcepcionNegocio;
import modelo.Motocicleta;
import modelo.TipoCabina;
import modelo.TipoCarroceria;
import modelo.TipoVehiculo;
import modelo.Traccion;
import modelo.Transmision;
import modelo.Vehiculo;
import exception.VehiculoDuplicadoException;
import exception.VehiculoNoEncontradoException;
import persistencia.ElementoCatalogo;
import exception.PersistenciaException;
import persistencia.RepositorioImagenesUnidad;
import servicio.ServicioStock;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Alta, edición y visualización de vehículos (automóviles, camionetas, motocicletas) desde las
 * páginas de vehículos de {@code /admin}, a través del mismo {@link ServicioStock} que el menú de
 * consola, así cada cambio se guarda en la base y la consola lo ve. Un vehículo siempre se
 * identifica por su número de serie (VIN, o número de cuadro para una motocicleta, RN22); su id
 * interno nunca se lee del navegador ni se le envía. No hay borrado: un vehículo sale de la venta
 * por su estado (Vendida, Fuera de exhibición), que se fija en la edición. La sesión ya la verificó
 * el filtro de admin.
 * <ul>
 *   <li>{@code GET /api/admin/vehiculos/opciones?tipo=AUTOMOVIL|CAMIONETA|MOTOCICLETA} — las marcas
 *       del tipo y los valores de cada opción de su formulario, cada uno como
 *       {@code {"codigo","descripcion"}}: carrocerias para un auto, cabinas y tracciones para una
 *       camioneta, estilos para una motocicleta.</li>
 *   <li>{@code GET /api/admin/vehiculos/modelos?tipo=&marcaId=} — los modelos de la marca en el
 *       tipo.</li>
 *   <li>{@code GET /api/admin/vehiculos/detalle?numeroSerie=} — un vehículo activo, con la
 *       descripción y el código de cada opción; 404 cuando no existe.</li>
 *   <li>{@code POST /api/admin/vehiculos/alta} — campos de formulario de un vehículo nuevo, con su
 *       {@code tipo}; 201 {@code {"ok":true,"numeroSerie"}}, 400 {@code {"error","campo"}} cuando
 *       un campo es inválido, 409 cuando el número de serie ya está en uso.</li>
 *   <li>{@code POST /api/admin/vehiculos/editar} — los mismos campos; {@code numeroSerie} elige el
 *       vehículo, cuyo tipo y número de serie no pueden cambiar; 200, 400, o 404 cuando no hay un
 *       vehículo activo con él.</li>
 *   <li>{@code POST /api/admin/vehiculos/imagen?numeroSerie=} — cuerpo: la imagen cruda; la imagen
 *       web del vehículo (S7), validada por su contenido en {@link AlmacenImagenes}, guardada en
 *       {@code imagen_unidad} con {@code orden} 1 (reemplaza la anterior, cuyo archivo se
 *       conserva); 200 {@code {"ok":true,"numeroSerie","imagen"}}, 404 cuando no hay un vehículo
 *       activo con él, 400/413/415 {@code {"error","campo":"imagen"}} para una imagen vacía,
 *       demasiado grande o no aceptada. Solo cuando el repositorio de imágenes está
 *       configurado.</li>
 * </ul>
 * El detalle incluye {@code "imagen"}: la ruta pública de la imagen web, o null. Un error de base
 * de datos responde 500 {@code {"ok":false}}.
 *
 * <p>[Capa de presentación: web] Diseño vs. Negocio: esta clase solo convierte el formulario HTTP
 * en un {@link Vehiculo} y el resultado en JSON; las reglas (número de serie único, validación de
 * cada campo, modelo de la marca) las aplican {@link ServicioStock} y {@link Vehiculo#validar()},
 * igual que en la consola.
 *
 * <p>[Polimorfismo] [Herencia] trabaja con la superclase abstracta {@link Vehiculo}: crea la
 * subclase que corresponde al tipo ({@link Automovil}, {@link Camioneta}, {@link Motocicleta}) y
 * usa {@code instanceof} con pattern matching para los campos propios de cada una.
 *
 * <p>[Genéricos] {@link #valor(Class, String, String)}, {@link #opcion(StringBuilder, String, Enum)}
 * y {@link #valores(Enum[])} sirven para cualquier enum del dominio.
 *
 * <p>[Excepciones] {@link #ejecutar(HttpExchange, String, Operacion)} traduce cada excepción a su
 * código HTTP.
 */
final class AbmVehiculosAdmin {

    /** Ruta de las opciones del formulario. */
    static final String RUTA_OPCIONES = "/api/admin/vehiculos/opciones";
    /** Ruta de los modelos de una marca. */
    static final String RUTA_MODELOS = "/api/admin/vehiculos/modelos";
    /** Ruta del detalle por número de serie. */
    static final String RUTA_DETALLE = "/api/admin/vehiculos/detalle";
    /** Ruta del alta. */
    static final String RUTA_ALTA = "/api/admin/vehiculos/alta";
    /** Ruta de la edición. */
    static final String RUTA_EDITAR = "/api/admin/vehiculos/editar";
    /** Ruta de la subida de la imagen web. */
    static final String RUTA_IMAGEN = "/api/admin/vehiculos/imagen";

    /** Mensaje para una petición que no se puede leer como formulario. */
    static final String ERROR_FORMULARIO = "Datos del formulario inválidos.";
    /** Mensaje para una marca o modelo inválido. */
    static final String ERROR_MODELO = "Elija la marca y un modelo de la lista.";
    /** Mensaje cuando no se pudo escribir la imagen en disco. */
    static final String ERROR_GUARDAR_IMAGEN = "No se pudo guardar la imagen.";

    /** Cuerpo de la respuesta 500. */
    private static final String RECHAZO = "{\"ok\":false}";

    /** Capa de negocio del stock. */
    private final ServicioStock servicio;
    /** Imágenes web de las unidades, o null. */
    private final RepositorioImagenesUnidad imagenes;
    /** Almacén de archivos de imagen, o null. */
    private final AlmacenImagenes almacen;

    /**
     * Crea el módulo sin imágenes web.
     *
     * @param servicio capa de negocio del stock
     */
    AbmVehiculosAdmin(ServicioStock servicio) {
        this(servicio, null, null);
    }

    /**
     * Crea el módulo.
     *
     * @param servicio capa de negocio del stock
     * @param imagenes imágenes web de las unidades, o null para no tener endpoint de imagen (404) y
     *                 {@code "imagen":null} en el detalle
     * @param almacen  dónde se escriben los archivos de imagen; obligatorio junto con
     *                 {@code imagenes}
     * @throws IllegalArgumentException si hay {@code imagenes} pero no {@code almacen}
     */
    AbmVehiculosAdmin(ServicioStock servicio, RepositorioImagenesUnidad imagenes, AlmacenImagenes almacen) {
        this.servicio = servicio;
        this.imagenes = imagenes;
        this.almacen = almacen;
        if (imagenes != null && almacen == null) {
            throw new IllegalArgumentException("The vehicle images need an image store.");
        }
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
        // Ruteo: cada ruta indica su método y, como lambda, la operación que arma la respuesta.
        switch (ruta) {
            case RUTA_OPCIONES -> ejecutar(intercambio, "GET", () -> opciones(parametros(intercambio)));
            case RUTA_MODELOS -> ejecutar(intercambio, "GET", () -> modelos(parametros(intercambio)));
            case RUTA_DETALLE -> ejecutar(intercambio, "GET", () -> detalle(parametros(intercambio)));
            case RUTA_ALTA -> ejecutar(intercambio, "POST", () -> alta(formulario(intercambio)));
            case RUTA_EDITAR -> ejecutar(intercambio, "POST", () -> editar(formulario(intercambio)));
            case RUTA_IMAGEN -> {
                // Sin repositorio de imágenes la ruta no existe: ManejadorApiAdmin responderá 404.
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

    /**
     * Código de estado y cuerpo JSON de una respuesta.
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
         * @throws IOException             si falla la lectura de la petición
         * @throws ExcepcionNegocio        si el negocio rechaza la operación
         * @throws SolicitudInvalida       si la petición no se puede leer
         * @throws ImagenInvalidaException si la imagen subida no es aceptable
         */
        Respuesta ejecutar() throws IOException, ExcepcionNegocio, SolicitudInvalida, ImagenInvalidaException;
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
    private static void ejecutar(HttpExchange intercambio, String metodo, Operacion operacion)
            throws IOException {
        if (!metodo.equals(intercambio.getRequestMethod())) {
            intercambio.getResponseHeaders().set("Allow", metodo);
            Respuestas.enviarJson(intercambio, 405, "{\"error\":\"metodo no permitido\"}");
            return;
        }
        Respuesta respuesta;
        // Los catch van de lo particular a lo general: ExcepcionNegocio es la superclase de varias.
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

    /**
     * {@code GET /api/admin/vehiculos/opciones}: marcas del tipo y valores de cada lista del
     * formulario.
     *
     * @param parametros parámetros de la query
     * @return 200 con el objeto JSON de opciones
     * @throws DatoInvalidoException si el tipo falta o es inválido
     */
    private Respuesta opciones(Map<String, String> parametros) throws DatoInvalidoException {
        TipoVehiculo tipo = tipoWeb(parametros.get("tipo"));
        StringBuilder json = new StringBuilder("{\"marcas\":").append(elementos(servicio.buscarMarcas(tipo, "")))
                .append(",\"condiciones\":").append(valores(Condicion.values()))
                .append(",\"estados\":").append(valores(EstadoUnidad.values()))
                .append(",\"transmisiones\":").append(valores(Transmision.values()));
        // Listas propias de cada tipo.
        switch (tipo) {
            case AUTOMOVIL -> json.append(",\"carrocerias\":").append(valores(TipoCarroceria.values()));
            case CAMIONETA -> json.append(",\"cabinas\":").append(valores(TipoCabina.values()))
                    .append(",\"tracciones\":").append(valores(Traccion.values()));
            case MOTOCICLETA -> json.append(",\"estilos\":").append(valores(EstiloMotocicleta.values()));
        }
        return new Respuesta(200, json.append('}').toString());
    }

    /**
     * {@code GET /api/admin/vehiculos/modelos}: modelos de una marca en un tipo.
     *
     * @param parametros parámetros de la query
     * @return 200 con el arreglo JSON de modelos
     * @throws DatoInvalidoException si el tipo o la marca son inválidos
     */
    private Respuesta modelos(Map<String, String> parametros) throws DatoInvalidoException {
        TipoVehiculo tipo = tipoWeb(parametros.get("tipo"));
        int marcaId = entero(parametros.get("marcaId"), "marca", "Elija una marca de la lista.");
        return new Respuesta(200, elementos(servicio.listarModelos(marcaId, tipo)));
    }

    /**
     * {@code GET /api/admin/vehiculos/detalle}: un vehículo activo con su imagen web.
     *
     * @param parametros parámetros de la query
     * @return 200 con el objeto JSON del vehículo
     * @throws ExcepcionNegocio si no existe un vehículo activo con ese número de serie
     */
    private Respuesta detalle(Map<String, String> parametros) throws ExcepcionNegocio {
        Vehiculo vehiculo = vehiculoWeb(parametros.get("numeroSerie"));
        String imagen = imagenes == null ? null : imagenes.buscarImagenWeb(vehiculo.getId()).orElse(null);
        return new Respuesta(200, jsonDetalle(vehiculo, imagen));
    }

    /**
     * Guarda la imagen web del vehículo activo con ese número de serie (S7). El vehículo se busca
     * antes de leer el cuerpo, así un número de serie desconocido no escribe ningún archivo.
     *
     * @param parametros  parámetros de la query
     * @param intercambio petición cuyo cuerpo es la imagen
     * @return 200 con la ruta de la imagen, o 500 si no se pudo escribir el archivo
     * @throws IOException             si falla la lectura del cuerpo
     * @throws ExcepcionNegocio        si no existe el vehículo
     * @throws ImagenInvalidaException si la imagen es vacía, demasiado grande o de un formato no
     *                                 aceptado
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
        // Si falla guardar la ruta en la base, se borra el archivo recién escrito y se relanza.
        try {
            imagenes.guardarImagenWeb(vehiculo.getId(), ruta);
        } catch (PersistenciaException | IllegalStateException e) {
            almacen.descartar(ruta);
            throw e;
        }
        return new Respuesta(200, "{\"ok\":true,\"numeroSerie\":" + texto(vehiculo.getNumeroSerie())
                + ",\"imagen\":" + Respuestas.textoJson(ruta) + "}");
    }

    /**
     * {@code POST /api/admin/vehiculos/alta}: registra un vehículo nuevo.
     *
     * @param campos campos del formulario
     * @return 201 con el número de serie
     * @throws ExcepcionNegocio si algún dato no cumple las reglas o el número de serie ya existe
     */
    private Respuesta alta(Map<String, String> campos) throws ExcepcionNegocio {
        Vehiculo vehiculo = nuevo(tipoWeb(campos.get("tipo")));
        vehiculo.setNumeroSerie(campos.get("numeroSerie"));
        completar(vehiculo, campos);
        return new Respuesta(201, ok(servicio.registrar(vehiculo)));
    }

    /**
     * {@code POST /api/admin/vehiculos/editar}: modifica un vehículo; el tipo, el id y el número
     * de serie se toman del vehículo guardado, nunca del formulario.
     *
     * @param campos campos del formulario
     * @return 200 con el número de serie
     * @throws ExcepcionNegocio si no existe el vehículo o algún dato no cumple las reglas
     */
    private Respuesta editar(Map<String, String> campos) throws ExcepcionNegocio {
        Vehiculo actual = vehiculoWeb(campos.get("numeroSerie"));
        Vehiculo vehiculo = nuevo(actual.getTipo());
        vehiculo.setId(actual.getId());
        vehiculo.setNumeroSerie(actual.getNumeroSerie());
        completar(vehiculo, campos);
        servicio.modificar(vehiculo);
        return new Respuesta(200, ok(vehiculo));
    }

    // --- Del formulario al vehículo ---

    /**
     * Tipo de vehículo por su código, con los mismos mensajes que el listado de vehículos.
     *
     * @param tipo código del tipo (AUTOMOVIL, CAMIONETA, MOTOCICLETA)
     * @return el tipo
     * @throws DatoInvalidoException si falta o no es un tipo conocido
     */
    private static TipoVehiculo tipoWeb(String tipo) throws DatoInvalidoException {
        if (tipo == null || tipo.isEmpty()) {
            throw new DatoInvalidoException("tipo", ManejadorApiAdmin.ERROR_TIPO_FALTANTE);
        }
        return Arrays.stream(TipoVehiculo.values())
                .filter(candidato -> candidato.name().equals(tipo))
                .findFirst()
                .orElseThrow(() -> new DatoInvalidoException("tipo", ManejadorApiAdmin.ERROR_TIPO_INVALIDO));
    }

    /**
     * Crea un vehículo vacío de la subclase que corresponde al tipo.
     *
     * <p>[Polimorfismo] el resto del código trabaja con la referencia de tipo {@link Vehiculo}.
     *
     * @param tipo tipo de vehículo
     * @return un {@link Automovil}, {@link Camioneta} o {@link Motocicleta} nuevo
     */
    private static Vehiculo nuevo(TipoVehiculo tipo) {
        return switch (tipo) {
            case AUTOMOVIL -> new Automovil();
            case CAMIONETA -> new Camioneta();
            case MOTOCICLETA -> new Motocicleta();
        };
    }

    /**
     * Busca el vehículo activo con ese número de serie (VIN, o número de cuadro para una
     * motocicleta).
     *
     * @param numeroSerie número de serie
     * @return el vehículo
     * @throws ExcepcionNegocio si no existe o el número es inválido
     */
    private Vehiculo vehiculoWeb(String numeroSerie) throws ExcepcionNegocio {
        return servicio.buscarPorNumeroSerie(numeroSerie);
    }

    /**
     * Copia todos los campos salvo el número de serie. El modelo debe ser uno de los modelos de la
     * marca en el tipo del vehículo, como en la consola; el resto lo valida
     * {@link Vehiculo#validar()}.
     *
     * @param vehiculo vehículo a completar
     * @param campos   campos del formulario
     * @throws DatoInvalidoException si la marca, el modelo o un valor numérico o de lista es
     *                               inválido
     */
    private void completar(Vehiculo vehiculo, Map<String, String> campos) throws DatoInvalidoException {
        TipoVehiculo tipo = vehiculo.getTipo();
        int marcaId = entero(campos.get("marcaId"), "marca", ERROR_MODELO);
        int modeloId = entero(campos.get("modeloId"), "modelo", ERROR_MODELO);
        // El modelo se busca entre los de la marca y el tipo: un id ajeno se rechaza.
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
        // Pattern matching de instanceof: se verifica la subclase y se obtiene la variable ya convertida.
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

    /**
     * Constante de un enum por su código; un valor vacío es null, así {@link Vehiculo#validar()}
     * lo informa como faltante.
     *
     * <p>[Genéricos] {@code <E extends Enum<E>>} acepta cualquier enum; {@code Class<E>} permite
     * pedir sus constantes con {@link Class#getEnumConstants()}.
     *
     * @param <E>    tipo del enum
     * @param clase  clase del enum
     * @param codigo nombre de la constante, o vacío
     * @param campo  campo del formulario, para el mensaje de error
     * @return la constante, o null si el valor está vacío
     * @throws DatoInvalidoException si el código no corresponde a ninguna constante
     */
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

    /**
     * Número entero obligatorio.
     *
     * @param texto   texto del campo
     * @param campo   campo del formulario
     * @param mensaje mensaje si falta o no es un número
     * @return el número
     * @throws DatoInvalidoException si falta o no es un número entero
     */
    private static int entero(String texto, String campo, String mensaje) throws DatoInvalidoException {
        Integer valor = enteroOpcional(texto, campo, mensaje);
        if (valor == null) {
            throw new DatoInvalidoException(campo, mensaje);
        }
        // Unboxing automático de Integer a int.
        return valor;
    }

    /**
     * Número entero, o null cuando está vacío, así la regla del dominio informa el valor faltante.
     *
     * <p>[Wrapper] devuelve {@link Integer} para poder representar "sin valor" con null.
     *
     * @param texto   texto del campo
     * @param campo   campo del formulario
     * @param mensaje mensaje si no es un número
     * @return el número, o null
     * @throws DatoInvalidoException si no es un número entero
     */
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

    /**
     * Precio decimal, o null cuando está vacío.
     *
     * @param texto texto del campo, con punto decimal
     * @return el precio, o null
     * @throws DatoInvalidoException si no es un número
     */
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
     * Un vehículo con todos sus campos, cada opción como su descripción más su código, y la ruta
     * de su imagen web (o null); sin id interno.
     *
     * @param vehiculo vehículo a convertir
     * @param imagen   ruta pública de la imagen web, o null
     * @return el objeto JSON
     */
    static String jsonDetalle(Vehiculo vehiculo, String imagen) {
        // Los Integer null (año, kilometraje) se escriben como null gracias a StringBuilder.append(Object).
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

    /**
     * Agrega {@code "campo":"Descripción","campoCodigo":"CODIGO"}, o nulls.
     *
     * <p>[Genéricos] la cota múltiple {@code <E extends Enum<E> & Descriptible>} exige que
     * {@code E} sea un enum (para usar {@code name()}) y que además implemente la [Interfaz]
     * {@link Descriptible} (para usar {@code getDescripcion()}).
     *
     * @param <E>   tipo del enum
     * @param json  JSON en construcción
     * @param campo nombre del campo
     * @param valor constante, o null
     */
    private static <E extends Enum<E> & Descriptible> void opcion(StringBuilder json, String campo, E valor) {
        json.append(",\"").append(campo).append("\":")
                .append(valor == null ? "null" : Respuestas.textoJson(valor.getDescripcion()))
                .append(",\"").append(campo).append("Codigo\":")
                .append(valor == null ? "null" : Respuestas.textoJson(valor.name()));
    }

    /**
     * Convierte las constantes de un enum en un arreglo JSON de {@code {"codigo","descripcion"}}.
     *
     * <p>[Genéricos] misma cota múltiple que {@link #opcion(StringBuilder, String, Enum)}, con
     * varargs ({@code E...}); {@code @SafeVarargs} indica que el arreglo genérico solo se lee.
     *
     * @param <E>        tipo del enum
     * @param constantes constantes a convertir, p. ej. {@code Condicion.values()}
     * @return el arreglo JSON
     */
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

    /**
     * Convierte elementos del catálogo (marcas o modelos) en un arreglo JSON de
     * {@code {"id","nombre"}}.
     *
     * @param elementos elementos a convertir
     * @return el arreglo JSON
     */
    private static String elementos(List<ElementoCatalogo> elementos) {
        StringBuilder json = new StringBuilder("[");
        for (ElementoCatalogo elemento : elementos) {
            json.append(json.length() > 1 ? "," : "")
                    .append("{\"id\":").append(elemento.getId())
                    .append(",\"nombre\":").append(Respuestas.textoJson(elemento.getNombre())).append('}');
        }
        return json.append(']').toString();
    }

    /**
     * Respuesta de éxito {@code {"ok":true,"numeroSerie":"..."}}.
     *
     * @param vehiculo vehículo guardado
     * @return el objeto JSON
     */
    private static String ok(Vehiculo vehiculo) {
        return "{\"ok\":true,\"numeroSerie\":" + texto(vehiculo.getNumeroSerie()) + "}";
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

    /**
     * Texto JSON de un valor que admite null.
     *
     * @param valor texto, o null
     * @return el texto JSON, o {@code null} literal
     */
    private static String texto(String valor) {
        return valor == null ? "null" : Respuestas.textoJson(valor);
    }
}
