package web;

/**
 * Contadores que muestra el panel de inicio de {@code /admin}. Las unidades, los clientes y los
 * empleados solo cuentan las filas sin baja lógica ({@code baja = false}).
 *
 * <p>[Record] clase inmutable de datos que se serializa a JSON en {@code GET /api/admin/panel}.
 *
 * @param unidadesDisponibles unidades en estado DISPONIBLE
 * @param unidadesReservadas  unidades en estado RESERVADA
 * @param unidadesVendidas    unidades en estado VENDIDA
 * @param ventasConfirmadas   ventas en estado CONFIRMADA
 * @param clientes            clientes activos
 * @param empleados           empleados activos
 */
public record ResumenPanel(
        long unidadesDisponibles,
        long unidadesReservadas,
        long unidadesVendidas,
        long ventasConfirmadas,
        long clientes,
        long empleados) {
}
