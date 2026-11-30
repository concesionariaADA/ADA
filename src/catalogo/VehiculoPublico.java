package catalogo;

import modelo.Condicion;
import modelo.EstiloMotocicleta;
import modelo.TipoCabina;
import modelo.TipoCarroceria;
import modelo.TipoVehiculo;
import modelo.Traccion;
import modelo.Transmision;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Una unidad disponible tal como la muestra el frontoffice (S6). No lleva id interno ni número de
 * serie: la página pública solo necesita lo que un comprador lee en la tarjeta. Los campos de tipo
 * que no corresponden a {@link #tipo()} son null (carroceria para autos; cabina y traccion para
 * camionetas; estilo y cilindrada para motocicletas), al igual que los valores cargados antes de
 * que existieran las listas de D11.
 *
 * <p>[Record] clase inmutable de datos. [Wrapper] {@code cilindrada} es {@link Integer} para
 * admitir {@code null}, y el precio usa {@link BigDecimal} para no perder exactitud.
 *
 * @param marcaId     id de la marca de la unidad (un id público: las páginas de marca ya lo usan)
 * @param marca       nombre de la marca de la unidad, para las tarjetas del catálogo completo (L6)
 * @param tipo        tipo de vehículo de la unidad
 * @param modelo      nombre del modelo
 * @param anio        año de fabricación
 * @param color       color, o null
 * @param condicion   condición (0 km o usado)
 * @param kilometraje kilómetros recorridos
 * @param precio      precio de venta
 * @param transmision transmisión, o null
 * @param carroceria  carrocería (solo automóviles), o null
 * @param cabina      cabina (solo camionetas), o null
 * @param traccion    tracción (solo camionetas), o null
 * @param estilo      estilo (solo motocicletas), o null
 * @param cilindrada  cilindrada en cc (solo motocicletas), o null
 * @param imagen      ruta de la imagen web en el servidor ({@code /img/vehiculos/<uuid>.<ext>}) o
 *                    null
 */
public record VehiculoPublico(int marcaId, String marca, TipoVehiculo tipo, String modelo, int anio, String color,
                              Condicion condicion, int kilometraje, BigDecimal precio,
                              Transmision transmision, TipoCarroceria carroceria, TipoCabina cabina,
                              Traccion traccion, EstiloMotocicleta estilo, Integer cilindrada,
                              String imagen) {

    /**
     * Constructor compacto: exige los datos que toda tarjeta muestra.
     *
     * @throws NullPointerException si marca, tipo, modelo, condicion o precio es null
     */
    public VehiculoPublico {
        Objects.requireNonNull(marca);
        Objects.requireNonNull(tipo);
        Objects.requireNonNull(modelo);
        Objects.requireNonNull(condicion);
        Objects.requireNonNull(precio);
    }
}
