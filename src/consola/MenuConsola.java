package consola;

import modelo.Automovil;
import modelo.Camioneta;
import modelo.Condicion;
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
import persistencia.ElementoCatalogo;
import exception.PersistenciaException;
import servicio.ServicioStock;

import java.io.InputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Menú interactivo de consola del stock de vehículos (eje 8 del TFI): listar, dar de alta,
 * buscar, modificar, dar de baja y resumir el stock.
 *
 * <p>[Capa de presentación: consola] "Diseño vs. Negocio": esta clase solo es presentación. Lee
 * y convierte lo que se escribe con las clases [Wrapper] ({@link Integer#valueOf(String)},
 * {@link BigDecimal}) y muestra los resultados; no decide reglas de negocio. Cada valor se
 * controla apenas se escribe: primero su formato aquí (los campos numéricos aceptan solo
 * dígitos) y después su regla de negocio con los métodos por campo de {@link Vehiculo} y sus
 * subclases y con {@link ServicioStock#verificarNumeroSerieDisponible}. Un valor inválido
 * muestra su mensaje con {@code "⚠ "} y se vuelve a pedir solo ese valor, conservando todo lo
 * que ya se escribió. {@link ServicioStock} igual controla el vehículo completo al guardarlo;
 * una {@link ExcepcionNegocio} en ese momento se muestra con el mismo prefijo y una
 * {@link PersistenciaException} se informa como error de base de datos. En los dos casos el
 * menú sigue.
 *
 * <p>[Data-entry] en el alta los datos obligatorios se marcan con un asterisco; en la
 * modificación un Enter vacío conserva el valor actual, por eso no se marca nada. Cada dato se
 * vuelve a pedir hasta que sea válido ({@code leerDato}, {@code elegir}, {@code leerEnRango}).
 *
 * <p>La modificación y la baja buscan el vehículo por su número de serie (VIN o número de
 * cuadro), el identificador que conoce el usuario; el id interno nunca se pide ni se muestra.
 *
 * <p>[Patrón de diseño: Inyección de dependencias] la entrada, la salida y el servicio se
 * reciben por constructor, así el menú funciona igual en una terminal real y en los tests. El
 * fin de la entrada (EOF) termina el menú sin excepción.
 *
 * <p>[Excepciones] usa dos excepciones internas: {@code FinDeEntrada} (no verificada, corta la
 * operación en curso cuando se acaba la entrada) y {@code FormatoInvalido} (verificada, formato
 * incorrecto); además captura las excepciones propias del negocio.
 *
 * <p>[Genéricos] {@code leerDato} y {@code elegir} son métodos genéricos; las interfaces
 * funcionales {@code Conversor<T>} y {@code Regla<T>} se implementan con lambdas y referencias a
 * métodos. [Colecciones] usa {@link List} y {@link Map}.
 *
 * <p>[Polimorfismo] [Herencia] crea {@link Automovil}, {@link Camioneta} o {@link Motocicleta}
 * según el tipo elegido y los trata como {@link Vehiculo}.
 */
public class MenuConsola {

    /** Cantidad máxima de marcas o modelos que se listan de una vez. */
    private static final int MAXIMO_LISTADO = 20;

    /** Prefijo de los mensajes de advertencia. */
    private static final String AVISO = "⚠ ";
    /** Marca de un dato obligatorio en las preguntas del alta. */
    private static final String OBLIGATORIO = "*";

    // Mensajes de error de formato que se muestran al usuario.
    private static final String DATO_OBLIGATORIO = "El dato es obligatorio.";
    private static final String ENTERO_INVALIDO =
            "Ingrese un número entero. Use solo dígitos, sin letras, signos ni espacios.";
    private static final String IMPORTE_INVALIDO = "Ingrese un importe numérico: solo dígitos y hasta 2 "
            + "decimales con punto o coma, sin letras, signos ni espacios, por ejemplo 15000000.50.";
    private static final String NUMERO_NEGATIVO = "No se admiten números negativos.";
    private static final String NUMERO_GRANDE = "El número es demasiado grande.";
    private static final String DECIMALES_DE_MAS = "El precio admite como máximo 2 decimales.";

    /** Solo dígitos ASCII ({@code \d} sin UNICODE_CHARACTER_CLASS). */
    private static final Pattern DIGITOS = Pattern.compile("\\d+");
    /** Dígitos con una parte decimal opcional después de un punto o una coma. */
    private static final Pattern IMPORTE = Pattern.compile("(\\d+)(?:[.,](\\d+))?");
    /** Un número con signo menos: se informa como negativo y no como formato incorrecto. */
    private static final Pattern NEGATIVO = Pattern.compile("-\\d+(?:[.,]\\d+)?");
    /** Cantidad máxima de decimales del precio. */
    private static final int MAXIMO_DECIMALES = 2;
    /** Texto del menú principal, una opción por línea. */
    private static final String MENU_PRINCIPAL = String.join(System.lineSeparator(),
            "=== ADA - Concesionaria ===",
            "1. Listar stock",
            "2. Alta de vehículo",
            "3. Buscar por marca",
            "4. Modificar vehículo",
            "5. Baja de vehículo",
            "6. Resumen por tipo",
            "0. Salir");
    /** Número de la última opción del menú principal. */
    private static final int OPCION_MAXIMA = 6;

    /** Capa de negocio del stock (inyectada por el constructor). */
    private final ServicioStock servicio;
    /** Lector de las líneas que escribe el usuario. */
    private final Scanner entrada;
    /** Dónde se muestran las preguntas y los resultados. */
    private final PrintStream salida;

    /**
     * Indica que se terminó la entrada (EOF); corta la operación en curso y termina el menú.
     *
     * <p>[Herencia] [Excepciones] extiende {@link RuntimeException} (no verificada) para poder
     * salir desde cualquier lectura sin declararla en cada método.
     */
    private static final class FinDeEntrada extends RuntimeException {
        private static final long serialVersionUID = 1L;

        /** Crea la excepción sin mensaje, sin causa y sin stack trace (no se muestra nunca). */
        FinDeEntrada() {
            super(null, null, false, false);
        }
    }

    /**
     * Un valor escrito con formato incorrecto; se muestra su mensaje y se vuelve a pedir el valor.
     *
     * <p>[Herencia] [Excepciones] extiende {@link Exception} (verificada).
     */
    private static final class FormatoInvalido extends Exception {
        private static final long serialVersionUID = 1L;

        /**
         * Crea la excepción con el mensaje para el usuario, sin stack trace.
         *
         * @param mensaje mensaje para el usuario
         */
        FormatoInvalido(String mensaje) {
            super(mensaje, null, false, false);
        }
    }

    /**
     * Convierte una línea escrita en un valor, o informa por qué tiene formato incorrecto.
     *
     * <p>[Interfaz] [Genéricos] interfaz funcional; {@code T} es el tipo del valor convertido.
     *
     * @param <T> tipo del valor convertido
     */
    @FunctionalInterface
    private interface Conversor<T> {
        /**
         * Convierte la línea.
         *
         * @param texto línea escrita (ya recortada)
         * @return el valor convertido
         * @throws FormatoInvalido si el formato es incorrecto
         */
        T convertir(String texto) throws FormatoInvalido;
    }

    /**
     * Regla de negocio que debe cumplir un valor ya convertido; se delega en la capa de negocio.
     *
     * <p>[Interfaz] [Genéricos] interfaz funcional; {@code T} es el tipo del valor a validar.
     *
     * @param <T> tipo del valor a validar
     */
    @FunctionalInterface
    private interface Regla<T> {
        /**
         * Valida el valor.
         *
         * @param valor valor a validar
         * @throws ExcepcionNegocio si no cumple la regla
         */
        void validar(T valor) throws ExcepcionNegocio;
    }

    /**
     * Crea el menú.
     *
     * @param servicio capa de negocio del stock
     * @param entrada  entrada del usuario, leída como líneas de texto UTF-8
     * @param salida   dónde se muestran las preguntas y los resultados
     */
    public MenuConsola(ServicioStock servicio, InputStream entrada, PrintStream salida) {
        this.servicio = servicio;
        this.entrada = new Scanner(entrada, StandardCharsets.UTF_8);
        this.salida = salida;
    }

    /**
     * Muestra el menú principal y ejecuta las operaciones elegidas hasta que el usuario elige
     * "0. Salir" o se termina la entrada.
     */
    public void ejecutar() {
        try {
            // Bucle principal del menú: se repite hasta elegir 0 (return) o hasta el EOF (FinDeEntrada).
            while (true) {
                salida.println(MENU_PRINCIPAL);
                int opcion = leerOpcionMenu();
                if (opcion == 0) {
                    salida.println("¡Hasta luego!");
                    return;
                }
                ejecutarOpcion(opcion);
                salida.println();
            }
        } catch (FinDeEntrada fin) {
            salida.println();
        } finally {
            salida.flush();
        }
    }

    /**
     * Lee una opción del menú principal, volviendo a pedirla mientras no sea un número entre 0
     * y 6.
     *
     * @return la opción elegida
     */
    private int leerOpcionMenu() {
        while (true) {
            // [Wrapper] aEntero devuelve Integer: null significa "no es un número válido".
            Integer opcion = aEntero(leerLinea("Opción: "));
            if (opcion != null && opcion >= 0 && opcion <= OPCION_MAXIMA) {
                return opcion;
            }
            salida.println(AVISO + "Opción inválida, ingrese un número entre 0 y " + OPCION_MAXIMA + ".");
        }
    }

    /**
     * Ejecuta una operación; los errores de negocio y de base de datos se muestran y el menú
     * sigue.
     *
     * @param opcion opción del menú, de 1 a 6
     */
    private void ejecutarOpcion(int opcion) {
        try {
            switch (opcion) {
                case 1 -> listarStock();
                case 2 -> altaVehiculo();
                case 3 -> buscarPorMarca();
                case 4 -> modificarVehiculo();
                case 5 -> bajaVehiculo();
                case 6 -> resumenPorTipo();
                default -> throw new IllegalStateException("Unexpected option: " + opcion);
            }
        } catch (ExcepcionNegocio e) {
            // Regla de negocio violada: el mensaje de la excepción propia ya está listo para mostrar.
            salida.println(AVISO + e.getMessage());
        } catch (PersistenciaException e) {
            salida.println(AVISO + "Error de base de datos: " + e.getMessage());
        }
    }

    // ---------------------------------------------------------------- operaciones

    /** 1. Muestra todos los vehículos activos, uno por línea. */
    private void listarStock() {
        imprimirVehiculos(servicio.listarStock(), "No hay vehículos en stock.");
    }

    /**
     * 2. Pide todos los datos de un vehículo nuevo, incluido su estado (S13), y lo registra.
     * Cada dato se controla apenas se escribe y se vuelve a pedir hasta que sea válido.
     *
     * @throws ExcepcionNegocio si el servicio rechaza el vehículo al guardarlo
     */
    private void altaVehiculo() throws ExcepcionNegocio {
        salida.println("(" + OBLIGATORIO + ") Dato obligatorio");
        TipoVehiculo tipo = elegir(obligatorio("Tipo de vehículo"), TipoVehiculo.class, null);
        ElementoCatalogo marca = elegirMarca(tipo);
        ElementoCatalogo modelo = elegirModelo(marca, tipo);

        // [Polimorfismo] se crea la subclase del tipo elegido y se la maneja como Vehiculo.
        Vehiculo vehiculo = crearVehiculo(tipo);
        vehiculo.setMarca(marca.getNombre());
        vehiculo.setModeloId(modelo.getId());
        vehiculo.setModelo(modelo.getNombre());
        String preguntaSerie = tipo == TipoVehiculo.MOTOCICLETA
                ? "Número de cuadro"
                : "Número de chasis (VIN, 17 caracteres)";
        // Cada leerDato recibe: pregunta, valor actual (null = obligatorio), conversor y regla.
        // La regla del número de serie combina el formato (Vehiculo) y que no esté repetido (RN01).
        vehiculo.setNumeroSerie(leerDato(pregunta(obligatorio(preguntaSerie)), null, MenuConsola::comoTexto,
                serie -> {
                    vehiculo.validarNumeroSerie(serie);
                    servicio.verificarNumeroSerieDisponible(serie, null);
                }));
        vehiculo.setAnio(leerDato(pregunta(obligatorio("Año")), null, MenuConsola::aEnteroNoNegativo,
                Vehiculo::validarAnio));
        vehiculo.setColor(leerDato(pregunta(obligatorio("Color")), null, MenuConsola::comoTexto,
                Vehiculo::validarColor));
        Condicion condicion = elegir(obligatorio("Condición"), Condicion.class, null);
        vehiculo.setCondicion(condicion);
        // Una unidad nueva tiene 0 km (RN17), por eso el kilometraje solo se pide para las usadas.
        vehiculo.setKilometraje(condicion == Condicion.NUEVA
                ? Integer.valueOf(0)
                : leerDato(pregunta(obligatorio("Kilometraje")), null, MenuConsola::aEnteroNoNegativo,
                        km -> Vehiculo.validarKilometraje(condicion, km)));
        vehiculo.setEstado(elegir(obligatorio("Estado"), EstadoUnidad.class, null));
        vehiculo.setPrecio(leerDato(pregunta(obligatorio("Precio")), null, MenuConsola::aImporte,
                Vehiculo::validarPrecio));
        vehiculo.setTransmision(elegir(obligatorio("Transmisión"), Transmision.class, null));
        cargarDatosPropios(vehiculo);

        // La capa de negocio vuelve a validar todo el vehículo antes de guardarlo.
        Vehiculo registrado = servicio.registrar(vehiculo);
        salida.println("✔ Vehículo registrado: " + registrado);
    }

    /**
     * 3. Lista los vehículos cuya marca contiene el texto escrito.
     *
     * @throws ExcepcionNegocio si el texto está vacío
     */
    private void buscarPorMarca() throws ExcepcionNegocio {
        String texto = leerLinea("Marca a buscar: ");
        imprimirVehiculos(servicio.buscarPorMarca(texto), "No se encontraron vehículos.");
    }

    /**
     * 4. Cambia precio, color, condición, kilometraje y estado de un vehículo; un Enter vacío
     * conserva cada valor y uno inválido se vuelve a pedir enseguida. La condición se pide antes
     * que el kilometraje (S12): una unidad nueva queda con 0 km sin preguntar; para una usada se
     * pide el kilometraje, y Enter conserva el actual solo si ya es mayor que 0.
     *
     * @throws ExcepcionNegocio si el servicio rechaza los cambios al guardarlos
     */
    private void modificarVehiculo() throws ExcepcionNegocio {
        Vehiculo vehiculo = leerVehiculoPorNumeroSerie();
        salida.println(vehiculo);
        salida.println("Presione Enter para conservar el valor actual.");
        // Aquí se pasa el valor actual a leerDato: un Enter vacío lo conserva.
        vehiculo.setPrecio(leerDato("Precio [" + mostrar(vehiculo.getPrecio()) + "]: ", vehiculo.getPrecio(),
                MenuConsola::aImporte, Vehiculo::validarPrecio));
        vehiculo.setColor(leerDato("Color [" + vehiculo.getColor() + "]: ", vehiculo.getColor(),
                MenuConsola::comoTexto, Vehiculo::validarColor));
        Condicion condicion = elegir("Condición", Condicion.class, vehiculo.getCondicion());
        vehiculo.setCondicion(condicion);
        if (condicion == Condicion.NUEVA) {
            // Una unidad nueva tiene 0 km (RN17), por eso no se pide el kilometraje.
            vehiculo.setKilometraje(0);
        } else {
            // Un usado con 0 km debe cargar su kilometraje real: no se ofrece conservar el 0.
            Integer actual = vehiculo.getKilometraje();
            boolean conservable = actual != null && actual > 0;
            vehiculo.setKilometraje(leerDato(conservable ? "Kilometraje [" + actual + "]: " : "Kilometraje: ",
                    conservable ? actual : null, MenuConsola::aEnteroNoNegativo,
                    km -> Vehiculo.validarKilometraje(condicion, km)));
        }
        vehiculo.setEstado(elegir("Estado", EstadoUnidad.class, vehiculo.getEstado()));

        Vehiculo modificado = servicio.modificar(vehiculo);
        salida.println("✔ Vehículo modificado: " + modificado);
    }

    /**
     * 5. Muestra el vehículo y lo da de baja solo después de una "s" explícita.
     *
     * @throws ExcepcionNegocio si el vehículo ya no está activo
     */
    private void bajaVehiculo() throws ExcepcionNegocio {
        Vehiculo vehiculo = leerVehiculoPorNumeroSerie();
        salida.println(vehiculo);
        // Se repite hasta recibir "s" o "n" (sin distinguir mayúsculas).
        while (true) {
            String respuesta = leerLinea("¿Confirma la baja? (s/n): ").toLowerCase(Locale.ROOT);
            if (respuesta.equals("s")) {
                servicio.darDeBaja(vehiculo.getId());
                salida.println("✔ Vehículo dado de baja.");
                return;
            }
            if (respuesta.equals("n")) {
                salida.println("Baja cancelada.");
                return;
            }
            salida.println(AVISO + "Responda s o n.");
        }
    }

    /** 6. Muestra cuántos vehículos activos hay de cada tipo y el total. */
    private void resumenPorTipo() {
        // [Colecciones] EnumMap devuelto por el servicio: recorre los tipos en orden de declaración.
        Map<TipoVehiculo, Long> conteo = servicio.contarPorTipo();
        // [Wrapper] total es Long: "+=" desenvuelve, suma y vuelve a envolver (autoboxing).
        Long total = 0L;
        salida.println("Stock por tipo:");
        for (Map.Entry<TipoVehiculo, Long> entrada : conteo.entrySet()) {
            salida.println(entrada.getKey().getDescripcion() + ": " + entrada.getValue());
            total += entrada.getValue();
        }
        salida.println("Total: " + total);
    }

    // ---------------------------------------------------------------- ayudas del alta

    /**
     * Crea un vehículo vacío del tipo elegido.
     *
     * @param tipo tipo de vehículo
     * @return automóvil, camioneta o motocicleta sin datos
     */
    private static Vehiculo crearVehiculo(TipoVehiculo tipo) {
        // switch como expresión: el compilador exige cubrir todas las constantes del enum.
        return switch (tipo) {
            case AUTOMOVIL -> new Automovil();
            case CAMIONETA -> new Camioneta();
            case MOTOCICLETA -> new Motocicleta();
        };
    }

    /**
     * Pide los datos del tipo concreto: carrocería; cabina y tracción; estilo y cilindrada.
     *
     * @param vehiculo vehículo a completar
     */
    private void cargarDatosPropios(Vehiculo vehiculo) {
        // Pattern matching de instanceof: según la subclase real se piden sus datos propios.
        if (vehiculo instanceof Automovil automovil) {
            automovil.setCarroceria(elegir(obligatorio("Carrocería"), TipoCarroceria.class, null));
        } else if (vehiculo instanceof Camioneta camioneta) {
            camioneta.setCabina(elegir(obligatorio("Cabina"), TipoCabina.class, null));
            camioneta.setTraccion(elegir(obligatorio("Tracción"), Traccion.class, null));
        } else if (vehiculo instanceof Motocicleta motocicleta) {
            motocicleta.setEstilo(elegir(obligatorio("Estilo"), EstiloMotocicleta.class, null));
            motocicleta.setCilindrada(leerDato(pregunta(obligatorio("Cilindrada (cc)")), null,
                    MenuConsola::aEnteroNoNegativo, Motocicleta::validarCilindrada));
        }
    }

    /**
     * Busca marcas del tipo por un texto escrito y deja elegir una, mostrando como máximo
     * {@value #MAXIMO_LISTADO}; si no hay coincidencias, o con "0", busca de nuevo.
     *
     * @param tipo tipo de vehículo
     * @return la marca elegida
     */
    private ElementoCatalogo elegirMarca(TipoVehiculo tipo) {
        while (true) {
            String texto = leerTexto(pregunta(obligatorio("Marca (escriba parte del nombre)")));
            List<ElementoCatalogo> marcas = servicio.buscarMarcas(tipo, texto);
            if (marcas.isEmpty()) {
                salida.println(AVISO + "No se encontraron marcas con ese texto.");
                continue;
            }
            // subList: vista de los primeros MAXIMO_LISTADO elementos, sin copiar la lista.
            List<ElementoCatalogo> mostradas = marcas.subList(0, Math.min(marcas.size(), MAXIMO_LISTADO));
            if (marcas.size() > MAXIMO_LISTADO) {
                salida.println("Se muestran " + MAXIMO_LISTADO + " de " + marcas.size()
                        + " marcas; elija 0 para buscar con un texto más preciso.");
            }
            int eleccion = elegirDeLista(obligatorio("Marca"), mostradas, "Buscar otra marca", null);
            // La opción 0 vuelve a empezar el bucle (otra búsqueda); las demás son posiciones desde 1.
            if (eleccion > 0) {
                return mostradas.get(eleccion - 1);
            }
        }
    }

    /**
     * Deja elegir un modelo de la marca o cargar uno nuevo ("0"). Si la marca tiene más de
     * {@value #MAXIMO_LISTADO} modelos, primero se pide un texto para filtrarlos.
     *
     * @param marca marca elegida
     * @param tipo  tipo de vehículo
     * @return el modelo elegido o el creado
     * @throws ExcepcionNegocio si el nombre del modelo nuevo es inválido
     */
    private ElementoCatalogo elegirModelo(ElementoCatalogo marca, TipoVehiculo tipo) throws ExcepcionNegocio {
        List<ElementoCatalogo> modelos = servicio.listarModelos(marca.getId(), tipo);
        boolean filtrar = modelos.size() > MAXIMO_LISTADO;
        while (true) {
            List<ElementoCatalogo> candidatos = modelos;
            if (filtrar) {
                String texto = leerTexto("Hay " + modelos.size() + " modelos de " + marca.getNombre()
                        + ". Escriba parte del nombre (0 = cargar un modelo nuevo): ");
                if (texto.equals("0")) {
                    return cargarModeloNuevo(marca, tipo);
                }
                // Filtro en memoria con streams, sin distinguir mayúsculas.
                String buscado = texto.toLowerCase(Locale.ROOT);
                candidatos = modelos.stream()
                        .filter(m -> m.getNombre().toLowerCase(Locale.ROOT).contains(buscado)).toList();
                if (candidatos.isEmpty()) {
                    salida.println(AVISO + "No hay modelos con ese texto.");
                    continue;
                }
                if (candidatos.size() > MAXIMO_LISTADO) {
                    salida.println(AVISO + "Hay " + candidatos.size()
                            + " modelos con ese texto, escriba uno más preciso.");
                    continue;
                }
            }
            int eleccion = elegirDeLista(obligatorio("Modelo"), candidatos, "Cargar un modelo nuevo",
                    filtrar ? "Filtrar con otro texto" : null);
            if (eleccion == 0) {
                return cargarModeloNuevo(marca, tipo);
            }
            // Si eligió la opción final ("Filtrar con otro texto"), el bucle vuelve a pedir el filtro.
            if (eleccion <= candidatos.size()) {
                return candidatos.get(eleccion - 1);
            }
        }
    }

    /**
     * Pide el nombre de un modelo nuevo y lo crea en el catálogo.
     *
     * @param marca marca del modelo
     * @param tipo  tipo de vehículo
     * @return el modelo creado
     * @throws ExcepcionNegocio si el nombre es inválido
     */
    private ElementoCatalogo cargarModeloNuevo(ElementoCatalogo marca, TipoVehiculo tipo) throws ExcepcionNegocio {
        String nombre = leerTexto(pregunta(obligatorio("Nombre del modelo nuevo")));
        int id = servicio.crearModelo(marca.getId(), tipo, nombre);
        salida.println("✔ Modelo cargado: " + marca.getNombre() + " " + nombre);
        return new ElementoCatalogo(id, nombre);
    }

    /**
     * Muestra una lista numerada: "0." con {@code opcionCero}, los elementos desde 1 y una
     * última opción opcional después de ellos.
     *
     * @param titulo      título de la lista
     * @param elementos   elementos a elegir
     * @param opcionCero  texto de la opción 0
     * @param opcionFinal texto de la última opción, o {@code null} si no hay
     * @return 0, la posición (desde 1) del elemento elegido, o {@code elementos.size() + 1} para
     *         la última opción
     */
    private int elegirDeLista(String titulo, List<ElementoCatalogo> elementos, String opcionCero,
                              String opcionFinal) {
        salida.println(titulo + ":");
        salida.println("0. " + opcionCero);
        for (int i = 0; i < elementos.size(); i++) {
            salida.println((i + 1) + ". " + elementos.get(i).getNombre());
        }
        int maximo = elementos.size();
        if (opcionFinal != null) {
            maximo++;
            salida.println(maximo + ". " + opcionFinal);
        }
        return leerEnRango(0, maximo);
    }

    // ---------------------------------------------------------------- ingreso de datos

    /**
     * Lista las constantes de un enum como "1. Sedán", "2. Hatchback"... y pide el número hasta
     * que sea válido.
     *
     * <p>[Genéricos] {@code E extends Enum<E> & Descriptible}: sirve para cualquier enum que
     * además tenga {@code getDescripcion()} (tipo con dos límites).
     *
     * @param <E>    tipo del enum
     * @param titulo título de la lista
     * @param tipo   clase del enum (por ejemplo {@code Condicion.class})
     * @param actual valor que se conserva con un Enter vacío, o {@code null} si hay que elegir
     * @return la constante elegida
     */
    private <E extends Enum<E> & Descriptible> E elegir(String titulo, Class<E> tipo, E actual) {
        // getEnumConstants devuelve las constantes en el orden en que están declaradas.
        E[] valores = tipo.getEnumConstants();
        salida.println(titulo + ":");
        for (int i = 0; i < valores.length; i++) {
            salida.println((i + 1) + ". " + valores[i].getDescripcion());
        }
        String pregunta = actual == null ? "Elija una opción: " : "Elija una opción [" + actual.getDescripcion() + "]: ";
        // [Data-entry] se repite hasta recibir un número válido (o Enter si hay valor actual).
        while (true) {
            String linea = leerLinea(pregunta);
            if (actual != null && linea.isEmpty()) {
                return actual;
            }
            Integer numero = aEntero(linea);
            if (numero != null && numero >= 1 && numero <= valores.length) {
                return valores[numero - 1];
            }
            salida.println(AVISO + "Ingrese un número entre 1 y " + valores.length + ".");
        }
    }

    /**
     * Pide un número entre los límites hasta que sea válido.
     *
     * @param minimo menor valor aceptado
     * @param maximo mayor valor aceptado
     * @return el número elegido
     */
    private int leerEnRango(int minimo, int maximo) {
        while (true) {
            Integer numero = aEntero(leerLinea("Elija una opción: "));
            if (numero != null && numero >= minimo && numero <= maximo) {
                return numero;
            }
            salida.println(AVISO + "Ingrese un número entre " + minimo + " y " + maximo + ".");
        }
    }

    /**
     * Pide un dato hasta que sea válido: la línea se convierte y después se controla con su
     * regla de negocio. Ante un formato incorrecto o una regla violada se muestra el mensaje y
     * se vuelve a pedir el mismo dato; no se pierde nada de lo escrito antes.
     *
     * <p>[Data-entry] [Genéricos] sirve para cualquier tipo {@code T} (texto, {@link Integer},
     * {@link BigDecimal}).
     *
     * @param <T>       tipo del dato
     * @param pregunta  texto de la pregunta
     * @param actual    valor que se conserva con un Enter vacío, o {@code null} si el dato es
     *                  obligatorio
     * @param conversor control de formato y conversión de la línea escrita
     * @param regla     regla de negocio del dato, delegada en la capa de negocio
     * @return el valor válido
     */
    private <T> T leerDato(String pregunta, T actual, Conversor<T> conversor, Regla<T> regla) {
        while (true) {
            String linea = leerLinea(pregunta);
            if (actual != null && linea.isEmpty()) {
                return actual;
            }
            try {
                // 1) formato (presentación), 2) regla (negocio); si los dos pasan, se acepta.
                T valor = conversor.convertir(linea);
                regla.validar(valor);
                return valor;
            } catch (FormatoInvalido | ExcepcionNegocio e) {
                salida.println(AVISO + e.getMessage());
            }
        }
    }

    /**
     * Pide un número de serie (VIN o número de cuadro) hasta que lo tenga un vehículo activo.
     * Uno vacío o desconocido muestra el mensaje {@code "⚠ "} del servicio y se vuelve a pedir.
     *
     * @return el vehículo encontrado
     */
    private Vehiculo leerVehiculoPorNumeroSerie() {
        while (true) {
            String serie = leerLinea(pregunta(obligatorio("Número de serie (VIN o cuadro)")));
            try {
                return servicio.buscarPorNumeroSerie(serie);
            } catch (ExcepcionNegocio e) {
                salida.println(AVISO + e.getMessage());
            }
        }
    }

    /**
     * Pide un texto hasta que no esté vacío.
     *
     * @param pregunta texto de la pregunta
     * @return el texto escrito
     */
    private String leerTexto(String pregunta) {
        while (true) {
            String linea = leerLinea(pregunta);
            if (!linea.isEmpty()) {
                return linea;
            }
            salida.println(AVISO + DATO_OBLIGATORIO);
        }
    }

    /**
     * Etiqueta de un dato obligatorio: el texto seguido del asterisco, por ejemplo "Color*".
     *
     * @param texto nombre del dato
     * @return el texto con el asterisco
     */
    private static String obligatorio(String texto) {
        return texto + OBLIGATORIO;
    }

    /**
     * Pregunta de un dato que se escribe, por ejemplo "Color*: ".
     *
     * @param etiqueta etiqueta del dato
     * @return la etiqueta seguida de dos puntos y un espacio
     */
    private static String pregunta(String etiqueta) {
        return etiqueta + ": ";
    }

    /**
     * Muestra la pregunta y lee una línea, sin espacios alrededor.
     *
     * @param pregunta texto de la pregunta
     * @return la línea leída
     * @throws FinDeEntrada si se terminó la entrada
     */
    private String leerLinea(String pregunta) {
        salida.print(pregunta);
        salida.flush();
        // Sin más líneas (EOF, por ejemplo Ctrl+D o fin de un archivo redirigido): se corta el menú.
        if (!entrada.hasNextLine()) {
            throw new FinDeEntrada();
        }
        return entrada.nextLine().trim();
    }

    /**
     * Convierte una opción de menú o de lista con {@link Integer#valueOf(String)}; devuelve
     * {@code null} si no está formada solo por dígitos o no entra en un {@link Integer}.
     *
     * @param texto línea escrita
     * @return el número, o {@code null} si no es válido
     */
    private static Integer aEntero(String texto) {
        if (!DIGITOS.matcher(texto).matches()) {
            return null;
        }
        try {
            // [Wrapper] Integer.valueOf convierte el texto; lanza NumberFormatException si es muy grande.
            return Integer.valueOf(texto);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Devuelve el texto escrito tal cual; su regla decide si acepta uno vacío.
     *
     * @param texto línea escrita
     * @return el mismo texto
     */
    private static String comoTexto(String texto) {
        return texto;
    }

    /**
     * Convierte un texto de solo dígitos en un {@link Integer} con
     * {@link Integer#valueOf(String)}.
     *
     * @param texto línea escrita
     * @return el número
     * @throws FormatoInvalido si está vacío, es negativo, tiene otros caracteres o es demasiado
     *                         grande
     */
    private static Integer aEnteroNoNegativo(String texto) throws FormatoInvalido {
        comprobarDigitos(texto);
        try {
            return Integer.valueOf(texto);
        } catch (NumberFormatException e) {
            // Solo dígitos pero fuera del rango de int (más de 2147483647).
            throw new FormatoInvalido(NUMERO_GRANDE);
        }
    }

    /**
     * Exige un texto no vacío formado solo por dígitos.
     *
     * @param texto línea escrita
     * @throws FormatoInvalido si está vacío, es negativo o tiene otros caracteres
     */
    private static void comprobarDigitos(String texto) throws FormatoInvalido {
        if (texto.isEmpty()) {
            throw new FormatoInvalido(DATO_OBLIGATORIO);
        }
        if (NEGATIVO.matcher(texto).matches()) {
            throw new FormatoInvalido(NUMERO_NEGATIVO);
        }
        if (!DIGITOS.matcher(texto).matches()) {
            throw new FormatoInvalido(ENTERO_INVALIDO);
        }
    }

    /**
     * Convierte un importe con {@code new BigDecimal}: dígitos con hasta dos decimales después de
     * un punto o una coma.
     *
     * @param texto línea escrita
     * @return el importe
     * @throws FormatoInvalido si está vacío, es negativo, tiene otros caracteres o más decimales
     */
    private static BigDecimal aImporte(String texto) throws FormatoInvalido {
        if (texto.isEmpty()) {
            throw new FormatoInvalido(DATO_OBLIGATORIO);
        }
        if (NEGATIVO.matcher(texto).matches()) {
            throw new FormatoInvalido(NUMERO_NEGATIVO);
        }
        Matcher partes = IMPORTE.matcher(texto);
        if (!partes.matches()) {
            throw new FormatoInvalido(IMPORTE_INVALIDO);
        }
        // group(2) es la parte decimal (null si no se escribió).
        if (partes.group(2) != null && partes.group(2).length() > MAXIMO_DECIMALES) {
            throw new FormatoInvalido(DECIMALES_DE_MAS);
        }
        // BigDecimal solo acepta el punto como separador decimal: la coma se reemplaza.
        return new BigDecimal(texto.replace(',', '.'));
    }

    /**
     * Muestra los vehículos uno por línea, o el mensaje si no hay ninguno.
     *
     * @param vehiculos    vehículos a mostrar
     * @param mensajeVacio mensaje si la lista está vacía
     */
    private void imprimirVehiculos(List<Vehiculo> vehiculos, String mensajeVacio) {
        if (vehiculos.isEmpty()) {
            salida.println(mensajeVacio);
            return;
        }
        // [Polimorfismo] println llama al toString() del vehículo.
        for (Vehiculo vehiculo : vehiculos) {
            salida.println(vehiculo);
        }
    }

    /**
     * Texto simple de un importe, o "-" si no está cargado.
     *
     * @param importe importe, o {@code null}
     * @return el importe sin notación científica, o "-"
     */
    private static String mostrar(BigDecimal importe) {
        return importe == null ? "-" : importe.toPlainString();
    }
}
