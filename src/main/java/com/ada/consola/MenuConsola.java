package com.ada.consola;

import com.ada.dominio.Automovil;
import com.ada.dominio.Camioneta;
import com.ada.dominio.Condicion;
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
import com.ada.persistencia.ElementoCatalogo;
import com.ada.persistencia.PersistenciaException;
import com.ada.servicio.ServicioStock;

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
 * Interactive console menu of the vehicle stock (TFI axis 8): list, register, search, modify,
 * delete and summarize the stock.
 *
 * <p>Presentation layer only ("Diseño vs. Negocio"): it reads and converts the input with the
 * wrapper classes and prints the results. Each value is checked as soon as it is typed: first
 * its format here (numeric fields accept digits only), then its business rule through the
 * per-field methods of {@link Vehiculo} and its subclasses and
 * {@link ServicioStock#verificarNumeroSerieDisponible}. An invalid value shows its
 * {@code "⚠ "} message and only that value is asked again, keeping everything already typed.
 * {@link ServicioStock} still checks the whole vehicle when saving; an {@link ExcepcionNegocio}
 * there is shown with the same prefix and a {@link PersistenciaException} is reported as a
 * database error. In both cases the menu goes on.
 *
 * <p>In the registration (alta) the required data is marked with an asterisk; in the
 * modification an empty Enter keeps the current value, so nothing is marked.
 *
 * <p>Modify and delete find the vehicle by its serial number (VIN or frame number), the
 * identifier the user knows; the internal id is never asked for nor shown.
 *
 * <p>Input and output are injected, so the menu runs the same on a real terminal and in tests.
 * The end of the input (EOF) ends the menu without an exception.
 */
public class MenuConsola {

    /** Highest number of brands or models listed at once. */
    private static final int MAXIMO_LISTADO = 20;

    private static final String AVISO = "⚠ ";
    /** Mark of a required datum in the alta prompts. */
    private static final String OBLIGATORIO = "*";

    private static final String DATO_OBLIGATORIO = "El dato es obligatorio.";
    private static final String ENTERO_INVALIDO =
            "Ingrese un número entero. Use solo dígitos, sin letras, signos ni espacios.";
    private static final String IMPORTE_INVALIDO = "Ingrese un importe numérico: solo dígitos y hasta 2 "
            + "decimales con punto o coma, sin letras, signos ni espacios, por ejemplo 15000000.50.";
    private static final String NUMERO_NEGATIVO = "No se admiten números negativos.";
    private static final String NUMERO_GRANDE = "El número es demasiado grande.";
    private static final String DECIMALES_DE_MAS = "El precio admite como máximo 2 decimales.";

    /** Only ASCII digits ({@code \d} without UNICODE_CHARACTER_CLASS). */
    private static final Pattern DIGITOS = Pattern.compile("\\d+");
    /** Digits with an optional decimal part after a point or a comma. */
    private static final Pattern IMPORTE = Pattern.compile("(\\d+)(?:[.,](\\d+))?");
    /** A number with a minus sign, reported as negative instead of as a bad format. */
    private static final Pattern NEGATIVO = Pattern.compile("-\\d+(?:[.,]\\d+)?");
    private static final int MAXIMO_DECIMALES = 2;
    private static final String MENU_PRINCIPAL = String.join(System.lineSeparator(),
            "=== ADA - Concesionaria ===",
            "1. Listar stock",
            "2. Alta de vehículo",
            "3. Buscar por marca",
            "4. Modificar vehículo",
            "5. Baja de vehículo",
            "6. Resumen por tipo",
            "0. Salir");
    private static final int OPCION_MAXIMA = 6;

    private final ServicioStock servicio;
    private final Scanner entrada;
    private final PrintStream salida;

    /** Signals that the input ended (EOF); it unwinds the current operation and ends the menu. */
    private static final class FinDeEntrada extends RuntimeException {
        private static final long serialVersionUID = 1L;

        FinDeEntrada() {
            super(null, null, false, false);
        }
    }

    /** A typed value with the wrong format; its message is shown and the value is asked again. */
    private static final class FormatoInvalido extends Exception {
        private static final long serialVersionUID = 1L;

        FormatoInvalido(String mensaje) {
            super(mensaje, null, false, false);
        }
    }

    /** Converts a typed line into a value, or reports why it has the wrong format. */
    @FunctionalInterface
    private interface Conversor<T> {
        T convertir(String texto) throws FormatoInvalido;
    }

    /** Business rule a converted value must meet; it is delegated to the business layers. */
    @FunctionalInterface
    private interface Regla<T> {
        void validar(T valor) throws ExcepcionNegocio;
    }

    /**
     * Creates the menu.
     *
     * @param servicio business layer of the stock
     * @param entrada  user input, read as UTF-8 text lines
     * @param salida   where prompts and results are printed
     */
    public MenuConsola(ServicioStock servicio, InputStream entrada, PrintStream salida) {
        this.servicio = servicio;
        this.entrada = new Scanner(entrada, StandardCharsets.UTF_8);
        this.salida = salida;
    }

    /**
     * Shows the main menu and runs the chosen operations until the user chooses "0. Salir" or
     * the input ends.
     */
    public void ejecutar() {
        try {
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

    /** Reads a main menu option, re-asking while it is not a number between 0 and 6. */
    private int leerOpcionMenu() {
        while (true) {
            Integer opcion = aEntero(leerLinea("Opción: "));
            if (opcion != null && opcion >= 0 && opcion <= OPCION_MAXIMA) {
                return opcion;
            }
            salida.println(AVISO + "Opción inválida, ingrese un número entre 0 y " + OPCION_MAXIMA + ".");
        }
    }

    /** Runs one operation; business and database errors are shown and the menu goes on. */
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
            salida.println(AVISO + e.getMessage());
        } catch (PersistenciaException e) {
            salida.println(AVISO + "Error de base de datos: " + e.getMessage());
        }
    }

    // ---------------------------------------------------------------- operations

    /** 1. Prints every active vehicle, one per line. */
    private void listarStock() {
        imprimirVehiculos(servicio.listarStock(), "No hay vehículos en stock.");
    }

    /**
     * 2. Asks for every datum of a new vehicle, including its state (S13), and registers it.
     * Each datum is checked as soon as it is typed and re-asked until it is valid.
     */
    private void altaVehiculo() throws ExcepcionNegocio {
        salida.println("(" + OBLIGATORIO + ") Dato obligatorio");
        TipoVehiculo tipo = elegir(obligatorio("Tipo de vehículo"), TipoVehiculo.class, null);
        ElementoCatalogo marca = elegirMarca(tipo);
        ElementoCatalogo modelo = elegirModelo(marca, tipo);

        Vehiculo vehiculo = crearVehiculo(tipo);
        vehiculo.setMarca(marca.getNombre());
        vehiculo.setModeloId(modelo.getId());
        vehiculo.setModelo(modelo.getNombre());
        String preguntaSerie = tipo == TipoVehiculo.MOTOCICLETA
                ? "Número de cuadro"
                : "Número de chasis (VIN, 17 caracteres)";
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
        // A new unit has 0 km (RN17), so the mileage is only asked for used units.
        vehiculo.setKilometraje(condicion == Condicion.NUEVA
                ? Integer.valueOf(0)
                : leerDato(pregunta(obligatorio("Kilometraje")), null, MenuConsola::aEnteroNoNegativo,
                        km -> Vehiculo.validarKilometraje(condicion, km)));
        vehiculo.setEstado(elegir(obligatorio("Estado"), EstadoUnidad.class, null));
        vehiculo.setPrecio(leerDato(pregunta(obligatorio("Precio")), null, MenuConsola::aImporte,
                Vehiculo::validarPrecio));
        vehiculo.setTransmision(elegir(obligatorio("Transmisión"), Transmision.class, null));
        cargarDatosPropios(vehiculo);

        Vehiculo registrado = servicio.registrar(vehiculo);
        salida.println("✔ Vehículo registrado: " + registrado);
    }

    /** 3. Lists the vehicles whose brand contains the typed text. */
    private void buscarPorMarca() throws ExcepcionNegocio {
        String texto = leerLinea("Marca a buscar: ");
        imprimirVehiculos(servicio.buscarPorMarca(texto), "No se encontraron vehículos.");
    }

    /**
     * 4. Changes price, color, condition, mileage and state of a vehicle; an empty Enter keeps
     * each value and an invalid one is asked again right away. The condition is asked before the
     * mileage (S12): a new unit gets 0 km without asking; for a used one the mileage is asked,
     * and Enter keeps the current mileage only when it is already above 0.
     */
    private void modificarVehiculo() throws ExcepcionNegocio {
        Vehiculo vehiculo = leerVehiculoPorNumeroSerie();
        salida.println(vehiculo);
        salida.println("Presione Enter para conservar el valor actual.");
        vehiculo.setPrecio(leerDato("Precio [" + mostrar(vehiculo.getPrecio()) + "]: ", vehiculo.getPrecio(),
                MenuConsola::aImporte, Vehiculo::validarPrecio));
        vehiculo.setColor(leerDato("Color [" + vehiculo.getColor() + "]: ", vehiculo.getColor(),
                MenuConsola::comoTexto, Vehiculo::validarColor));
        Condicion condicion = elegir("Condición", Condicion.class, vehiculo.getCondicion());
        vehiculo.setCondicion(condicion);
        if (condicion == Condicion.NUEVA) {
            // A new unit has 0 km (RN17), so the mileage is not asked.
            vehiculo.setKilometraje(0);
        } else {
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

    /** 5. Shows the vehicle and deletes it after an explicit "s". */
    private void bajaVehiculo() throws ExcepcionNegocio {
        Vehiculo vehiculo = leerVehiculoPorNumeroSerie();
        salida.println(vehiculo);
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

    /** 6. Prints how many active vehicles there are of each type and the total. */
    private void resumenPorTipo() {
        Map<TipoVehiculo, Long> conteo = servicio.contarPorTipo();
        Long total = 0L;
        salida.println("Stock por tipo:");
        for (Map.Entry<TipoVehiculo, Long> entrada : conteo.entrySet()) {
            salida.println(entrada.getKey().getDescripcion() + ": " + entrada.getValue());
            total += entrada.getValue();
        }
        salida.println("Total: " + total);
    }

    // ---------------------------------------------------------------- alta helpers

    /** Empty vehicle of the chosen type. */
    private static Vehiculo crearVehiculo(TipoVehiculo tipo) {
        return switch (tipo) {
            case AUTOMOVIL -> new Automovil();
            case CAMIONETA -> new Camioneta();
            case MOTOCICLETA -> new Motocicleta();
        };
    }

    /** Asks for the data of the concrete type: body style; cab and drive; style and engine size. */
    private void cargarDatosPropios(Vehiculo vehiculo) {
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
     * Searches brands of the type by a typed text and lets the user pick one, showing at most
     * {@value #MAXIMO_LISTADO}; with no match, or with "0", it searches again.
     */
    private ElementoCatalogo elegirMarca(TipoVehiculo tipo) {
        while (true) {
            String texto = leerTexto(pregunta(obligatorio("Marca (escriba parte del nombre)")));
            List<ElementoCatalogo> marcas = servicio.buscarMarcas(tipo, texto);
            if (marcas.isEmpty()) {
                salida.println(AVISO + "No se encontraron marcas con ese texto.");
                continue;
            }
            List<ElementoCatalogo> mostradas = marcas.subList(0, Math.min(marcas.size(), MAXIMO_LISTADO));
            if (marcas.size() > MAXIMO_LISTADO) {
                salida.println("Se muestran " + MAXIMO_LISTADO + " de " + marcas.size()
                        + " marcas; elija 0 para buscar con un texto más preciso.");
            }
            int eleccion = elegirDeLista(obligatorio("Marca"), mostradas, "Buscar otra marca", null);
            if (eleccion > 0) {
                return mostradas.get(eleccion - 1);
            }
        }
    }

    /**
     * Lets the user pick a model of the brand or load a new one ("0"). When the brand has more
     * than {@value #MAXIMO_LISTADO} models, a text to filter them is asked first.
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
            if (eleccion <= candidatos.size()) {
                return candidatos.get(eleccion - 1);
            }
        }
    }

    /** Asks for the name of a new model and creates it in the catalog. */
    private ElementoCatalogo cargarModeloNuevo(ElementoCatalogo marca, TipoVehiculo tipo) throws ExcepcionNegocio {
        String nombre = leerTexto(pregunta(obligatorio("Nombre del modelo nuevo")));
        int id = servicio.crearModelo(marca.getId(), tipo, nombre);
        salida.println("✔ Modelo cargado: " + marca.getNombre() + " " + nombre);
        return new ElementoCatalogo(id, nombre);
    }

    /**
     * Prints a numbered list: "0." with {@code opcionCero}, the elements from 1, and an optional
     * last option after them.
     *
     * @return 0, the 1-based position of the chosen element, or {@code elementos.size() + 1}
     *         for the last option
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

    // ---------------------------------------------------------------- data entry

    /**
     * Lists the constants of an enum as "1. Sedán", "2. Hatchback"... and asks for the number
     * until it is valid.
     *
     * @param actual value kept on an empty Enter, or null when a choice is required
     */
    private <E extends Enum<E> & Descriptible> E elegir(String titulo, Class<E> tipo, E actual) {
        E[] valores = tipo.getEnumConstants();
        salida.println(titulo + ":");
        for (int i = 0; i < valores.length; i++) {
            salida.println((i + 1) + ". " + valores[i].getDescripcion());
        }
        String pregunta = actual == null ? "Elija una opción: " : "Elija una opción [" + actual.getDescripcion() + "]: ";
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

    /** Asks for a number between the limits until it is valid. */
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
     * Asks for one datum until it is valid: the line is converted, then checked with its
     * business rule. On a wrong format or a broken rule the message is shown and the same
     * datum is asked again; nothing typed before is lost.
     *
     * @param actual    value kept on an empty Enter, or null when the value is required
     * @param conversor format check and conversion of the typed line
     * @param regla     business rule of the datum, delegated to the business layers
     */
    private <T> T leerDato(String pregunta, T actual, Conversor<T> conversor, Regla<T> regla) {
        while (true) {
            String linea = leerLinea(pregunta);
            if (actual != null && linea.isEmpty()) {
                return actual;
            }
            try {
                T valor = conversor.convertir(linea);
                regla.validar(valor);
                return valor;
            } catch (FormatoInvalido | ExcepcionNegocio e) {
                salida.println(AVISO + e.getMessage());
            }
        }
    }

    /**
     * Asks for a serial number (VIN or frame number) until an active vehicle has it. A blank or
     * unknown one shows the service's {@code "⚠ "} message and is asked again.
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

    /** Asks for a text until it is not empty. */
    private String leerTexto(String pregunta) {
        while (true) {
            String linea = leerLinea(pregunta);
            if (!linea.isEmpty()) {
                return linea;
            }
            salida.println(AVISO + DATO_OBLIGATORIO);
        }
    }

    /** Label of a required datum: the text followed by the asterisk, e.g. "Color*". */
    private static String obligatorio(String texto) {
        return texto + OBLIGATORIO;
    }

    /** Question of a typed datum, e.g. "Color*: ". */
    private static String pregunta(String etiqueta) {
        return etiqueta + ": ";
    }

    /**
     * Prints the question and reads one trimmed line.
     *
     * @throws FinDeEntrada when the input has ended
     */
    private String leerLinea(String pregunta) {
        salida.print(pregunta);
        salida.flush();
        if (!entrada.hasNextLine()) {
            throw new FinDeEntrada();
        }
        return entrada.nextLine().trim();
    }

    /**
     * Converts a menu or list option with {@link Integer#valueOf(String)}; null when it is not
     * made of digits only or does not fit in an Integer.
     */
    private static Integer aEntero(String texto) {
        if (!DIGITOS.matcher(texto).matches()) {
            return null;
        }
        try {
            return Integer.valueOf(texto);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** A typed text as is; its rule decides whether an empty one is accepted. */
    private static String comoTexto(String texto) {
        return texto;
    }

    /**
     * Converts digits only into an Integer with {@link Integer#valueOf(String)}.
     *
     * @throws FormatoInvalido if it is empty, negative, has other characters or is too large
     */
    private static Integer aEnteroNoNegativo(String texto) throws FormatoInvalido {
        comprobarDigitos(texto);
        try {
            return Integer.valueOf(texto);
        } catch (NumberFormatException e) {
            throw new FormatoInvalido(NUMERO_GRANDE);
        }
    }

    /** Requires a non-empty text made of digits only. */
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
     * Converts an amount with {@code new BigDecimal}: digits with up to two decimals after a
     * point or a comma.
     *
     * @throws FormatoInvalido if it is empty, negative, has other characters or more decimals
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
        if (partes.group(2) != null && partes.group(2).length() > MAXIMO_DECIMALES) {
            throw new FormatoInvalido(DECIMALES_DE_MAS);
        }
        return new BigDecimal(texto.replace(',', '.'));
    }

    /** Prints the vehicles one per line, or the message when there are none. */
    private void imprimirVehiculos(List<Vehiculo> vehiculos, String mensajeVacio) {
        if (vehiculos.isEmpty()) {
            salida.println(mensajeVacio);
            return;
        }
        for (Vehiculo vehiculo : vehiculos) {
            salida.println(vehiculo);
        }
    }

    /** Plain text of an amount, "-" when it is not set. */
    private static String mostrar(BigDecimal importe) {
        return importe == null ? "-" : importe.toPlainString();
    }
}
