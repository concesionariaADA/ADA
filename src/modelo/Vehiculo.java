// Paquete de las clases del dominio.
package modelo;

// Importa la excepción propia que se lanza cuando un dato no cumple una regla.
import exception.DatoInvalidoException;

// Interfaz marcadora que permite serializar el objeto (requisito de un JavaBean).
import java.io.Serializable;
// [Wrapper] número decimal exacto, usado para el precio.
import java.math.BigDecimal;
// Año calendario actual, usado para validar el año de fabricación.
import java.time.Year;
// Utilidades para equals/hashCode que toleran null.
import java.util.Objects;
// Expresión regular compilada, usada para validar el VIN.
import java.util.regex.Pattern;

/**
 * Una unidad del stock de la concesionaria (RN16): los datos comunes de automóviles,
 * camionetas y motocicletas.
 *
 * <p>[Clase abstracta] no se puede instanciar con {@code new Vehiculo()}: solo existen
 * {@link Automovil}, {@link Camioneta} y {@link Motocicleta}. Declara los métodos abstractos
 * {@link #getTipo()}, {@link #getDetalleTipo()} y {@link #validarDatosPropios()}, que cada
 * subclase debe implementar.
 *
 * <p>[Herencia] es la superclase de los tres tipos de vehículo: ellos heredan sus atributos,
 * getters/setters y validaciones.
 *
 * <p>[Interfaz] implementa {@link Comercializable} (precio y si está a la venta) y
 * {@link Serializable}.
 *
 * <p>[JavaBean] atributos privados, constructor público sin argumentos en cada subclase,
 * getters/setters y {@link Serializable}. Los valores los valida la capa de negocio, no los
 * setters, así la consola y la web pueden armar un vehículo paso a paso. Los atributos numéricos
 * usan tipos [Wrapper] ({@link Integer}, {@link Long}, {@link BigDecimal}) para que "todavía no
 * cargado" sea {@code null}.
 *
 * <p>[POJO] vs [JavaBean]: un POJO es una clase Java común, sin dependencias de frameworks; un
 * JavaBean es un POJO que además sigue convenciones (atributos privados, constructor público sin
 * argumentos, getters/setters y {@code Serializable}). Esta jerarquía cumple ambas cosas.
 *
 * <p>[Patrón de diseño: Template Method] {@link #validar()} es {@code final}: fija el orden de la
 * validación (primero los datos comunes) y delega el paso variable en el método abstracto
 * {@link #validarDatosPropios()}, que implementa cada subclase. Del mismo modo
 * {@link #validarNumeroSerie(String)} es {@code final} y delega en el método "gancho"
 * {@link #validarFormatoNumeroSerie(String)}.
 *
 * <p>[Polimorfismo] {@link #toString()} llama a {@link #getTipo()} y {@link #getDetalleTipo()};
 * en ejecución se ejecuta la versión de la subclase real del objeto.
 *
 * <p>[Sobreescritura: equals/hashCode/toString] dos vehículos son iguales cuando tienen el mismo
 * tipo y número de serie (RN01: el número de serie es único).
 */
// [Clase abstracta] [Interfaz] clase abstracta que implementa Comercializable y Serializable.
public abstract class Vehiculo implements Comercializable, Serializable {

    // Versión de serialización de la clase.
    private static final long serialVersionUID = 1L;

    /** 17 letras y dígitos sin I, O ni Q (ISO 3779). */
    // Expresión regular del VIN compilada una sola vez (static final) para reutilizarla.
    private static final Pattern VIN = Pattern.compile("[A-HJ-NPR-Z0-9]{17}");

    /** Precio más alto que puede guardar el stock ({@code numeric(12,2)}). */
    // [Wrapper] constante pública con el precio máximo, creada desde texto para no perder precisión.
    public static final BigDecimal PRECIO_MAXIMO = new BigDecimal("9999999999.99");

