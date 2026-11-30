// Paquete de las clases del dominio.
package modelo;

/**
 * Constante del dominio con una etiqueta legible, usada por el menú de consola para mostrar
 * las opciones de cualquier enum de la misma forma.
 *
 * <p>[Interfaz] la implementan todos los enums del modelo: {@link Condicion},
 * {@link EstadoUnidad}, {@link EstiloMotocicleta}, {@link TipoCabina}, {@link TipoCarroceria},
 * {@link TipoVehiculo}, {@link Traccion} y {@link Transmision}.
 *
 * <p>[Polimorfismo] {@code Vehiculo.describir(Descriptible)} y el menú de consola reciben un
 * {@code Descriptible} y llaman a {@link #getDescripcion()}; en tiempo de ejecución se ejecuta
 * la versión del enum concreto (enlace dinámico).
 */
// [Interfaz] declaración de la interfaz pública.
public interface Descriptible {

    /**
     * Etiqueta que ve el usuario, por ejemplo "Sedán" para {@code TipoCarroceria.SEDAN}.
     *
     * @return etiqueta legible de la constante
     */
    // Método abstracto que cada enum implementa con su propia descripción.
    String getDescripcion();
}
