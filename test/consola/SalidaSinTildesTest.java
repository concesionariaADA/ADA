package consola;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The console output must be plain ASCII so cmd shows it without broken characters. */
class SalidaSinTildesTest {

    @Test
    void quitarTildesRemovesAccentsEnieAndSymbols() {
        assertEquals("Alta de vehiculo", SalidaSinTildes.quitarTildes("Alta de vehículo"));
        assertEquals("Opcion: ", SalidaSinTildes.quitarTildes("Opción: "));
        assertEquals("ANO Pena Citroen", SalidaSinTildes.quitarTildes("AÑO Peña Citroën"));
        assertEquals("! Dato invalido", SalidaSinTildes.quitarTildes("⚠ Dato inválido"));
        assertEquals("OK Vehiculo registrado", SalidaSinTildes.quitarTildes("✔ Vehículo registrado"));
        assertEquals("Confirma? Listo!", SalidaSinTildes.quitarTildes("¿Confirma? ¡Listo!"));
    }

    @Test
    void printlnPrintAndPrintfWriteOnlyAscii() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        SalidaSinTildes salida = new SalidaSinTildes(bytes);

        salida.println("2. Alta de vehículo");
        salida.print("Opción: ");
        salida.printf("%s %d%n", "Camión", 3);
        salida.println((Object) "Señal");
        salida.flush();

        String texto = bytes.toString(StandardCharsets.US_ASCII);
        String esperado = "2. Alta de vehiculo" + System.lineSeparator()
                + "Opcion: " + "Camion 3" + System.lineSeparator()
                + "Senal" + System.lineSeparator();
        assertEquals(esperado, texto);
        for (byte b : bytes.toByteArray()) {
            assertEquals(true, b >= 0, "non-ASCII byte written: " + b);
        }
    }
}