    /** Id interno de la base de datos; {@code null} mientras el vehículo no se guardó. */
    // [Wrapper] id interno de la base de datos; null mientras el vehículo no se guardó.
    private Long id;
    /** Número de serie: VIN para autos y camionetas, número de cuadro para motos. */
    // Número de serie: VIN para autos y camionetas, número de cuadro para motos.
    private String numeroSerie;
    /** Id del modelo en el catálogo; {@code null} si no se eligió. */
    // [Wrapper] id del modelo en el catálogo; null si no se eligió.
    private Integer modeloId;
    /** Nombre de la marca, para mostrar. */
    // Nombre de la marca (para mostrar).
    private String marca;
    /** Nombre del modelo, para mostrar. */
    // Nombre del modelo (para mostrar).
    private String modelo;
    /** Año de fabricación; {@code null} si no se cargó. */
    // [Wrapper] año de fabricación; null si no se cargó.
    private Integer anio;
    /** Color de la unidad. */
    // Color de la unidad.
    private String color;
    /** Kilometraje; {@code null} si no se cargó. */
    // [Wrapper] kilometraje; null si no se cargó.
    private Integer kilometraje;
    /** Precio de venta. */
    // [Wrapper] precio de venta con decimales exactos.
    private BigDecimal precio;
    /** Condición: nueva o usada. */
    // Condición: nueva o usada (enum).
    private Condicion condicion;
    /** Estado comercial de la unidad. */
    // Estado comercial: disponible, reservada, vendida o fuera de exhibición (enum).
    private EstadoUnidad estado;
    /** Transmisión: automática o mecánica. */
    // Transmisión: automática o mecánica (enum).
    private Transmision transmision;

    /**
     * Constructor sin argumentos que invocan las subclases; deja todos los atributos en
     * {@code null}.
     */
    public Vehiculo() {
    }

    /**
     * Tipo del vehículo; cada subclase devuelve el suyo.
     *
     * @return tipo del vehículo
     */
    // [Clase abstracta] [Polimorfismo] método abstracto: sin cuerpo, lo implementa cada subclase.
    public abstract TipoVehiculo getTipo();

    /**
     * Datos propios del tipo que se muestran después de los datos comunes, por ejemplo
     * "Carrocería: Sedán". Cada subclase describe sus propios atributos.
     *
     * @return texto con los datos propios del tipo
     */
    // [Clase abstracta] [Polimorfismo] método abstracto implementado por cada subclase.
    public abstract String getDetalleTipo();

    /**
     * Valida las reglas de negocio del vehículo: primero los datos comunes y luego los de su
     * tipo mediante {@link #validarDatosPropios()}. Cada valor se valida con los mismos métodos
     * por campo que usa la consola mientras se tipean los datos, así los mensajes coinciden.
     *
     * @throws DatoInvalidoException con el primer valor que rompe una regla
     */
    // [Patrón de diseño: Template Method] método plantilla: final impide que una subclase cambie el orden.
    public final void validar() throws DatoInvalidoException {
        // Exige que haya número de serie.
        exigirNumeroSerie(numeroSerie);
        // El modelo del catálogo es obligatorio.
        if (modeloId == null) {
            // Si falta, lanza la excepción indicando el campo "modelo".
            throw new DatoInvalidoException("modelo", "El modelo es obligatorio.");
        }
        // Valida el año de fabricación (entre 1900 y el año próximo).
        validarAnio(anio);
        // Valida que el color no esté vacío.
        validarColor(color);
        // La condición (nueva/usada) es obligatoria.
        if (condicion == null) {
            // Si falta, lanza la excepción indicando el campo "condicion".
            throw new DatoInvalidoException("condicion", "La condición es obligatoria.");
        }
        // Valida el kilometraje según la condición (RN17).
        validarKilometraje(condicion, kilometraje);
        // Valida el precio (RN15 y precio máximo).
        validarPrecio(precio);
        // El estado comercial es obligatorio.
        if (estado == null) {
            // Si falta, lanza la excepción indicando el campo "estado".
            throw new DatoInvalidoException("estado", "El estado es obligatorio.");
        }
        // La transmisión es obligatoria.
        if (transmision == null) {
            // Si falta, lanza la excepción indicando el campo "transmision".
            throw new DatoInvalidoException("transmision", "La transmisión es obligatoria.");
        }
        // [Polimorfismo] paso variable del Template Method: se ejecuta la versión de la subclase real.
        validarDatosPropios();
    }

    /**
     * Valida los atributos del tipo concreto. Lo llama {@link #validar()} cuando los datos
     * comunes ya son válidos.
     *
     * @throws DatoInvalidoException con el primer valor que rompe una regla
     */
    // [Clase abstracta] [Patrón de diseño: Template Method] paso abstracto; protected: solo para subclases.
    protected abstract void validarDatosPropios() throws DatoInvalidoException;

