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
 * Stores the images uploaded from {@code /admin} (brand logos, vehicle web images) as physical
 * files of the project, under {@code <frontend>/img/<subcarpeta>/} (S5, D27, Issue #20), where
 * the public static handler serves them at {@code /img/**}.
 *
 * <ul>
 *   <li>The format is decided by the content (magic bytes): PNG, JPEG, WEBP, GIF, BMP or AVIF.
 *       The file name and the {@code Content-Type} sent by the browser are never trusted. SVG is
 *       refused because it can carry script.</li>
 *   <li>At most {@value #TAMANO_MAXIMO} bytes.</li>
 *   <li>Every file gets a random UUID name, so no client text ever reaches a path. Replaced
 *       images are never deleted.</li>
 * </ul>
 */
final class AlmacenImagenes {

    /** Folder of the brand logos. */
    static final String MARCAS = "marcas";
    /** Folder of the vehicle web images. */
    static final String VEHICULOS = "vehiculos";

    /** Largest image accepted: 2 MB. */
    static final int TAMANO_MAXIMO = 2 * 1024 * 1024;

    static final String ERROR_VACIA = "Elija una imagen.";
    static final String ERROR_FORMATO = "Formato de imagen no admitido. Use PNG, JPG, WEBP, GIF, BMP o AVIF.";
    static final String ERROR_TAMANO = "La imagen supera el máximo de 2 MB.";

    private static final Set<String> SUBCARPETAS = Set.of(MARCAS, VEHICULOS);
    private static final Pattern RUTA_PROPIA = Pattern.compile(
            "/img/(marcas|vehiculos)/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"
                    + "\\.(png|jpg|webp|gif|bmp|avif)");
    /** BMP DIB header sizes: OS/2 1.x, BITMAPINFOHEADER, V2, V3, OS/2 2.x, V4, V5. */
    private static final Set<Integer> CABECERAS_BMP = Set.of(12, 40, 52, 56, 64, 108, 124);

    private final Path directorioImagenes;

    /** @param directorioFrontend base directory of the frontend; images go to its {@code img/}. */
    AlmacenImagenes(Path directorioFrontend) {
        this.directorioImagenes = directorioFrontend.toAbsolutePath().normalize().resolve("img");
    }

    /**
     * Reads the raw request body as an image, at most {@value #TAMANO_MAXIMO} bytes plus one,
     * so a larger upload is refused without reading it all.
     *
     * @throws ImagenInvalidaException 413 when the body is larger than the limit
     */
    static byte[] leerCuerpo(HttpExchange intercambio) throws IOException, ImagenInvalidaException {
        byte[] datos;
        try (InputStream entrada = intercambio.getRequestBody()) {
            datos = entrada.readNBytes(TAMANO_MAXIMO + 1);
        }
        if (datos.length > TAMANO_MAXIMO) {
            throw new ImagenInvalidaException(413, ERROR_TAMANO);
        }
        return datos;
    }

    /**
     * Checks the image and writes it with a random name.
     *
     * @param subcarpeta {@link #MARCAS} or {@link #VEHICULOS}
     * @return the public path, e.g. {@code /img/marcas/<uuid>.png}
     * @throws ImagenInvalidaException when it is empty (400), too large (413) or not an accepted format (415)
     * @throws IOException             when the file cannot be written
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
        Files.write(carpeta.resolve(nombre), datos, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        return "/img/" + subcarpeta + "/" + nombre;
    }

    /**
     * Deletes a file this store has just written, when saving its path in the database failed.
     * Only paths with the exact shape this class produces are touched; anything else is ignored.
     */
    void descartar(String ruta) {
        if (ruta == null || !RUTA_PROPIA.matcher(ruta).matches()) {
            return;
        }
        try {
            Files.deleteIfExists(directorioImagenes.resolve(ruta.substring("/img/".length())));
        } catch (IOException e) {
            System.err.println("Admin images: could not discard an unused image: " + e.getMessage());
        }
    }

    /** File extension of the accepted format the bytes start with, or empty. */
    static Optional<String> detectarExtension(byte[] datos) {
        if (empiezaCon(datos, 0, (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
            return Optional.of("png");
        }
        if (empiezaCon(datos, 0, (byte) 0xFF, (byte) 0xD8, (byte) 0xFF)) {
            return Optional.of("jpg");
        }
        if (empiezaCon(datos, 0, 'G', 'I', 'F', '8', '7', 'a') || empiezaCon(datos, 0, 'G', 'I', 'F', '8', '9', 'a')) {
            return Optional.of("gif");
        }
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

    /** "BM" plus a known DIB header size, so a text that starts with "BM" is not taken as one. */
    private static boolean esBmp(byte[] datos) {
        return datos.length >= 26 && empiezaCon(datos, 0, 'B', 'M')
                && CABECERAS_BMP.contains(enteroLittleEndian(datos, 14));
    }

    /** ISO BMFF {@code ftyp} box whose major or a compatible brand is {@code avif} or {@code avis}. */
    private static boolean esAvif(byte[] datos) {
        if (datos.length < 16 || !empiezaCon(datos, 4, 'f', 't', 'y', 'p')) {
            return false;
        }
        long tamanoCaja = ((datos[0] & 0xFFL) << 24) | ((datos[1] & 0xFFL) << 16)
                | ((datos[2] & 0xFFL) << 8) | (datos[3] & 0xFFL);
        int fin = (int) Math.min(datos.length, Math.max(16, tamanoCaja));
        if (esMarcaAvif(datos, 8)) {
            return true;
        }
        // Compatible brands start after the major brand (4 bytes) and the minor version (4 bytes).
        for (int i = 16; i + 4 <= fin; i += 4) {
            if (esMarcaAvif(datos, i)) {
                return true;
            }
        }
        return false;
    }

    private static boolean esMarcaAvif(byte[] datos, int desde) {
        return empiezaCon(datos, desde, 'a', 'v', 'i', 'f') || empiezaCon(datos, desde, 'a', 'v', 'i', 's');
    }

    private static int enteroLittleEndian(byte[] datos, int desde) {
        return (datos[desde] & 0xFF) | ((datos[desde + 1] & 0xFF) << 8)
                | ((datos[desde + 2] & 0xFF) << 16) | ((datos[desde + 3] & 0xFF) << 24);
    }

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
