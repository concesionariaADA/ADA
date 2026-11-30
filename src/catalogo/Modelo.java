package catalogo;

/**
 * Un modelo del catálogo local (RN03 c, RN12), tal como se lista en el módulo de modelos de
 * {@code /admin}.
 *
 * <p>[Record] clase inmutable de datos. [Wrapper] {@code modelIdVpic} es {@link Integer} para
 * admitir {@code null}.
 *
 * @param id          id local
 * @param modelIdVpic Model_ID de vPIC, o null para un modelo que no proviene de vPIC
 * @param nombre      nombre del modelo
 * @param marca       nombre de su marca
 * @param tipo        nombre de su tipo de vehículo (AUTOMOVIL, CAMIONETA, MOTOCICLETA)
 * @param baja        dado de baja lógicamente (RN24)
 */
public record Modelo(int id, Integer modelIdVpic, String nombre, String marca, String tipo, boolean baja) {
}
