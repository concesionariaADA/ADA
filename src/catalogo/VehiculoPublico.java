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
 * An available unit as the front office shows it (S6). It carries no internal id and no serial
 * number: the public page only needs what a buyer reads on the card. The type fields that do not
 * apply to {@link #tipo()} are null (carroceria for cars; cabina and traccion for pickups; estilo
 * and cilindrada for motorcycles), as are values loaded before the D11 lists existed.
 *
 * @param marcaId id of the unit's brand (a public id: the brand pages already use it)
 * @param marca   name of the unit's brand, for the full catalog cards (L6)
 * @param imagen server path of the web image ({@code /img/vehiculos/<uuid>.<ext>}) or null
 */
public record VehiculoPublico(int marcaId, String marca, TipoVehiculo tipo, String modelo, int anio, String color,
                              Condicion condicion, int kilometraje, BigDecimal precio,
                              Transmision transmision, TipoCarroceria carroceria, TipoCabina cabina,
                              Traccion traccion, EstiloMotocicleta estilo, Integer cilindrada,
                              String imagen) {

    public VehiculoPublico {
        Objects.requireNonNull(marca);
        Objects.requireNonNull(tipo);
        Objects.requireNonNull(modelo);
        Objects.requireNonNull(condicion);
        Objects.requireNonNull(precio);
    }
}
