package com.ada.dominio;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VehiculoTest {

    private static Automovil automovil(String numeroSerie) {
        Automovil auto = new Automovil();
        auto.setNumeroSerie(numeroSerie);
        auto.setMarca("Toyota");
        auto.setModelo("Corolla");
        auto.setAnio(2024);
        auto.setColor("Blanco");
        auto.setKilometraje(0);
        auto.setPrecio(new BigDecimal("25000000.00"));
        auto.setCondicion(Condicion.NUEVA);
        auto.setEstado(EstadoUnidad.DISPONIBLE);
        auto.setTransmision(Transmision.AUTOMATICA);
        auto.setCarroceria(TipoCarroceria.SEDAN);
        return auto;
    }

    @Test
    void javaBeanTieneConstructorVacioYGettersSetters() {
        Motocicleta moto = new Motocicleta();
        assertNull(moto.getId());
        moto.setId(7L);
        moto.setCilindrada(150);
        moto.setEstilo(EstiloMotocicleta.CALLE);
        assertEquals(7L, moto.getId());
        assertEquals(150, moto.getCilindrada());
        assertEquals(EstiloMotocicleta.CALLE, moto.getEstilo());
    }

    @Test
    void cadaSubclaseInformaSuTipoPorPolimorfismo() {
        Camioneta camioneta = new Camioneta();
        camioneta.setCabina(TipoCabina.DOBLE);
        camioneta.setTraccion(Traccion.T4X4);
        Motocicleta moto = new Motocicleta();
        moto.setEstilo(EstiloMotocicleta.DEPORTIVA);
        moto.setCilindrada(600);

        List<Vehiculo> stock = List.of(automovil("VIN1"), camioneta, moto);

        assertEquals(List.of(TipoVehiculo.AUTOMOVIL, TipoVehiculo.CAMIONETA, TipoVehiculo.MOTOCICLETA),
                stock.stream().map(Vehiculo::getTipo).toList());
        assertEquals(List.of("Carrocería: Sedán", "Cabina: Doble, tracción 4x4",
                        "Estilo: Deportiva, 600 cc"),
                stock.stream().map(Vehiculo::getDetalleTipo).toList());
    }

    @Test
    void equalsYHashCodeUsanElNumeroDeSerie() {
        Automovil a = automovil("VIN1");
        Automovil mismoVin = automovil("VIN1");
        mismoVin.setColor("Rojo");
        Automovil otroVin = automovil("VIN2");

        assertEquals(a, mismoVin);
        assertEquals(a.hashCode(), mismoVin.hashCode());
        assertNotEquals(a, otroVin);
        Set<Vehiculo> conjunto = new HashSet<>(List.of(a, mismoVin, otroVin));
        assertEquals(2, conjunto.size());
    }

    @Test
    void vehiculosDeDistintoTipoNuncaSonIguales() {
        Motocicleta moto = new Motocicleta();
        moto.setNumeroSerie("VIN1");
        assertNotEquals(automovil("VIN1"), moto);
    }

    @Test
    void toStringMuestraLosDatosDelTpi() {
        // S10: the line starts with the serial number, never with the internal id.
        Automovil auto = automovil("8AJBA3CD1N1234567");
        auto.setId(3L);
        assertEquals("8AJBA3CD1N1234567 Automóvil Toyota Corolla 2024, Blanco, Nueva 0 km, $ 25000000.00"
                + " [Disponible] - Carrocería: Sedán", auto.toString());
    }

    @Test
    void comercializableSoloVendeUnidadesDisponibles() {
        Comercializable auto = automovil("VIN1");
        assertTrue(auto.estaALaVenta());
        assertEquals(new BigDecimal("25000000.00"), auto.getPrecio());
        ((Vehiculo) auto).setEstado(EstadoUnidad.VENDIDA);
        assertFalse(auto.estaALaVenta());
    }

    @Test
    void enumsConviertenDesdeYHaciaLaBase() {
        assertEquals(TipoVehiculo.CAMIONETA, TipoVehiculo.desdeId(2));
        assertEquals(3, TipoVehiculo.MOTOCICLETA.getId());
        assertEquals("4x2", Traccion.T4X2.getValorBase());
        assertEquals(Traccion.T4X4, Traccion.desdeValorBase("4x4"));
        assertThrows(IllegalArgumentException.class, () -> TipoVehiculo.desdeId(9));
        assertThrows(IllegalArgumentException.class, () -> Traccion.desdeValorBase("6x6"));
    }

    @Test
    void enumsDeD11TienenSoloLaListaReducida() {
        assertEquals(List.of(TipoCarroceria.SEDAN, TipoCarroceria.HATCHBACK, TipoCarroceria.COUPE),
                List.of(TipoCarroceria.values()));
        assertEquals(List.of(TipoCabina.SIMPLE, TipoCabina.DOBLE), List.of(TipoCabina.values()));
        assertEquals(List.of(EstiloMotocicleta.CALLE, EstiloMotocicleta.DEPORTIVA, EstiloMotocicleta.SCOOTER),
                List.of(EstiloMotocicleta.values()));
    }
}