    // ------------------------------------------------------------ reglas por campo

    /**
     * Valida un número de serie para este tipo de vehículo apenas se tipea: es obligatorio y su
     * formato depende del tipo (VIN para autos y camionetas, D12; número de cuadro libre para
     * motos, RN22). La unicidad (RN01) necesita el stock, por eso la controla la capa de negocio.
     *
     * @param numeroSerie número de serie tipeado; se ignoran los espacios alrededor y las mayúsculas/minúsculas
     * @throws DatoInvalidoException si está vacío o tiene un formato incorrecto
     */
    // [Patrón de diseño: Template Method] final: siempre exige el valor y luego delega el formato en el gancho.
    public final void validarNumeroSerie(String numeroSerie) throws DatoInvalidoException {
        // Exige que el número de serie no esté vacío.
        exigirNumeroSerie(numeroSerie);
        // [Polimorfismo] normaliza (sin espacios, en mayúsculas) y valida el formato según la subclase.
        validarFormatoNumeroSerie(numeroSerie.trim().toUpperCase());
    }

    /**
     * Valida el formato de un número de serie no vacío, ya recortado y en mayúsculas. Por
     * defecto acepta cualquier texto; autos y camionetas exigen un VIN.
     *
     * @param numeroSerie número de serie a validar
     * @throws DatoInvalidoException si el formato es incorrecto
     */
    // [Polimorfismo] método "gancho" con implementación por defecto; Automovil y Camioneta lo sobreescriben.
    protected void validarFormatoNumeroSerie(String numeroSerie) throws DatoInvalidoException {
        // Cualquier texto no vacío es un número de cuadro válido.
    }

    /**
     * Valida el año de fabricación: entre 1900 y el año próximo.
     *
     * @param anio año de fabricación a validar
     * @throws DatoInvalidoException si falta o está fuera de rango
     */
    // Método estático: la consola lo usa para validar el año apenas se tipea.
    public static void validarAnio(Integer anio) throws DatoInvalidoException {
        // Calcula el año máximo permitido: el año actual más uno.
        int anioMaximo = Year.now().getValue() + 1;
        // [Wrapper] controla null antes de comparar (la comparación hace unboxing de Integer a int).
        if (anio == null || anio < 1900 || anio > anioMaximo) {
            // Fuera de rango o faltante: lanza la excepción indicando el campo "anio".
            throw new DatoInvalidoException("anio", "El año debe estar entre 1900 y " + anioMaximo + ".");
        }
    }

    /**
     * Valida que el color no esté vacío.
     *
     * @param color color a validar
     * @throws DatoInvalidoException si falta
     */
    // Método estático reutilizado por la consola y por validar().
    public static void validarColor(String color) throws DatoInvalidoException {
        // Controla que el color no sea null ni solo espacios.
        if (estaVacio(color)) {
            // Si está vacío, lanza la excepción indicando el campo "color".
            throw new DatoInvalidoException("color", "El color es obligatorio.");
        }
    }

    /**
     * Valida el kilometraje: nunca negativo, 0 para una unidad nueva y más de 0 para una usada
     * (RN17). Sin condición solo se aplican las dos primeras reglas.
     *
     * @param condicion condición de la unidad; puede ser {@code null}
     * @param kilometraje kilometraje a validar
     * @throws DatoInvalidoException con la primera regla que no se cumple
     */
    // Método estático reutilizado por la consola y por validar().
    public static void validarKilometraje(Condicion condicion, Integer kilometraje) throws DatoInvalidoException {
        // El kilometraje es obligatorio.
        if (kilometraje == null) {
            // Si falta, lanza la excepción indicando el campo "kilometraje".
            throw new DatoInvalidoException("kilometraje", "El kilometraje es obligatorio.");
        }
        // [Wrapper] unboxing: compara el Integer como int; no puede ser negativo.
        if (kilometraje < 0) {
            // Kilometraje negativo: lanza la excepción.
            throw new DatoInvalidoException("kilometraje", "El kilometraje no puede ser negativo.");
        }
        // Una unidad nueva debe tener exactamente 0 km (RN17); los enums se comparan con ==.
        if (condicion == Condicion.NUEVA && kilometraje != 0) {
            // Unidad nueva con kilómetros: lanza la excepción.
            throw new DatoInvalidoException("kilometraje", "Una unidad nueva tiene 0 km.");
        }
        // Una unidad usada debe tener más de 0 km (RN17).
        if (condicion == Condicion.USADA && kilometraje <= 0) {
            // Unidad usada sin kilómetros: lanza la excepción.
            throw new DatoInvalidoException("kilometraje", "Una unidad usada tiene más de 0 km.");
        }
    }

