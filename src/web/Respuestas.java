package web;

import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Pequeños métodos auxiliares para escribir respuestas HTTP; el JSON se escribe a mano (sin
 * bibliotecas, D03b).
 *
 * <p>[Capa de presentación: web] clase utilitaria (solo métodos estáticos y constructor privado)
 * que usan todos los manejadores.
 *
 * <p>[Seguridad] toda respuesta lleva {@code X-Content-Type-Options: nosniff}, así el navegador
 * respeta el {@code Content-Type} declarado y no "adivina" otro (por ejemplo, no ejecuta como
 * script un archivo subido). {@link #textoJson(String)} escapa los caracteres peligrosos.
 */
final class Respuestas {

    /** Tipo de contenido de las respuestas JSON. */
    static final String TIPO_JSON = "application/json; charset=utf-8";
    /** Tipo de contenido de las respuestas de texto plano. */
    static final String TIPO_TEXTO = "text/plain; charset=utf-8";

    /** Impide crear instancias. */
    private Respuestas() {
    }

    /**
     * Envía una respuesta completa; para las peticiones HEAD solo se envían las cabeceras.
     *
     * @param intercambio   petición y respuesta HTTP
     * @param codigo        código de estado HTTP
     * @param tipoContenido valor de la cabecera {@code Content-Type}
     * @param cuerpo        bytes del cuerpo (puede estar vacío)
     * @throws IOException si falla la escritura de la respuesta
     */
    static void enviar(HttpExchange intercambio, int codigo, String tipoContenido, byte[] cuerpo)
            throws IOException {
        intercambio.getResponseHeaders().set("Content-Type", tipoContenido);
        intercambio.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        // Longitud -1 en sendResponseHeaders significa "sin cuerpo".
        if ("HEAD".equals(intercambio.getRequestMethod()) || cuerpo.length == 0) {
            intercambio.sendResponseHeaders(codigo, -1);
            return;
        }
        intercambio.sendResponseHeaders(codigo, cuerpo.length);
        try (OutputStream salida = intercambio.getResponseBody()) {
            salida.write(cuerpo);
        }
    }

    /**
     * Envía un JSON ya armado, codificado en UTF-8.
     *
     * @param intercambio petición y respuesta HTTP
     * @param codigo      código de estado HTTP
     * @param json        texto JSON
     * @throws IOException si falla la escritura de la respuesta
     */
    static void enviarJson(HttpExchange intercambio, int codigo, String json) throws IOException {
        enviar(intercambio, codigo, TIPO_JSON, json.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Envía 404 en texto plano.
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla la escritura de la respuesta
     */
    static void noEncontrado(HttpExchange intercambio) throws IOException {
        enviar(intercambio, 404, TIPO_TEXTO, "No encontrado".getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Envía 401 para las llamadas a la API de admin sin una sesión válida.
     *
     * @param intercambio petición y respuesta HTTP
     * @throws IOException si falla la escritura de la respuesta
     */
    static void noAutorizado(HttpExchange intercambio) throws IOException {
        enviarJson(intercambio, 401, "{\"error\":\"no autorizado\"}");
    }

    /**
     * Encierra {@code valor} entre comillas como cadena JSON. Además de los escapes obligatorios,
     * también se escapan {@code <}, {@code >}, {@code &} y los separadores de línea de JavaScript
     * (U+2028 y U+2029), así el valor es seguro incluso si alguna página lo incrusta.
     *
     * @param valor texto a convertir (no null)
     * @return el literal JSON, con las comillas incluidas
     */
    static String textoJson(String valor) {
        StringBuilder texto = new StringBuilder(valor.length() + 2).append('"');
        for (int i = 0; i < valor.length(); i++) {
            char c = valor.charAt(i);
            switch (c) {
                case '"' -> texto.append("\\\"");
                case '\\' -> texto.append("\\\\");
                case '\n' -> texto.append("\\n");
                case '\r' -> texto.append("\\r");
                case '\t' -> texto.append("\\t");
                default -> {
                    // Caracteres de control y de HTML se escriben como escape Unicode de 4 dígitos hexadecimales.
                    if (c < 0x20 || c == '<' || c == '>' || c == '&' || c == '\u2028' || c == '\u2029') {
                        texto.append(String.format("\\u%04x", (int) c));
                    } else {
                        texto.append(c);
                    }
                }
            }
        }
        return texto.append('"').toString();
    }

    /**
     * Envía 405 con la cabecera {@code Allow} que lista los métodos aceptados.
     *
     * @param intercambio petición y respuesta HTTP
     * @param permitidos  métodos aceptados, p. ej. {@code "GET, HEAD"}
     * @throws IOException si falla la escritura de la respuesta
     */
    static void metodoNoPermitido(HttpExchange intercambio, String permitidos) throws IOException {
        intercambio.getResponseHeaders().set("Allow", permitidos);
        enviar(intercambio, 405, TIPO_TEXTO, "Método no permitido".getBytes(StandardCharsets.UTF_8));
    }
}
