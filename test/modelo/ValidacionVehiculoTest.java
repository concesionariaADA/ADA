package modelo;

import exception.DatoInvalidoException;
import exception.ExcepcionNegocio;
import exception.VehiculoDuplicadoException;
import exception.VehiculoNoEncontradoException;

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

    private static void assertCampoInvalido(org.junit.jupiter.api.function.Executable validacion, String campo,
                                            String mensaje) {
        DatoInvalidoException e = assertThrows(DatoInvalidoException.class, validacion);
        assertEquals(campo, e.getCampo());
        assertEquals(mensaje, e.getMessage());
    }

    @Test
    void numeroDeSerieSeValidaPorCampoSegunElTipo() {
        String mensajeVin = "El número de chasis (VIN) debe tener 17 caracteres, letras y números, sin I, O ni Q.";
        String obligatorio = "El número de serie es obligatorio.";
        assertCampoInvalido(() -> new Automovil().validarNumeroSerie("ABC123"), "numeroSerie", mensajeVin);
        assertCampoInvalido(() -> new Camioneta().validarNumeroSerie("8AJBA3CD1N123456O"), "numeroSerie",
                mensajeVin);
        assertCampoInvalido(() -> new Automovil().validarNumeroSerie("  "), "numeroSerie", obligatorio);
        assertCampoInvalido(() -> new Motocicleta().validarNumeroSerie(null), "numeroSerie", obligatorio);
        assertDoesNotThrow(() -> new Automovil().validarNumeroSerie(" " + VIN.toLowerCase() + " "));
        assertDoesNotThrow(() -> new Camioneta().validarNumeroSerie(VIN));
        // A frame number (RN22) has no VIN format.
        assertDoesNotThrow(() -> new Motocicleta().validarNumeroSerie("ABC123"));
    }

    @Test
    void datosComunesSeValidanPorCampo() {
        int siguiente = Year.now().getValue() + 1;
        String mensajeAnio = "El año debe estar entre 1900 y " + siguiente + ".";
        assertCampoInvalido(() -> Vehiculo.validarAnio(1899), "anio", mensajeAnio);
        assertCampoInvalido(() -> Vehiculo.validarAnio(siguiente + 1), "anio", mensajeAnio);
        assertCampoInvalido(() -> Vehiculo.validarAnio(null), "anio", mensajeAnio);
        assertDoesNotThrow(() -> Vehiculo.validarAnio(1900));
        assertDoesNotThrow(() -> Vehiculo.validarAnio(siguiente));

        assertCampoInvalido(() -> Vehiculo.validarColor(" "), "color", "El color es obligatorio.");
        assertCampoInvalido(() -> Vehiculo.validarColor(null), "color", "El color es obligatorio.");
        assertDoesNotThrow(() -> Vehiculo.validarColor("Gris"));

        String mensajePrecio = "El precio debe ser mayor a cero.";
        assertCampoInvalido(() -> Vehiculo.validarPrecio(null), "precio", mensajePrecio);
        assertCampoInvalido(() -> Vehiculo.validarPrecio(BigDecimal.ZERO), "precio", mensajePrecio);
        assertCampoInvalido(() -> Vehiculo.validarPrecio(new BigDecimal("-1")), "precio", mensajePrecio);
        assertCampoInvalido(() -> Vehiculo.validarPrecio(new BigDecimal("10000000000")), "precio",
                "El precio no puede superar 9999999999.99.");
        assertDoesNotThrow(() -> Vehiculo.validarPrecio(new BigDecimal("9999999999.99")));
        assertDoesNotThrow(() -> Vehiculo.validarPrecio(new BigDecimal("0.01")));

        assertCampoInvalido(() -> Motocicleta.validarCilindrada(0), "cilindrada",
                "La cilindrada debe ser un entero positivo.");
        assertCampoInvalido(() -> Motocicleta.validarCilindrada(null), "cilindrada",
                "La cilindrada debe ser un entero positivo.");
        assertDoesNotThrow(() -> Motocicleta.validarCilindrada(110));
    }

    @Test
    void kilometrajeSeValidaPorCampoNuncaNegativo() {
        String negativo = "El kilometraje no puede ser negativo.";
        assertCampoInvalido(() -> Vehiculo.validarKilometraje(Condicion.USADA, -5), "kilometraje", negativo);
        assertCampoInvalido(() -> Vehiculo.validarKilometraje(Condicion.NUEVA, -5), "kilometraje", negativo);
        assertCampoInvalido(() -> Vehiculo.validarKilometraje(Condicion.USADA, 0), "kilometraje",
                "Una unidad usada tiene más de 0 km.");
        assertCampoInvalido(() -> Vehiculo.validarKilometraje(Condicion.NUEVA, 10), "kilometraje",
                "Una unidad nueva tiene 0 km.");
        assertCampoInvalido(() -> Vehiculo.validarKilometraje(Condicion.USADA, null), "kilometraje",
                "El kilometraje es obligatorio.");
        assertDoesNotThrow(() -> Vehiculo.validarKilometraje(Condicion.NUEVA, 0));
        assertDoesNotThrow(() -> Vehiculo.validarKilometraje(Condicion.USADA, 1));
        // validar() applies the same rule to the whole vehicle.
        assertInvalido(auto(), v -> v.setKilometraje(-5), "kilometraje", negativo);
        assertInvalido(auto(), v -> v.setPrecio(new BigDecimal("-1")), "precio", "El precio debe ser mayor a cero.");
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