    /**
     * Valida el precio: mayor a cero (RN15) y no mayor que {@link #PRECIO_MAXIMO}.
     *
     * @param precio precio a validar
     * @throws DatoInvalidoException si falta, no es positivo o es demasiado grande
     */
    // Método estático reutilizado por la consola y por validar().
    public static void validarPrecio(BigDecimal precio) throws DatoInvalidoException {
        // [Wrapper] signum() devuelve -1, 0 o 1 según el signo del BigDecimal; debe ser positivo.
        if (precio == null || precio.signum() <= 0) {
            // Falta o no es positivo: lanza la excepción indicando el campo "precio".
            throw new DatoInvalidoException("precio", "El precio debe ser mayor a cero.");
        }
        // [Wrapper] compareTo compara BigDecimal por valor; mayor que 0 significa que supera el máximo.
        if (precio.compareTo(PRECIO_MAXIMO) > 0) {
            // Supera el máximo: lanza la excepción mostrando el tope sin notación científica.
            throw new DatoInvalidoException("precio",
                    "El precio no puede superar " + PRECIO_MAXIMO.toPlainString() + ".");
        }
    }

    /** Exige un número de serie; lo comparten {@link #validar()} y {@link #validarNumeroSerie(String)}. */
    // Método privado auxiliar: evita repetir la misma validación en dos lugares.
    private static void exigirNumeroSerie(String numeroSerie) throws DatoInvalidoException {
        // Controla que no sea null ni solo espacios.
        if (estaVacio(numeroSerie)) {
            // Si está vacío, lanza la excepción indicando el campo "numeroSerie".
            throw new DatoInvalidoException("numeroSerie", "El número de serie es obligatorio.");
        }
    }

    /**
     * Valida que un número de serie sea un número de chasis (VIN), el identificador de autos y
     * camionetas (D12). Se ignoran las mayúsculas/minúsculas y los espacios alrededor.
     *
     * @param numeroSerie número de serie a validar; no debe ser {@code null}
     * @throws DatoInvalidoException si no tiene 17 caracteres, letras y números, sin I, O ni Q
     */
    // Método protegido y estático: lo usan las subclases Automovil y Camioneta (herencia).
    protected static void validarVin(String numeroSerie) throws DatoInvalidoException {
        // Normaliza el texto y lo compara completo contra la expresión regular del VIN.
        if (!VIN.matcher(numeroSerie.trim().toUpperCase()).matches()) {
            // No es un VIN válido: lanza la excepción indicando el campo "numeroSerie".
            throw new DatoInvalidoException("numeroSerie",
                    "El número de chasis (VIN) debe tener 17 caracteres, letras y números, sin I, O ni Q.");
        }
    }

    /**
     * Indica si un texto es null o solo tiene espacios.
     *
     * @param texto texto a revisar
     * @return {@code true} si es {@code null}, vacío o solo tiene espacios
     */
    // Método auxiliar protegido, disponible para las subclases.
    protected static boolean estaVacio(String texto) {
        // isBlank() es true para "" o para texto con solo espacios; se controla null primero.
        return texto == null || texto.isBlank();
    }

    /** Un vehículo está a la venta solo mientras está disponible (RN02). */
    // [Interfaz] [Polimorfismo] @Override: implementa el método de la interfaz Comercializable.
    @Override
    public boolean estaALaVenta() {
        // Está a la venta solo si su estado es DISPONIBLE.
        return estado == EstadoUnidad.DISPONIBLE;
    }

    /**
     * Devuelve el id interno de la base de datos.
     *
     * @return el id, o {@code null} si el vehículo todavía no se guardó
     */
    // [JavaBean] getter del id.
    public Long getId() {
        // Devuelve el id interno.
        return id;
    }

    /**
     * Asigna el id interno; lo usa la persistencia al guardar.
     *
     * @param id id interno a asignar
     */
    // [JavaBean] setter del id (lo asigna la persistencia al guardar).
    public void setId(Long id) {
        // Asigna el id recibido al atributo.
        this.id = id;
    }

