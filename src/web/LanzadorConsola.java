package web;

import java.io.IOException;

/**
 * Abre el menú de consola del TFI ({@code consola.AppConsola}) en una ventana de terminal de la PC
 * servidor (T6, S8). La API de admin depende solo de esta interfaz, así las pruebas inyectan un
 * doble y nunca arrancan un proceso real.
 *
 * <p>[Interfaz] la implementación real es {@link LanzadorConsolaWindows}.
 * [Patrón de diseño: Inyección de dependencias] {@link ManejadorApiAdmin} la recibe por
 * constructor.
 */
public interface LanzadorConsola {

    /**
     * Indica si este lanzador puede abrir una terminal en el sistema operativo actual.
     *
     * @return true cuando el sistema es compatible
     */
    boolean esSistemaSoportado();

    /**
     * Abre una nueva ventana de terminal que ejecuta el menú de consola. Solo se llama cuando
     * {@link #esSistemaSoportado()} es true.
     *
     * @throws IOException cuando no se puede iniciar el proceso de la terminal
     */
    void abrir() throws IOException;
}
