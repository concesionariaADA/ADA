package com.ada.dominio;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Year;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ValidacionVehiculoTest {

    private static final String VIN = "8AJBA3CD1N1234567";

    private static <T extends Vehiculo> T completar(T vehiculo, String numeroSerie) {
        vehiculo.setNumeroSerie(numeroSerie);
        vehiculo.setModeloId(10);
        vehiculo.setAnio(2020);
        vehiculo.setColor("Gris");
        vehiculo.setKilometraje(15000);
        vehiculo.setPrecio(new BigDecimal("1000"));
        vehiculo.setCondicion(Condicion.USADA);
        vehiculo.setEstado(EstadoUnidad.DISPONIBLE);
        vehiculo.setTransmision(Transmision.MECANICA);
        return vehiculo;
    }

    private static Automovil auto() {
        Automovil auto = completar(new Automovil(), VIN);
        auto.setCarroceria(TipoCarroceria.HATCHBACK);
        return auto;
    }

    private static Camioneta camioneta() {
        Camioneta camioneta = completar(new Camioneta(), VIN);
        camioneta.setCabina(TipoCabina.SIMPLE);
        camioneta.setTraccion(Traccion.T4X2);
        return camioneta;
    }

    private static Motocicleta moto() {
        Motocicleta moto = completar(new Motocicleta(), "CUADRO-001");
        moto.setEstilo(EstiloMotocicleta.SCOOTER);
        moto.setCilindrada(110);
        return moto;
    }

    private static void assertInvalido(Vehiculo vehiculo, Consumer<Vehiculo> cambio, String campo,
                                       String mensaje) {
        cambio.accept(vehiculo);
        DatoInvalidoException e = assertThrows(DatoInvalidoException.class, vehiculo::validar);
        assertEquals(campo, e.getCampo());
        assertEquals(mensaje, e.getMessage());
        assertInstanceOf(ExcepcionNegocio.class, e);
    }

    @Test
    void vehiculosCompletosSonValidos() {
        assertDoesNotThrow(() -> auto().validar());
        assertDoesNotThrow(() -> camioneta().validar());
        assertDoesNotThrow(() -> moto().validar());
    }

    @Test
    void datosComunesObligatorios() {
        assertInvalido(auto(), v -> v.setNumeroSerie("  "), "numeroSerie",
                "El número de serie es obligatorio.");
        assertInvalido(auto(), v -> v.setModeloId(null), "modelo", "El modelo es obligatorio.");
        assertInvalido(auto(), v -> v.setColor(""), "color", "El color es obligatorio.");
        assertInvalido(auto(), v -> v.setCondicion(null), "condicion", "La condición es obligatoria.");
        assertInvalido(auto(), v -> v.setEstado(null), "estado", "El estado es obligatorio.");
        assertInvalido(auto(), v -> v.setTransmision(null), "transmision",
                "La transmisión es obligatoria.");
    }

    @Test
    void anioEntre1900YElAnioSiguiente() {
        int siguiente = Year.now().getValue() + 1;
        String mensaje = "El año debe estar entre 1900 y " + siguiente + ".";
        assertInvalido(auto(), v -> v.setAnio(1899), "anio", mensaje);
        assertInvalido(auto(), v -> v.setAnio(siguiente + 1), "anio", mensaje);
        assertInvalido(auto(), v -> v.setAnio(null), "anio", mensaje);
        Automovil limite = auto();
        limite.setAnio(siguiente);
        assertDoesNotThrow(limite::validar);
    }

    @Test
    void precioMayorACeroRn15() {
        assertInvalido(auto(), v -> v.setPrecio(BigDecimal.ZERO), "precio",
                "El precio debe ser mayor a cero.");
        assertInvalido(auto(), v -> v.setPrecio(null), "precio", "El precio debe ser mayor a cero.");
    }

    @Test
    void kilometrajeSegunCondicionRn17() {
        assertInvalido(auto(), v -> {
            v.setCondicion(Condicion.NUEVA);
            v.setKilometraje(10);
        }, "kilometraje", "Una unidad nueva tiene 0 km.");
        assertInvalido(auto(), v -> v.setKilometraje(0), "kilometraje",
                "Una unidad usada tiene más de 0 km.");
        assertInvalido(auto(), v -> v.setKilometraje(null), "kilometraje",
                "El kilometraje es obligatorio.");
        Automovil nuevo = auto();
        nuevo.setCondicion(Condicion.NUEVA);
        nuevo.setKilometraje(0);
        assertDoesNotThrow(nuevo::validar);
    }

    @Test
    void autosYCamionetasUsanVinD12() {
        String mensaje = "El número de chasis (VIN) debe tener 17 caracteres, letras y números, sin I, O ni Q.";
        assertInvalido(auto(), v -> v.setNumeroSerie("ABC123"), "numeroSerie", mensaje);
        assertInvalido(camioneta(), v -> v.setNumeroSerie("8AJBA3CD1N123456O"), "numeroSerie", mensaje);
        Automovil minusculas = auto();
        minusculas.setNumeroSerie(VIN.toLowerCase());
        assertDoesNotThrow(minusculas::validar);
    }

    @Test
    void datosPropiosDeCadaTipo() {
        assertInvalido(auto(), v -> ((Automovil) v).setCarroceria(null), "carroceria",
                "La carrocería es obligatoria.");
        assertInvalido(camioneta(), v -> ((Camioneta) v).setCabina(null), "cabina",
                "La cabina es obligatoria.");
        assertInvalido(camioneta(), v -> ((Camioneta) v).setTraccion(null), "traccion",
                "La tracción es obligatoria.");
        assertInvalido(moto(), v -> ((Motocicleta) v).setEstilo(null), "estilo",
                "El estilo es obligatorio.");
        assertInvalido(moto(), v -> ((Motocicleta) v).setCilindrada(0), "cilindrada",
                "La cilindrada debe ser un entero positivo.");
    }

    @Test
    void excepcionesDeStockLlevanSuDato() {
        VehiculoNoEncontradoException noEncontrado = new VehiculoNoEncontradoException(5L);
        assertEquals("No existe un vehículo con id 5.", noEncontrado.getMessage());
        assertEquals(5L, noEncontrado.getId());
        VehiculoDuplicadoException duplicado = new VehiculoDuplicadoException("X1");
        assertEquals("Ya existe un vehículo con número de serie X1.", duplicado.getMessage());
        assertInstanceOf(ExcepcionNegocio.class, duplicado);
    }
}