    /**
     * Número de chasis (VIN) para autos y camionetas (D12), número de cuadro para motos (RN22).
     *
     * @return número de serie, o {@code null} si no se cargó
     */
    // [JavaBean] getter del número de serie.
    public String getNumeroSerie() {
        // Devuelve el número de serie.
        return numeroSerie;
    }

    /**
     * Asigna el número de serie sin validarlo.
     *
     * @param numeroSerie número de serie a asignar
     */
    // [JavaBean] setter del número de serie.
    public void setNumeroSerie(String numeroSerie) {
        // Asigna el número de serie recibido al atributo.
        this.numeroSerie = numeroSerie;
    }

    /**
     * Id del modelo del catálogo ({@code modelo.id}).
     *
     * @return id del modelo, o {@code null} si no se eligió
     */
    // [JavaBean] getter del id de modelo.
    public Integer getModeloId() {
        // Devuelve el id del modelo.
        return modeloId;
    }

    /**
     * Asigna el id del modelo del catálogo.
     *
     * @param modeloId id del modelo a asignar
     */
    // [JavaBean] setter del id de modelo.
    public void setModeloId(Integer modeloId) {
        // Asigna el id de modelo recibido al atributo.
        this.modeloId = modeloId;
    }

    /**
     * Devuelve el nombre de la marca, para mostrar.
     *
     * @return nombre de la marca
     */
    // [JavaBean] getter de la marca.
    public String getMarca() {
        // Devuelve el nombre de la marca.
        return marca;
    }

    /**
     * Asigna el nombre de la marca.
     *
     * @param marca nombre de la marca a asignar
     */
    // [JavaBean] setter de la marca.
    public void setMarca(String marca) {
        // Asigna la marca recibida al atributo.
        this.marca = marca;
    }

    /**
     * Devuelve el nombre del modelo, para mostrar.
     *
     * @return nombre del modelo
     */
    // [JavaBean] getter del modelo.
    public String getModelo() {
        // Devuelve el nombre del modelo.
        return modelo;
    }

    /**
     * Asigna el nombre del modelo.
     *
     * @param modelo nombre del modelo a asignar
     */
    // [JavaBean] setter del modelo.
    public void setModelo(String modelo) {
        // Asigna el modelo recibido al atributo.
        this.modelo = modelo;
    }

    /**
     * Devuelve el año de fabricación.
     *
     * @return el año, o {@code null} si no se cargó
     */
    // [JavaBean] getter del año.
    public Integer getAnio() {
        // Devuelve el año de fabricación.
        return anio;
    }

    /**
     * Asigna el año de fabricación sin validarlo.
     *
     * @param anio año a asignar
     */
    // [JavaBean] setter del año.
    public void setAnio(Integer anio) {
        // Asigna el año recibido al atributo.
        this.anio = anio;
    }

    /**
     * Devuelve el color de la unidad.
     *
     * @return el color
     */
    // [JavaBean] getter del color.
    public String getColor() {
        // Devuelve el color.
        return color;
    }

    /**
     * Asigna el color sin validarlo.
     *
     * @param color color a asignar
     */
    // [JavaBean] setter del color.
    public void setColor(String color) {
        // Asigna el color recibido al atributo.
        this.color = color;
    }

    /**
     * Devuelve el kilometraje.
     *
     * @return el kilometraje, o {@code null} si no se cargó
     */
    // [JavaBean] getter del kilometraje.
    public Integer getKilometraje() {
        // Devuelve el kilometraje.
        return kilometraje;
    }

    /**
     * Asigna el kilometraje sin validarlo.
     *
     * @param kilometraje kilometraje a asignar
     */
    // [JavaBean] setter del kilometraje.
    public void setKilometraje(Integer kilometraje) {
        // Asigna el kilometraje recibido al atributo.
        this.kilometraje = kilometraje;
    }

    // [Interfaz] [Polimorfismo] @Override: implementa getPrecio() de Comercializable (también es el getter JavaBean).
    @Override
    public BigDecimal getPrecio() {
        // Devuelve el precio.
        return precio;
    }

    /**
     * Asigna el precio de venta sin validarlo.
     *
     * @param precio precio a asignar
     */
    // [JavaBean] setter del precio.
    public void setPrecio(BigDecimal precio) {
        // Asigna el precio recibido al atributo.
        this.precio = precio;
    }

