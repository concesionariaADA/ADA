package consola;

import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * Salida de consola que escribe solo caracteres ASCII: quita tildes, diéresis y la tilde de la ñ,
 * y cambia los símbolos ⚠ y ✔ por "!" y "OK".
 *
 * <p>El {@code cmd} de Windows usa por defecto la página de códigos 850, que muestra mal el texto
 * UTF-8 (por ejemplo "Opci├│n"). Como el texto ASCII se ve igual en cualquier página de códigos,
 * el menú se lee bien sin tener que ejecutar antes {@code chcp 65001}.
 *
 * <p>[Herencia] [Polimorfismo] extiende {@link PrintStream} y sobrescribe los métodos
 * {@code print}; {@code println}, {@code printf} y {@code format} terminan llamando a esos
 * métodos, así que todo lo que escribe {@link MenuConsola} pasa por {@link #quitarTildes}.
 */
public class SalidaSinTildes extends PrintStream {

    /** Marcas diacríticas que quedan separadas de su letra después de normalizar a NFD. */
    private static final Pattern MARCAS = Pattern.compile("\\p{M}+");

    /**
     * Crea la salida sobre el flujo dado, con vaciado automático en cada línea.
     *
     * @param destino flujo donde se escriben los bytes ASCII (la consola, o un buffer en los tests)
     */
    public SalidaSinTildes(OutputStream destino) {
        super(destino, true, StandardCharsets.US_ASCII);
    }

    /**
     * Devuelve el texto sin tildes ni símbolos que la consola no pueda mostrar.
     *
     * @param texto texto original (puede ser {@code null})
     * @return el texto en ASCII; {@code "null"} si el texto es {@code null}
     */
    public static String quitarTildes(String texto) {
        if (texto == null) {
            return "null";
        }
        String reemplazado = texto
                .replace("⚠", "!")
                .replace("✔", "OK")
                .replace("¿", "")
                .replace("¡", "");
        // NFD separa "é" en "e" + tilde combinable; luego se borran las marcas.
        return MARCAS.matcher(Normalizer.normalize(reemplazado, Normalizer.Form.NFD)).replaceAll("");
    }

    /** {@inheritDoc} Escribe el texto sin tildes. */
    @Override
    public void print(String texto) {
        super.print(quitarTildes(texto));
    }

    /** {@inheritDoc} Escribe el texto del objeto sin tildes. */
    @Override
    public void print(Object objeto) {
        super.print(quitarTildes(String.valueOf(objeto)));
    }

    /** {@inheritDoc} Escribe el carácter sin tilde. */
    @Override
    public void print(char caracter) {
        super.print(quitarTildes(String.valueOf(caracter)));
    }

    /** {@inheritDoc} Escribe los caracteres sin tildes. */
    @Override
    public void print(char[] caracteres) {
        super.print(quitarTildes(new String(caracteres)));
    }
}
