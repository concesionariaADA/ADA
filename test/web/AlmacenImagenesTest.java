package web;

import exception.ImagenInvalidaException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Image storage of the admin uploads (S5, Issue #20): the format is decided by the content
 * (magic bytes), never by a name or a header, and files get a random name under
 * {@code img/<subcarpeta>}.
 */
class AlmacenImagenesTest {

    @TempDir
    Path frontend;

    // --- Minimal headers of each accepted format ---

    static byte[] png() {
        return conRelleno(new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A});
    }

    static byte[] jpeg() {
        return conRelleno(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0});
    }

    static byte[] gif() {
        return conRelleno("GIF89a".getBytes(StandardCharsets.US_ASCII));
    }

    static byte[] webp() {
        return conRelleno(new byte[] {'R', 'I', 'F', 'F', 0x24, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' '});
    }

    static byte[] bmp() {
        byte[] datos = conRelleno(new byte[] {'B', 'M'});
        datos[14] = 40; // BITMAPINFOHEADER size
        return datos;
    }

    static byte[] avif() {
        return conRelleno(new byte[] {0, 0, 0, 0x1C, 'f', 't', 'y', 'p', 'a', 'v', 'i', 'f', 0, 0, 0, 0,
                'a', 'v', 'i', 'f', 'm', 'i', 'f', '1'});
    }

    private static byte[] conRelleno(byte[] cabecera) {
        return Arrays.copyOf(cabecera, 64);
    }

    @Test
    void detectaCadaFormatoAdmitidoPorSuContenido() {
        assertEquals(Optional.of("png"), AlmacenImagenes.detectarExtension(png()));
        assertEquals(Optional.of("jpg"), AlmacenImagenes.detectarExtension(jpeg()));
        assertEquals(Optional.of("gif"), AlmacenImagenes.detectarExtension(gif()));
        assertEquals(Optional.of("gif"), AlmacenImagenes.detectarExtension(
                conRelleno("GIF87a".getBytes(StandardCharsets.US_ASCII))));
        assertEquals(Optional.of("webp"), AlmacenImagenes.detectarExtension(webp()));
        assertEquals(Optional.of("bmp"), AlmacenImagenes.detectarExtension(bmp()));
        assertEquals(Optional.of("avif"), AlmacenImagenes.detectarExtension(avif()));
    }

    @Test
    void avifConMarcaCompatibleTambienSeAcepta() {
        byte[] datos = conRelleno(new byte[] {0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'm', 'i', 'f', '1', 0, 0, 0, 0,
                'm', 'i', 'a', 'f', 'a', 'v', 'i', 'f'});
        assertEquals(Optional.of("avif"), AlmacenImagenes.detectarExtension(datos));
    }

    @Test
    void rechazaSvgTextoYOtrosFormatos() {
        String[] textos = {
            "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>",
            "<?xml version=\"1.0\"?><svg/>",
            "hola, esto no es una imagen",
            "BM no es un bmp de verdad, solo empieza igual",
            "RIFF....WAVEfmt ",
            "<html><body>x</body></html>"
        };
        for (String texto : textos) {
            assertEquals(Optional.empty(), AlmacenImagenes.detectarExtension(texto.getBytes(StandardCharsets.UTF_8)),
                    texto);
        }
        // A HEIC/MP4 container is ftyp too, but not AVIF.
        assertEquals(Optional.empty(), AlmacenImagenes.detectarExtension(conRelleno(new byte[] {
            0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'h', 'e', 'i', 'c', 0, 0, 0, 0, 'm', 'i', 'f', '1', 'h', 'e', 'i', 'c'})));
        assertEquals(Optional.empty(), AlmacenImagenes.detectarExtension(new byte[] {(byte) 0x89, 'P'}));
    }

    @Test
    void guardaConNombreAleatorioDentroDeImgYDevuelveLaRutaPublica() throws Exception {
        AlmacenImagenes almacen = new AlmacenImagenes(frontend);
        String ruta = almacen.guardar(AlmacenImagenes.MARCAS, png());
        assertTrue(ruta.matches("/img/marcas/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.png"), ruta);
        Path archivo = frontend.resolve(ruta.substring(1));
        assertArrayEquals(png(), Files.readAllBytes(archivo));

        String otra = almacen.guardar(AlmacenImagenes.VEHICULOS, jpeg());
        assertTrue(otra.startsWith("/img/vehiculos/") && otra.endsWith(".jpg"), otra);
        assertNotEquals(ruta, otra);
        // The first file is kept: replaced images are never deleted.
        assertTrue(Files.exists(archivo));
    }

    @Test
    void rechazaVaciaFormatoDesconocidoYMasDeDosMegas() {
        AlmacenImagenes almacen = new AlmacenImagenes(frontend);
        ImagenInvalidaException vacia = assertThrows(ImagenInvalidaException.class,
                () -> almacen.guardar(AlmacenImagenes.MARCAS, new byte[0]));
        assertEquals(400, vacia.getCodigo());
        assertEquals(AlmacenImagenes.ERROR_VACIA, vacia.getMessage());

        ImagenInvalidaException svg = assertThrows(ImagenInvalidaException.class,
                () -> almacen.guardar(AlmacenImagenes.MARCAS, "<svg/>".getBytes(StandardCharsets.UTF_8)));
        assertEquals(415, svg.getCodigo());
        assertEquals(AlmacenImagenes.ERROR_FORMATO, svg.getMessage());

        byte[] grande = Arrays.copyOf(png(), AlmacenImagenes.TAMANO_MAXIMO + 1);
        ImagenInvalidaException excedida = assertThrows(ImagenInvalidaException.class,
                () -> almacen.guardar(AlmacenImagenes.MARCAS, grande));
        assertEquals(413, excedida.getCodigo());
        assertEquals(AlmacenImagenes.ERROR_TAMANO, excedida.getMessage());
        assertTrue(!Files.exists(frontend.resolve("img")), "nothing is written for a refused image");
    }

    @Test
    void justoDosMegasSeAcepta() throws Exception {
        String ruta = new AlmacenImagenes(frontend).guardar(AlmacenImagenes.MARCAS,
                Arrays.copyOf(png(), AlmacenImagenes.TAMANO_MAXIMO));
        assertEquals(AlmacenImagenes.TAMANO_MAXIMO, Files.size(frontend.resolve(ruta.substring(1))));
    }

    @Test
    void soloAceptaLasSubcarpetasConocidas() {
        AlmacenImagenes almacen = new AlmacenImagenes(frontend);
        assertThrows(IllegalArgumentException.class, () -> almacen.guardar("../templates", png()));
        assertThrows(IllegalArgumentException.class, () -> almacen.guardar("otra", png()));
    }

    @Test
    void descartarBorraSoloUnArchivoRecienGuardadoDentroDeImg() throws Exception {
        AlmacenImagenes almacen = new AlmacenImagenes(frontend);
        String ruta = almacen.guardar(AlmacenImagenes.MARCAS, png());
        Files.writeString(frontend.resolve("index.html"), "x");
        almacen.descartar("/../index.html");
        almacen.descartar("/img/../index.html");
        assertTrue(Files.exists(frontend.resolve("index.html")));
        almacen.descartar(ruta);
        assertTrue(!Files.exists(frontend.resolve(ruta.substring(1))));
    }
}