    /**
     * Devuelve la condición (nueva o usada).
     *
     * @return la condición, o {@code null} si no se cargó
     */
    // [JavaBean] getter de la condición.
    public Condicion getCondicion() {
        // Devuelve la condición (nueva/usada).
        return condicion;
    }

    /**
     * Asigna la condición sin validarla.
     *
     * @param condicion condición a asignar
     */
    // [JavaBean] setter de la condición.
    public void setCondicion(Condicion condicion) {
        // Asigna la condición recibida al atributo.
        this.condicion = condicion;
    }

    /**
     * Devuelve el estado comercial.
     *
     * @return el estado, o {@code null} si no se cargó
     */
    // [JavaBean] getter del estado.
    public EstadoUnidad getEstado() {
        // Devuelve el estado comercial.
        return estado;
    }

    /**
     * Asigna el estado comercial sin validarlo.
     *
     * @param estado estado a asignar
     */
    // [JavaBean] setter del estado.
    public void setEstado(EstadoUnidad estado) {
        // Asigna el estado recibido al atributo.
        this.estado = estado;
    }

    /**
     * Devuelve la transmisión.
     *
     * @return la transmisión, o {@code null} si no se cargó
     */
    // [JavaBean] getter de la transmisión.
    public Transmision getTransmision() {
        // Devuelve la transmisión.
        return transmision;
    }

    /**
     * Asigna la transmisión sin validarla.
     *
     * @param transmision transmisión a asignar
     */
    // [JavaBean] setter de la transmisión.
    public void setTransmision(Transmision transmision) {
        // Asigna la transmisión recibida al atributo.
        this.transmision = transmision;
    }

    // [Sobreescritura: equals/hashCode/toString] @Override: redefine equals heredado de Object.
    @Override
    public boolean equals(Object otro) {
        // Si es el mismo objeto en memoria, son iguales.
        if (this == otro) {
            // Misma referencia: devuelve true.
            return true;
        }
        // Si el otro es null o de otra clase concreta (por ejemplo Automovil vs Motocicleta), no son iguales.
        if (otro == null || getClass() != otro.getClass()) {
            // Distinto tipo o null: devuelve false.
            return false;
        }
        // Mismo tipo: son iguales si tienen el mismo número de serie (RN01); Objects.equals tolera null.
        return Objects.equals(numeroSerie, ((Vehiculo) otro).numeroSerie);
    }

    // [Sobreescritura: equals/hashCode/toString] @Override: coherente con equals (mismos campos).
    @Override
    public int hashCode() {
        // Calcula el hash con la clase concreta y el número de serie, así sirve en HashSet/HashMap.
        return Objects.hash(getClass(), numeroSerie);
    }

    /**
     * Una línea con los datos del TFI, empezando por el número de serie con el que busca el
     * usuario (el id es interno y nunca se muestra), por ejemplo "8AJBA3CD1N1234567 Automóvil
     * Toyota Corolla 2024, Blanco, Nueva 0 km, ...".
     */
    // [Sobreescritura: equals/hashCode/toString] [Polimorfismo] @Override: redefine toString de Object.
    @Override
    public String toString() {
        // Arma el texto: número de serie, tipo (getTipo() polimórfico), marca, modelo y año...
        return numeroSerie + " " + getTipo().getDescripcion() + " " + marca + " " + modelo + " " + anio
                // ...color y condición ("-" si la condición es null)...
                + ", " + color + ", " + (condicion == null ? "-" : condicion.getDescripcion())
                // ...kilometraje y precio sin notación científica ("-" si el precio es null)...
                + " " + kilometraje + " km, $ " + (precio == null ? "-" : precio.toPlainString())
                // ...estado entre corchetes y el detalle propio de la subclase (getDetalleTipo() polimórfico).
                + " [" + (estado == null ? "-" : estado.getDescripcion()) + "] - " + getDetalleTipo();
    }

    /**
     * Etiqueta de un valor enum opcional, "-" cuando no está cargado.
     *
     * @param valor constante a describir; puede ser {@code null}
     * @return la descripción de {@code valor}, o "-" si es {@code null}
     */
    // [Polimorfismo] recibe cualquier enum que implemente Descriptible (interfaz como tipo del parámetro).
    protected static String describir(Descriptible valor) {
        // Si es null devuelve "-"; si no, llama a getDescripcion() del enum concreto.
        return valor == null ? "-" : valor.getDescripcion();
    }
}
