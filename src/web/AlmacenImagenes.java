package web;

import exception.ImagenInvalidaException;

import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Guarda las imágenes subidas desde {@code /admin} (logos de marca, imágenes web de vehículos)
 * como archivos físicos del proyecto, en {@code <frontend>/img/<subcarpeta>/} (S5, D27, Issue
 * #20), donde el manejador estático público las sirve en {@code /img/**}.
 *
 * <ul>
 *   <li>El formato se decide por el contenido (magic bytes, los primeros bytes que identifican
 *       cada formato): PNG, JPEG, WEBP, GIF, BMP o AVIF. Nunca se confía en el nombre del archivo
 *       ni en el {@code Content-Type} que envía el navegador. SVG se rechaza porque puede contener
 *       scripts.</li>
 *   <li>Como máximo {@value #TAMANO_MAXIMO} bytes.</li>
 *   <li>Cada archivo recibe un nombre UUID aleatorio, así ningún texto del cliente llega nunca a
 *       una ruta. Las imágenes reemplazadas nunca se borran.</li>
 * </ul>
 *
 * <p>[Seguridad] validación de subidas por magic bytes, límite de tamaño y nombres generados por
 * el servidor. [Excepciones] los rechazos se informan con {@link ImagenInvalidaException}, que
 * lleva el código HTTP (400, 413 o 415) que debe responder el manejador.
 */
final class AlmacenImagenes {

    /** Carpeta de los logos de marca. */
    static final String MARCAS = "marcas";
    /** Carpeta de las imágenes web de vehículos. */
    static final String VEHICULOS = "vehiculos";

    /** Imagen más grande aceptada: 2 MB. */
    static final int TAMANO_MAXIMO = 2 * 1024 * 1024;

    /** Mensaje para una subida vacía (400). */
    static final String ERROR_VACIA = "Elija una imagen.";
    /** Mensaje para un formato no admitido (415). */
    static final String ERROR_FORMATO = "Formato de imagen no admitido. Use PNG, JPG, WEBP, GIF, BMP o AVIF.";
    /** Mensaje para una imagen demasiado grande (413). */
    static final String ERROR_TAMANO = "La imagen supera el máximo de 2 MB.";

    /** Subcarpetas válidas de {@code img/}. */
    private static final Set<String> SUBCARPETAS = Set.of(MARCAS, VEHICULOS);
    /** Forma exacta de una ruta que produce esta clase: {@code /img/<carpeta>/<uuid>.<ext>}. */
    private static final Pattern RUTA_PROPIA = Pattern.compile(
            "/img/(marcas|vehiculos)/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"
                    + "\\.(png|jpg|webp|gif|bmp|avif)");
    /** Tamaños de la cabecera DIB de BMP: OS/2 1.x, BITMAPINFOHEADER, V2, V3, OS/2 2.x, V4, V5. */
    private static final Set<Integer> CABECERAS_BMP = Set.of(12, 40, 52, 56, 64, 108, 124);

    /** Carpeta absoluta {@code <frontend>/img}. */
    private final Path directorioImagenes;

    /**
     * Crea el almacén.
     *
     * @param directorioFrontend carpeta base del frontend; las imágenes van a su {@code img/}
     */
    AlmacenImagenes(Path directorioFrontend) {
        this.directorioImagenes = directorioFrontend.toAbsolutePath().normalize().resolve("img");
    }

    /**
     * Lee el cuerpo crudo de la petición como imagen, como máximo {@value #TAMANO_MAXIMO} bytes más
     * uno, así una subida más grande se rechaza sin leerla entera.
     *
     * @param intercambio petición HTTP cuyo cuerpo son los bytes de la imagen
     * @return los bytes leídos
     * @throws IOException             si falla la lectura del cuerpo
     * @throws ImagenInvalidaException 413 cuando el cuerpo supera el límite
     */
    static byte[] leerCuerpo(HttpExchange intercambio) throws IOException, ImagenInvalidaException {
        byte[] datos;
        // Se lee un byte más que el máximo: si llegan, la imagen excede el límite.
        try (InputStream entrada = intercambio.getRequestBody()) {
            datos = entrada.readNBytes(TAMANO_MAXIMO + 1);
        }
        if (datos.length > TAMANO_MAXIMO) {
            throw new ImagenInvalidaException(413, ERROR_TAMANO);
        }
        return datos;
    }

    /**
     * Valida la imagen y la escribe con un nombre aleatorio.
     *
     * @param subcarpeta {@link #MARCAS} o {@link #VEHICULOS}
     * @param datos      bytes de la imagen
     * @return la ruta pública, p. ej. {@code /img/marcas/<uuid>.png}
     * @throws ImagenInvalidaException cuando está vacía (400), es demasiado grande (413) o no tiene
     *                                 un formato aceptado (415)
     * @throws IOException             cuando no se puede escribir el archivo
     * @throws IllegalArgumentException si la subcarpeta no es una de las conocidas
     */
    String guardar(String subcarpeta, byte[] datos) throws ImagenInvalidaException, IOException {
        if (!SUBCARPETAS.contains(subcarpeta)) {
            throw new IllegalArgumentException("Unknown image folder: " + subcarpeta);
        }
        if (datos == null || datos.length == 0) {
            throw new ImagenInvalidaException(400, ERROR_VACIA);
        }
        if (datos.length > TAMANO_MAXIMO) {
            throw new ImagenInvalidaException(413, ERROR_TAMANO);
        }
        String extension = detectarExtension(datos)
                .orElseThrow(() -> new ImagenInvalidaException(415, ERROR_FORMATO));
        Path carpeta = directorioImagenes.resolve(subcarpeta);
        Files.createDirectories(carpeta);
        String nombre = UUID.randomUUID() + "." + extension;
        // CREATE_NEW falla si el archivo ya existe: nunca se pisa una imagen existente.
        Files.write(carpeta.resolve(nombre), datos, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        return "/img/" + subcarpeta + "/" + nombre;
    }

    /**
     * Borra un archivo que este almacén acaba de escribir, cuando falló guardar su ruta en la base.
     * Solo se tocan rutas con la forma exacta que produce esta clase; cualquier otra se ignora.
     *
     * @param ruta ruta pública devuelta por {@link #guardar(String, byte[])}
     */
    void descartar(String ruta) {
        // [Seguridad] la expresión regular garantiza que la ruta no apunte fuera de img/.
        if (ruta == null || !RUTA_PROPIA.matcher(ruta).matches()) {
            return;
        }
        try {
            Files.deleteIfExists(directorioImagenes.resolve(ruta.substring("/img/".length())));
        } catch (IOException e) {
            // Limpieza de mejor esfuerzo: un fallo solo se registra, no interrumpe la respuesta.
            System.err.println("Admin images: could not discard an unused image: " + e.getMessage());
        }
    }

    /**
     * Devuelve la extensión del formato aceptado con el que empiezan los bytes, o vacío.
     *
     * @param datos bytes de la imagen
     * @return {@code png}, {@code jpg}, {@code gif}, {@code webp}, {@code bmp} o {@code avif}; o
     *         {@link Optional#empty()} si no es ninguno
     */
    static Optional<String> detectarExtension(byte[] datos) {
        // PNG: 89 'P' 'N' 'G' 0D 0A 1A 0A.
        if (empiezaCon(datos, 0, (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
            return Optional.of("png");
        }
        // JPEG: FF D8 FF.
        if (empiezaCon(datos, 0, (byte) 0xFF, (byte) 0xD8, (byte) 0xFF)) {
            return Optional.of("jpg");
        }
        // GIF: "GIF87a" o "GIF89a".
        if (empiezaCon(datos, 0, 'G', 'I', 'F', '8', '7', 'a') || empiezaCon(datos, 0, 'G', 'I', 'F', '8', '9', 'a')) {
            return Optional.of("gif");
        }
        // WEBP: contenedor "RIFF" con "WEBP" en el byte 8.
        if (empiezaCon(datos, 0, 'R', 'I', 'F', 'F') && empiezaCon(datos, 8, 'W', 'E', 'B', 'P')) {
            return Optional.of("webp");
        }
        if (esBmp(datos)) {
            return Optional.of("bmp");
        }
        if (esAvif(datos)) {
            return Optional.of("avif");
        }
        return Optional.empty();
    }

    /**
     * "BM" más un tamaño de cabecera DIB conocido, así un texto que empieza con "BM" no se toma
     * por BMP.
     *
     * @param datos bytes de la imagen
     * @return true si los bytes son un BMP
     */
    private static boolean esBmp(byte[] datos) {
        // El tamaño de la cabecera DIB es un entero de 4 bytes en el desplazamiento 14.
        return datos.length >= 26 && empiezaCon(datos, 0, 'B', 'M')
                && CABECERAS_BMP.contains(enteroLittleEndian(datos, 14));
    }

    /**
     * Caja {@code ftyp} de ISO BMFF cuya marca principal o alguna compatible es {@code avif} o
     * {@code avis}.
     *
     * @param datos bytes de la imagen
     * @return true si los bytes son un AVIF
     */
    private static boolean esAvif(byte[] datos) {
        if (datos.length < 16 || !empiezaCon(datos, 4, 'f', 't', 'y', 'p')) {
            return false;
        }
        // Los primeros 4 bytes son el tamaño de la caja en big-endian; se arma con desplazamientos.
        long tamanoCaja = ((datos[0] & 0xFFL) << 24) | ((datos[1] & 0xFFL) << 16)
                | ((datos[2] & 0xFFL) << 8) | (datos[3] & 0xFFL);
        int fin = (int) Math.min(datos.length, Math.max(16, tamanoCaja));
        if (esMarcaAvif(datos, 8)) {
            return true;
        }
        // Las marcas compatibles empiezan después de la marca principal (4 bytes) y la versión menor (4 bytes).
        for (int i = 16; i + 4 <= fin; i += 4) {
            if (esMarcaAvif(datos, i)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Indica si en {@code desde} hay una marca {@code avif} o {@code avis}.
     *
     * @param datos bytes de la imagen
     * @param desde posición de la marca
     * @return true si es una marca AVIF
     */
    private static boolean esMarcaAvif(byte[] datos, int desde) {
        return empiezaCon(datos, desde, 'a', 'v', 'i', 'f') || empiezaCon(datos, desde, 'a', 'v', 'i', 's');
    }

    /**
     * Lee un entero de 4 bytes en orden little-endian (el byte menos significativo primero).
     *
     * @param datos bytes de la imagen
     * @param desde posición del primer byte
     * @return el entero leído
     */
    private static int enteroLittleEndian(byte[] datos, int desde) {
        // "& 0xFF" convierte cada byte (con signo en Java) a su valor sin signo 0..255.
        return (datos[desde] & 0xFF) | ((datos[desde + 1] & 0xFF) << 8)
                | ((datos[desde + 2] & 0xFF) << 16) | ((datos[desde + 3] & 0xFF) << 24);
    }

    /**
     * Indica si los bytes, a partir de {@code desde}, coinciden con la firma.
     *
     * <p>Usa varargs ({@code int... firma}) para escribir cada firma como una lista de valores.
     *
     * @param datos bytes de la imagen
     * @param desde posición inicial
     * @param firma bytes esperados
     * @return true si hay suficientes bytes y todos coinciden
     */
    private static boolean empiezaCon(byte[] datos, int desde, int... firma) {
        if (datos.length < desde + firma.length) {
            return false;
        }
        for (int i = 0; i < firma.length; i++) {
            if (datos[desde + i] != (byte) firma[i]) {
                return false;
            }
        }
        return true;
    }
}
