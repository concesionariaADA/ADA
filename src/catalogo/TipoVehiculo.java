package catalogo;

/**
 * Un tipo de vehículo del catálogo (RN16), tal como se lista en el módulo de tipos de vehículo de
 * {@code /admin}. No confundir con el enum {@link modelo.TipoVehiculo} del dominio: este record es
 * una fila de listado con contadores.
 *
 * <p>[Record] clase inmutable de datos.
 *
 * @param id       id del tipo (1 AUTOMOVIL, 2 CAMIONETA, 3 MOTOCICLETA)
 * @param nombre   nombre del tipo
 * @param tipoVpic tipo de vehículo de vPIC del que provienen las marcas (car, truck, motorcycle),
 *                 o null
 * @param marcas   cantidad de marcas ofrecidas en este tipo, sin las dadas de baja lógicamente
 * @param modelos  cantidad de modelos de este tipo, sin los dados de baja lógicamente
 */
public record TipoVehiculo(int id, String nombre, String tipoVpic, long marcas, long modelos) {
}
