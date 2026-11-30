package com.ada.servidor;

import com.ada.autenticacion.AlmacenSesiones;
import com.ada.autenticacion.HashContrasena;
import com.ada.autenticacion.ServicioAutenticacion;
import com.ada.dominio.Automovil;
import com.ada.dominio.Camioneta;
import com.ada.dominio.Condicion;
import com.ada.dominio.EstadoUnidad;
import com.ada.dominio.EstiloMotocicleta;
import com.ada.dominio.Motocicleta;
import com.ada.dominio.TipoCabina;
import com.ada.dominio.TipoCarroceria;
import com.ada.dominio.TipoVehiculo;
import com.ada.dominio.Traccion;
import com.ada.dominio.Transmision;
import com.ada.dominio.Vehiculo;
import com.ada.empleados.CredencialEmpleado;
import com.ada.empleados.RepositorioCredenciales;
import com.ada.panel.ResumenPanel;
import com.ada.persistencia.CatalogoVehiculos;
import com.ada.persistencia.ElementoCatalogo;
import com.ada.persistencia.PersistenciaException;
import com.ada.persistencia.RepositorioImagenesUnidad;
import com.ada.persistencia.RepositorioVehiculos;
import com.ada.servicio.ServicioStock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Alta, edición and visualización of cars, pickups and motorcycles from the {@code /admin}
 * vehicle pages (AbmVehiculosAdmin): the endpoints through the real server and the real
 * {@link ServicioStock}, over an in-memory stock that the console would read the same way, plus
 * the "+ AGREGAR" button, the "Acción" column and the modals.
 */
class AbmVehiculosAdminTest {

    private static final String CLAVE = "clave-secreta-1";
    private static final String HASH = HashContrasena.generar(CLAVE.toCharArray());
    private static final Pattern COOKIE_SESION = Pattern.compile(
            "ADA_SESION=([A-Za-z0-9_-]{43}); Path=/; HttpOnly; SameSite=Strict");
    private static final String VIN = "8AJBA3CD1N1234567";
    private static final String CAMIONETA = "8AJFR22G1N7654321";
    private static final String MOTO = "CUADRO-77";

    private ServidorWeb servidor;
    private final HttpClient cliente = HttpClient.newHttpClient();
    private final Stock repositorio = new Stock();
    private final ServicioStock stock = new ServicioStock(repositorio, new Catalogo());
    private final Imagenes imagenes = new Imagenes();

    /** Temporary frontend of the image tests: no test image lands in the project's frontend/img. */
    @TempDir
    Path frontendTemporal;

    @AfterEach
    void detener() {
        if (servidor != null) {
            servidor.detener();
        }
    }

    // --- Alta ---

    @Test
    void altaGuardaElAutoEnElStockYDevuelve201ConElVin() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = post("/api/admin/vehiculos/alta", formularioAuto(" 8ajba3cd1n1234567 "), sesion());
        assertEquals(201, respuesta.statusCode(), respuesta.body());
        assertEquals("{\"ok\":true,\"numeroSerie\":\"" + VIN + "\"}", respuesta.body());
        assertEquals(1, repositorio.activos.size());
        Automovil guardado = assertInstanceOf(Automovil.class, repositorio.activos.values().iterator().next());
        assertEquals(VIN, guardado.getNumeroSerie());
        assertEquals(10, guardado.getModeloId());
        assertEquals("Corolla", guardado.getModelo());
        assertEquals(2024, guardado.getAnio());
        assertEquals("Gris", guardado.getColor());
        assertEquals(Condicion.NUEVA, guardado.getCondicion());
        assertEquals(0, guardado.getKilometraje());
        assertEquals(new BigDecimal("25000000.50"), guardado.getPrecio());
        assertEquals(EstadoUnidad.DISPONIBLE, guardado.getEstado());
        assertEquals(Transmision.AUTOMATICA, guardado.getTransmision());
        assertEquals(TipoCarroceria.SEDAN, guardado.getCarroceria());
    }

    @Test
    void altaDeCamionetaGuardaCabinaYTraccion() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = post("/api/admin/vehiculos/alta", formularioCamioneta(CAMIONETA), sesion());
        assertEquals(201, respuesta.statusCode(), respuesta.body());
        assertEquals("{\"ok\":true,\"numeroSerie\":\"" + CAMIONETA + "\"}", respuesta.body());
        Camioneta guardada = assertInstanceOf(Camioneta.class, repositorio.porSerie(CAMIONETA));
        assertEquals(20, guardada.getModeloId());
        assertEquals("Ranger", guardada.getModelo());
        assertEquals("Ford", guardada.getMarca());
        assertEquals(TipoCabina.DOBLE, guardada.getCabina());
        assertEquals(Traccion.T4X4, guardada.getTraccion());
        assertEquals(EstadoUnidad.DISPONIBLE, guardada.getEstado());
    }

    @Test
    void altaDeCamionetaSinTraccionDevuelve400ConElCampoYNoGuarda() throws Exception {
        iniciar();
        Map<String, String> campos = formularioCamioneta(CAMIONETA);
        campos.remove("traccion");
        HttpResponse<String> respuesta = post("/api/admin/vehiculos/alta", campos, sesion());
        assertEquals(400, respuesta.statusCode());
        assertTrue(respuesta.body().contains("\"campo\":\"traccion\""), respuesta.body());
        assertTrue(repositorio.activos.isEmpty());
    }

    @Test
    void editarCamionetaCambiaElEstadoYLaTraccionPorVinYSigueListada() throws Exception {
        iniciar();
        String token = sesion();
        assertEquals(201, post("/api/admin/vehiculos/alta", formularioCamioneta(CAMIONETA), token).statusCode());
        Long id = repositorio.porSerie(CAMIONETA).getId();
        Map<String, String> cambios = formularioCamioneta(CAMIONETA);
        cambios.put("traccion", "T4X2");
        cambios.put("estado", "VENDIDA");
        HttpResponse<String> respuesta = post("/api/admin/vehiculos/editar", cambios, token);
        assertEquals(200, respuesta.statusCode(), respuesta.body());
        Camioneta editada = assertInstanceOf(Camioneta.class, repositorio.porSerie(CAMIONETA));
        assertEquals(id, editada.getId());
        assertEquals(Traccion.T4X2, editada.getTraccion());
        assertEquals(EstadoUnidad.VENDIDA, editada.getEstado());
        String lista = get("/api/admin/vehiculos?tipo=CAMIONETA", token).body();
        assertTrue(lista.contains("\"estado\":\"Vendida\""), lista);
    }

    @Test
    void detalleDeCamionetaDevuelveCabinaYTraccionConSusCodigos() throws Exception {
        iniciar();
        String token = sesion();
        post("/api/admin/vehiculos/alta", formularioCamioneta(CAMIONETA), token);
        String cuerpo = get("/api/admin/vehiculos/detalle?numeroSerie=" + CAMIONETA, token).body();
        assertTrue(cuerpo.startsWith("{\"tipo\":\"CAMIONETA\",\"numeroSerie\":\"" + CAMIONETA + "\",\"marca\":\"Ford\","
                + "\"modelo\":\"Ranger\",\"modeloId\":20,"), cuerpo);
        assertTrue(cuerpo.endsWith(",\"cabina\":\"Doble\",\"cabinaCodigo\":\"DOBLE\","
                + "\"traccion\":\"4x4\",\"traccionCodigo\":\"T4X4\",\"imagen\":null}"), cuerpo);
        assertFalse(cuerpo.contains("\"id\""));
    }

    @Test
    void elTipoDeUnVehiculoNoCambiaAlEditar() throws Exception {
        iniciar();
        String token = sesion();
        post("/api/admin/vehiculos/alta", formularioCamioneta(CAMIONETA), token);
        Map<String, String> comoAuto = formularioAuto(CAMIONETA);
        assertEquals(400, post("/api/admin/vehiculos/editar", comoAuto, token).statusCode(),
                "a car model of another brand is not a model of the pickup");
        assertInstanceOf(Camioneta.class, repositorio.porSerie(CAMIONETA));
    }

    @Test
    void altaDeMotoGuardaEstiloYCilindradaConSuNumeroDeCuadro() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = post("/api/admin/vehiculos/alta", formularioMoto(" cuadro-77 "), sesion());
        assertEquals(201, respuesta.statusCode(), respuesta.body());
        assertEquals("{\"ok\":true,\"numeroSerie\":\"" + MOTO + "\"}", respuesta.body());
        Motocicleta guardada = assertInstanceOf(Motocicleta.class, repositorio.porSerie(MOTO));
        assertEquals(30, guardada.getModeloId());
        assertEquals("Wave", guardada.getModelo());
        assertEquals("Honda", guardada.getMarca());
        assertEquals(EstiloMotocicleta.SCOOTER, guardada.getEstilo());
        assertEquals(110, guardada.getCilindrada());
    }

    @Test
    void altaDeMotoSinCilindradaOConTextoDevuelve400ConElCampoYNoGuarda() throws Exception {
        iniciar();
        String token = sesion();
        Map<String, String> sinCilindrada = formularioMoto(MOTO);
        sinCilindrada.remove("cilindrada");
        HttpResponse<String> respuesta = post("/api/admin/vehiculos/alta", sinCilindrada, token);
        assertEquals(400, respuesta.statusCode());
        assertTrue(respuesta.body().contains("\"campo\":\"cilindrada\""), respuesta.body());
        Map<String, String> texto = formularioMoto(MOTO);
        texto.put("cilindrada", "mucha");
        respuesta = post("/api/admin/vehiculos/alta", texto, token);
        assertEquals(400, respuesta.statusCode());
        assertEquals("{\"error\":\"La cilindrada debe ser un número entero.\",\"campo\":\"cilindrada\"}", respuesta.body());
        assertTrue(repositorio.activos.isEmpty());
    }

    @Test
    void editarMotoCambiaElEstadoYLaCilindradaPorCuadroYSigueListada() throws Exception {
        iniciar();
        String token = sesion();
        assertEquals(201, post("/api/admin/vehiculos/alta", formularioMoto(MOTO), token).statusCode());
        Long id = repositorio.porSerie(MOTO).getId();
        Map<String, String> cambios = formularioMoto(MOTO);
        cambios.put("cilindrada", "125");
        cambios.put("estado", "FUERA_DE_EXHIBICION");
        HttpResponse<String> respuesta = post("/api/admin/vehiculos/editar", cambios, token);
        assertEquals(200, respuesta.statusCode(), respuesta.body());
        Motocicleta editada = assertInstanceOf(Motocicleta.class, repositorio.porSerie(MOTO));
        assertEquals(id, editada.getId());
        assertEquals(125, editada.getCilindrada());
        assertEquals(EstadoUnidad.FUERA_DE_EXHIBICION, editada.getEstado());
        String lista = get("/api/admin/vehiculos?tipo=MOTOCICLETA", token).body();
        assertTrue(lista.contains("\"estado\":\"Fuera de exhibición\""), lista);
    }

    @Test
    void detalleDeMotoDevuelveEstiloConSuCodigoYCilindrada() throws Exception {
        iniciar();
        String token = sesion();
        post("/api/admin/vehiculos/alta", formularioMoto(MOTO), token);
        String cuerpo = get("/api/admin/vehiculos/detalle?numeroSerie=" + MOTO, token).body();
        assertTrue(cuerpo.startsWith("{\"tipo\":\"MOTOCICLETA\",\"numeroSerie\":\"" + MOTO + "\",\"marca\":\"Honda\","
                + "\"modelo\":\"Wave\",\"modeloId\":30,"), cuerpo);
        assertTrue(cuerpo.endsWith(",\"estilo\":\"Scooter\",\"estiloCodigo\":\"SCOOTER\",\"cilindrada\":110,\"imagen\":null}"), cuerpo);
        assertFalse(cuerpo.contains("\"id\""));
    }

    @Test
    void opcionesDeMotoDevuelveSusMarcasYEstilos() throws Exception {
        iniciar();
        String moto = get("/api/admin/vehiculos/opciones?tipo=MOTOCICLETA", sesion()).body();
        assertTrue(moto.startsWith("{\"marcas\":[{\"id\":3,\"nombre\":\"Honda\"}]"), moto);
        assertTrue(moto.endsWith(",\"estilos\":[{\"codigo\":\"CALLE\",\"descripcion\":\"Calle\"},"
                + "{\"codigo\":\"DEPORTIVA\",\"descripcion\":\"Deportiva\"},"
                + "{\"codigo\":\"SCOOTER\",\"descripcion\":\"Scooter\"}]}"), moto);
    }

    @Test
    void tipoFaltanteOInvalidoDevuelve400ConElMensajeDeLaListaYNoGuarda() throws Exception {
        iniciar();
        String token = sesion();
        Map<String, String> sinTipo = formularioMoto(MOTO);
        sinTipo.remove("tipo");
        HttpResponse<String> respuesta = post("/api/admin/vehiculos/alta", sinTipo, token);
        assertEquals(400, respuesta.statusCode());
        assertEquals("{\"error\":\"" + ManejadorApiAdmin.ERROR_TIPO_FALTANTE + "\",\"campo\":\"tipo\"}", respuesta.body());
        Map<String, String> barco = formularioMoto(MOTO);
        barco.put("tipo", "BARCO");
        respuesta = post("/api/admin/vehiculos/alta", barco, token);
        assertEquals(400, respuesta.statusCode());
        assertEquals("{\"error\":\"" + ManejadorApiAdmin.ERROR_TIPO_INVALIDO + "\",\"campo\":\"tipo\"}", respuesta.body());
        assertEquals(400, get("/api/admin/vehiculos/modelos?tipo=&marcaId=3", token).statusCode());
        assertTrue(repositorio.activos.isEmpty());
    }

    @Test
    void altaConVinRepetidoDevuelve409YNoGuarda() throws Exception {
        iniciar();
        String token = sesion();
        assertEquals(201, post("/api/admin/vehiculos/alta", formularioAuto(VIN), token).statusCode());
        HttpResponse<String> respuesta = post("/api/admin/vehiculos/alta", formularioAuto(VIN), token);
        assertEquals(409, respuesta.statusCode());
        assertEquals("{\"error\":\"Ya existe un vehículo con número de serie " + VIN + ".\",\"campo\":\"numeroSerie\"}",
                respuesta.body());
        assertEquals(1, repositorio.activos.size());
    }

    @Test
    void altaConDatoInvalidoDevuelve400ConElCampoYNoGuarda() throws Exception {
        iniciar();
        String token = sesion();
        Map<String, String> usadoSinKm = formularioAuto(VIN);
        usadoSinKm.put("condicion", "USADA");
        HttpResponse<String> respuesta = post("/api/admin/vehiculos/alta", usadoSinKm, token);
        assertEquals(400, respuesta.statusCode());
        assertTrue(respuesta.body().contains("\"campo\":\"kilometraje\""), respuesta.body());

        Map<String, String> precioTexto = formularioAuto(VIN);
        precioTexto.put("precio", "mucho");
        respuesta = post("/api/admin/vehiculos/alta", precioTexto, token);
        assertEquals(400, respuesta.statusCode());
        assertTrue(respuesta.body().contains("\"campo\":\"precio\""), respuesta.body());

        Map<String, String> modeloDeOtraMarca = formularioAuto(VIN);
        modeloDeOtraMarca.put("modeloId", "99");
        respuesta = post("/api/admin/vehiculos/alta", modeloDeOtraMarca, token);
        assertEquals(400, respuesta.statusCode());
        assertEquals("{\"error\":\"" + AbmVehiculosAdmin.ERROR_MODELO + "\",\"campo\":\"modelo\"}", respuesta.body());

        assertTrue(repositorio.activos.isEmpty());
    }

    @Test
    void altaSinSesionDevuelve401YNoGuarda() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = post("/api/admin/vehiculos/alta", formularioAuto(VIN), null);
        assertEquals(401, respuesta.statusCode());
        assertTrue(repositorio.activos.isEmpty());
    }

    @Test
    void altaConGetDevuelve405YSinFormularioDevuelve415() throws Exception {
        iniciar();
        String token = sesion();
        HttpResponse<String> respuesta = get("/api/admin/vehiculos/alta", token);
        assertEquals(405, respuesta.statusCode());
        assertEquals("POST", respuesta.headers().firstValue("Allow").orElse(""));
        respuesta = enviar(solicitud("/api/admin/vehiculos/alta", token)
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString("{}")).build());
        assertEquals(415, respuesta.statusCode());
        assertTrue(repositorio.activos.isEmpty());
    }

    // --- Edición ---

    @Test
    void editarCambiaLosDatosYElEstadoPorVinSinCambiarElVin() throws Exception {
        iniciar();
        String token = sesion();
        assertEquals(201, post("/api/admin/vehiculos/alta", formularioAuto(VIN), token).statusCode());
        Long id = repositorio.porSerie(VIN).getId();

        Map<String, String> cambios = formularioAuto(VIN.toLowerCase());
        cambios.remove("tipo");
        cambios.put("color", "Rojo");
        cambios.put("precio", "26000000");
        cambios.put("estado", "FUERA_DE_EXHIBICION");
        HttpResponse<String> respuesta = post("/api/admin/vehiculos/editar", cambios, token);

        assertEquals(200, respuesta.statusCode(), respuesta.body());
        assertEquals("{\"ok\":true,\"numeroSerie\":\"" + VIN + "\"}", respuesta.body());
        assertEquals(1, repositorio.activos.size());
        Vehiculo editado = repositorio.porSerie(VIN);
        assertEquals(id, editado.getId());
        assertEquals("Rojo", editado.getColor());
        assertEquals(new BigDecimal("26000000"), editado.getPrecio());
        assertEquals(EstadoUnidad.FUERA_DE_EXHIBICION, editado.getEstado());
        String lista = get("/api/admin/vehiculos?tipo=AUTOMOVIL", token).body();
        assertTrue(lista.contains("\"estado\":\"Fuera de exhibición\""), "it stays listed with its state: " + lista);
    }

    @Test
    void editarUnVinInexistenteDevuelve404() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = post("/api/admin/vehiculos/editar", formularioAuto(VIN), sesion());
        assertEquals(404, respuesta.statusCode());
        assertEquals("{\"error\":\"No existe un vehículo con número de serie " + VIN + ".\"}", respuesta.body());
    }

    @Test
    void editarConDatoInvalidoDevuelve400YNoCambiaNada() throws Exception {
        iniciar();
        String token = sesion();
        post("/api/admin/vehiculos/alta", formularioAuto(VIN), token);
        Map<String, String> cambios = formularioAuto(VIN);
        cambios.put("anio", "1800");
        assertEquals(400, post("/api/admin/vehiculos/editar", cambios, token).statusCode());
        assertEquals(2024, repositorio.porSerie(VIN).getAnio());
    }

    // --- Visualizar y opciones ---

    @Test
    void detalleDevuelveElVehiculoPorVinConDescripcionesYCodigosSinElIdInterno() throws Exception {
        iniciar();
        String token = sesion();
        post("/api/admin/vehiculos/alta", formularioAuto(VIN), token);
        HttpResponse<String> respuesta = get("/api/admin/vehiculos/detalle?numeroSerie=" + VIN.toLowerCase(), token);
        assertEquals(200, respuesta.statusCode());
        assertEquals("{\"tipo\":\"AUTOMOVIL\",\"numeroSerie\":\"" + VIN + "\",\"marca\":\"Toyota\","
                + "\"modelo\":\"Corolla\",\"modeloId\":10,\"anio\":2024,\"color\":\"Gris\",\"kilometraje\":0,"
                + "\"precio\":25000000.50,\"condicion\":\"Nueva\",\"condicionCodigo\":\"NUEVA\","
                + "\"estado\":\"Disponible\",\"estadoCodigo\":\"DISPONIBLE\",\"transmision\":\"Automática\","
                + "\"transmisionCodigo\":\"AUTOMATICA\",\"carroceria\":\"Sedán\",\"carroceriaCodigo\":\"SEDAN\","
                + "\"imagen\":null}",
                respuesta.body());
        assertFalse(respuesta.body().contains("\"id\""));
    }

    @Test
    void detalleDeUnVinInexistenteDevuelve404() throws Exception {
        iniciar();
        assertEquals(404, get("/api/admin/vehiculos/detalle?numeroSerie=NOEXISTE", sesion()).statusCode());
    }

    @Test
    void opcionesDevuelveLasMarcasYTodasLasOpcionesDelAuto() throws Exception {
        iniciar();
        String token = sesion();
        String auto = get("/api/admin/vehiculos/opciones?tipo=AUTOMOVIL", token).body();
        assertTrue(auto.startsWith("{\"marcas\":[{\"id\":1,\"nombre\":\"Toyota\"}]"), auto);
        assertTrue(auto.contains("\"estados\":[{\"codigo\":\"DISPONIBLE\",\"descripcion\":\"Disponible\"},"
                + "{\"codigo\":\"RESERVADA\",\"descripcion\":\"Reservada\"},{\"codigo\":\"VENDIDA\",\"descripcion\":\"Vendida\"},"
                + "{\"codigo\":\"FUERA_DE_EXHIBICION\",\"descripcion\":\"Fuera de exhibición\"}]"), auto);
        assertTrue(auto.endsWith(",\"carrocerias\":[{\"codigo\":\"SEDAN\",\"descripcion\":\"Sedán\"},"
                + "{\"codigo\":\"HATCHBACK\",\"descripcion\":\"Hatchback\"},{\"codigo\":\"COUPE\",\"descripcion\":\"Coupé\"}]}"), auto);
        assertEquals(400, get("/api/admin/vehiculos/opciones?tipo=BARCO", token).statusCode());
    }

    @Test
    void opcionesDeCamionetaDevuelveSusMarcasCabinasYTracciones() throws Exception {
        iniciar();
        String camioneta = get("/api/admin/vehiculos/opciones?tipo=CAMIONETA", sesion()).body();
        assertTrue(camioneta.startsWith("{\"marcas\":[{\"id\":2,\"nombre\":\"Ford\"}]"), camioneta);
        assertTrue(camioneta.endsWith(",\"cabinas\":[{\"codigo\":\"SIMPLE\",\"descripcion\":\"Simple\"},"
                + "{\"codigo\":\"DOBLE\",\"descripcion\":\"Doble\"}],\"tracciones\":[{\"codigo\":\"T4X2\","
                + "\"descripcion\":\"4x2\"},{\"codigo\":\"T4X4\",\"descripcion\":\"4x4\"}]}"), camioneta);
        assertFalse(camioneta.contains("carrocerias"), camioneta);
    }

    @Test
    void modelosDevuelveLosModelosDeLaMarcaEnElTipo() throws Exception {
        iniciar();
        HttpResponse<String> respuesta = get("/api/admin/vehiculos/modelos?tipo=AUTOMOVIL&marcaId=1", sesion());
        assertEquals(200, respuesta.statusCode());
        assertEquals("[{\"id\":10,\"nombre\":\"Corolla\"}]", respuesta.body());
    }

    @Test
    void errorDeBaseEnElAltaDevuelve500OkFalse() throws Exception {
        iniciar();
        String token = sesion();
        repositorio.fallar = true;
        HttpResponse<String> respuesta = post("/api/admin/vehiculos/alta", formularioAuto(VIN), token);
        assertEquals(500, respuesta.statusCode());
        assertEquals("{\"ok\":false}", respuesta.body());
    }

    // --- Imagen para la web (S7) ---

    @Test
    void imagenPorNumeroSerieSeGuardaEnImgVehiculosYApareceEnElDetalle() throws Exception {
        iniciarConImagenes();
        String token = sesion();
        post("/api/admin/vehiculos/alta", formularioAuto(VIN), token);
        HttpResponse<String> respuesta = subir("/api/admin/vehiculos/imagen?numeroSerie=" + VIN.toLowerCase(),
                AlmacenImagenesTest.jpeg(), token);
        assertEquals(200, respuesta.statusCode(), respuesta.body());
        Matcher coincidencia = Pattern.compile("\\{\"ok\":true,\"numeroSerie\":\"" + VIN
                + "\",\"imagen\":\"(/img/vehiculos/[0-9a-f-]{36}\\.jpg)\"}").matcher(respuesta.body());
        assertTrue(coincidencia.matches(), respuesta.body());
        String ruta = coincidencia.group(1);
        long id = repositorio.porSerie(VIN).getId();
        assertEquals(ruta, imagenes.rutas.get(id));
        assertTrue(Files.exists(frontendTemporal.resolve(ruta.substring(1))));
        assertTrue(get("/api/admin/vehiculos/detalle?numeroSerie=" + VIN, token).body()
                .endsWith(",\"imagen\":\"" + ruta + "\"}"));
    }

    @Test
    void otraImagenReemplazaLaDeOrdenUnoYConservaElArchivoAnterior() throws Exception {
        iniciarConImagenes();
        String token = sesion();
        post("/api/admin/vehiculos/alta", formularioMoto(MOTO), token);
        subir("/api/admin/vehiculos/imagen?numeroSerie=" + MOTO, AlmacenImagenesTest.png(), token);
        long id = repositorio.porSerie(MOTO).getId();
        String primera = imagenes.rutas.get(id);
        assertEquals(200, subir("/api/admin/vehiculos/imagen?numeroSerie=" + MOTO, AlmacenImagenesTest.webp(), token)
                .statusCode());
        String segunda = imagenes.rutas.get(id);
        assertNotEquals(primera, segunda);
        assertTrue(segunda.endsWith(".webp"), segunda);
        assertEquals(1, imagenes.rutas.size());
        assertTrue(Files.exists(frontendTemporal.resolve(primera.substring(1))), "old images are never deleted");
    }

    @Test
    void imagenDeUnNumeroSerieInexistenteDevuelve404SinGuardarArchivo() throws Exception {
        iniciarConImagenes();
        HttpResponse<String> respuesta = subir("/api/admin/vehiculos/imagen?numeroSerie=NOEXISTE",
                AlmacenImagenesTest.png(), sesion());
        assertEquals(404, respuesta.statusCode());
        assertFalse(Files.exists(frontendTemporal.resolve("img/vehiculos")));
        assertTrue(imagenes.rutas.isEmpty());
    }

    @Test
    void imagenSvgVaciaOGrandeSeRechazaYElVehiculoQuedaSinImagen() throws Exception {
        iniciarConImagenes();
        String token = sesion();
        post("/api/admin/vehiculos/alta", formularioAuto(VIN), token);
        String ruta = "/api/admin/vehiculos/imagen?numeroSerie=" + VIN;
        HttpResponse<String> svg = subir(ruta, "<svg onload=\"alert(1)\"/>".getBytes(StandardCharsets.UTF_8), token);
        assertEquals(415, svg.statusCode());
        assertEquals("{\"error\":\"" + AlmacenImagenes.ERROR_FORMATO + "\",\"campo\":\"imagen\"}", svg.body());
        assertEquals(400, subir(ruta, new byte[0], token).statusCode());
        assertEquals(413, subir(ruta, java.util.Arrays.copyOf(AlmacenImagenesTest.png(),
                AlmacenImagenes.TAMANO_MAXIMO + 1), token).statusCode());
        assertTrue(imagenes.rutas.isEmpty());
        assertTrue(get("/api/admin/vehiculos/detalle?numeroSerie=" + VIN, token).body().endsWith(",\"imagen\":null}"));
    }

    @Test
    void imagenSinSesionDevuelve401YSinConfigurarDevuelve404() throws Exception {
        iniciarConImagenes();
        post("/api/admin/vehiculos/alta", formularioAuto(VIN), sesion());
        HttpResponse<String> sinSesion = subir("/api/admin/vehiculos/imagen?numeroSerie=" + VIN,
                AlmacenImagenesTest.png(), null);
        assertEquals(401, sinSesion.statusCode());
        assertTrue(imagenes.rutas.isEmpty());
        assertEquals(405, get("/api/admin/vehiculos/imagen?numeroSerie=" + VIN, sesion()).statusCode());
        servidor.detener();

        iniciar();
        String token = sesion();
        post("/api/admin/vehiculos/alta", formularioAuto(VIN), token);
        assertEquals(404, subir("/api/admin/vehiculos/imagen?numeroSerie=" + VIN, AlmacenImagenesTest.png(), token)
                .statusCode());
    }

    @Test
    void scriptTieneElCampoImagenParaLaWeb() throws Exception {
        iniciar();
        String script = get("/js/vehiculos-admin.js", null).body();
        assertTrue(script.contains("Imagen para la web"), "optional web image field");
        assertTrue(script.contains("image/png,image/jpeg,image/webp,image/gif,image/bmp,image/avif"), "accepted types");
        assertTrue(script.contains("Api.subirImagenVehiculo"), "uploads through api.js");
    }

    // --- Pages and script ---

    @Test
    void lasTresPaginasTienenElBotonAgregarYLaColumnaAccion() throws Exception {
        iniciar();
        String token = sesion();
        for (String pagina : new String[] {"automoviles", "camionetas", "motocicletas"}) {
            String html = get("/admin/" + pagina, token).body();
            assertTrue(html.contains("<button type=\"button\" id=\"vehiculo-agregar\" class=\"btn btn-success fw-semibold\">"
                    + "+ AGREGAR</button>"), pagina);
            assertTrue(html.contains(">Acción</th>"), pagina);
            assertFalse(html.contains("(solo lectura)"), pagina);
        }
    }

    @Test
    void scriptTieneLosModalesYNoTieneEliminar() throws Exception {
        iniciar();
        String script = get("/js/vehiculos-admin.js", null).body();
        for (String texto : new String[] {"CANCELAR", "ACEPTAR", "Visualizar", "Editar", "bootstrap.Modal"}) {
            assertTrue(script.contains(texto), texto);
        }
        assertTrue(script.contains("boton.setAttribute(\"data-bs-toggle\", \"dropdown\")"),
                "the gear must be a Bootstrap dropdown toggle, or clicking it does nothing");
        assertTrue(script.contains("elemento(\"form\", \"d-flex flex-column flex-grow-1 overflow-hidden\")"),
                "the form keeps the modal's flex column, or ACEPTAR goes out of view after an error");
        assertFalse(script.contains("Eliminar"));
        assertFalse(script.contains("fetch("), "every API call lives in api.js");
        String api = get("/js/api.js", null).body();
        for (String ruta : new String[] {"/api/admin/vehiculos/alta", "/api/admin/vehiculos/editar",
                "/api/admin/vehiculos/detalle", "/api/admin/vehiculos/opciones", "/api/admin/vehiculos/modelos"}) {
            assertTrue(api.contains(ruta), ruta);
        }
    }

    // --- Form data ---

    private static Map<String, String> formularioAuto(String vin) {
        Map<String, String> campos = comunes("AUTOMOVIL", vin, 1, 10);
        campos.put("carroceria", "SEDAN");
        return campos;
    }

    private static Map<String, String> formularioCamioneta(String vin) {
        Map<String, String> campos = comunes("CAMIONETA", vin, 2, 20);
        campos.put("cabina", "DOBLE");
        campos.put("traccion", "T4X4");
        return campos;
    }

    private static Map<String, String> formularioMoto(String cuadro) {
        Map<String, String> campos = comunes("MOTOCICLETA", cuadro, 3, 30);
        campos.put("estilo", "SCOOTER");
        campos.put("cilindrada", "110");
        return campos;
    }

    private static Map<String, String> comunes(String tipo, String serie, int marcaId, int modeloId) {
        Map<String, String> campos = new LinkedHashMap<>();
        campos.put("tipo", tipo);
        campos.put("numeroSerie", serie);
        campos.put("marcaId", String.valueOf(marcaId));
        campos.put("modeloId", String.valueOf(modeloId));
        campos.put("anio", "2024");
        campos.put("color", " Gris ");
        campos.put("condicion", "NUEVA");
        campos.put("kilometraje", "0");
        campos.put("precio", "25000000.50");
        campos.put("estado", "DISPONIBLE");
        campos.put("transmision", "AUTOMATICA");
        return campos;
    }

    // --- Fakes ---

    /** In-memory stock with the same rules as the database: active vehicles, unique serial numbers. */
    private static final class Stock implements RepositorioVehiculos {
        final Map<Long, Vehiculo> activos = new LinkedHashMap<>();
        volatile boolean fallar;
        private long siguienteId = 1;

        Vehiculo porSerie(String serie) {
            return buscarPorNumeroSerie(serie).orElseThrow();
        }

        @Override
        public Vehiculo guardar(Vehiculo vehiculo) {
            if (fallar) {
                throw new PersistenciaException("No se pudo guardar.", new SQLException("caida"));
            }
            if (vehiculo.getId() == null) {
                vehiculo.setId(siguienteId++);
            }
            activos.put(vehiculo.getId(), vehiculo);
            return vehiculo;
        }

        @Override
        public Optional<Vehiculo> buscarPorId(Long id) {
            return Optional.ofNullable(activos.get(id));
        }

        @Override
        public List<Vehiculo> listarTodos() {
            return new ArrayList<>(activos.values());
        }

        @Override
        public boolean eliminar(Long id) {
            return activos.remove(id) != null;
        }

        @Override
        public List<Vehiculo> buscarPorMarca(String texto) {
            return List.of();
        }

        @Override
        public Optional<Vehiculo> buscarPorNumeroSerie(String numeroSerie) {
            return activos.values().stream()
                    .filter(vehiculo -> vehiculo.getNumeroSerie().equalsIgnoreCase(numeroSerie))
                    .findFirst();
        }

        @Override
        public boolean existeNumeroSerie(String numeroSerie, Long excluirId) {
            return activos.values().stream().anyMatch(vehiculo -> !vehiculo.getId().equals(excluirId)
                    && vehiculo.getNumeroSerie().equalsIgnoreCase(numeroSerie));
        }
    }

    /** One brand with one model per type: Toyota Corolla (1/10), Ford Ranger (2/20), Honda Wave (3/30). */
    private static final class Catalogo implements CatalogoVehiculos {
        @Override
        public List<ElementoCatalogo> buscarMarcas(TipoVehiculo tipo, String texto) {
            return switch (tipo) {
                case AUTOMOVIL -> List.of(new ElementoCatalogo(1, "Toyota"));
                case CAMIONETA -> List.of(new ElementoCatalogo(2, "Ford"));
                case MOTOCICLETA -> List.of(new ElementoCatalogo(3, "Honda"));
            };
        }

        @Override
        public List<ElementoCatalogo> listarModelos(int marcaId, TipoVehiculo tipo) {
            if (marcaId == 1 && tipo == TipoVehiculo.AUTOMOVIL) {
                return List.of(new ElementoCatalogo(10, "Corolla"));
            }
            if (marcaId == 2 && tipo == TipoVehiculo.CAMIONETA) {
                return List.of(new ElementoCatalogo(20, "Ranger"));
            }
            if (marcaId == 3 && tipo == TipoVehiculo.MOTOCICLETA) {
                return List.of(new ElementoCatalogo(30, "Wave"));
            }
            return List.of();
        }

        @Override
        public int crearModelo(int marcaId, TipoVehiculo tipo, String nombre) {
            throw new UnsupportedOperationException();
        }
    }

    /** In-memory imagen_unidad: one orden 1 path per unit id. */
    private static final class Imagenes implements RepositorioImagenesUnidad {
        final Map<Long, String> rutas = new ConcurrentHashMap<>();

        @Override
        public Optional<String> buscarImagenWeb(long unidadId) {
            return Optional.ofNullable(rutas.get(unidadId));
        }

        @Override
        public void guardarImagenWeb(long unidadId, String ruta) {
            rutas.put(unidadId, ruta);
        }
    }

    // --- Helpers ---

    private void iniciarConImagenes() throws Exception {
        ServicioAutenticacion servicio = servicio();
        servidor = new ServidorWeb(0, frontendTemporal, servicio,
                () -> new ResumenPanel(0, 0, 0, 0, 0, 0), null, stock);
        servidor.configurarImagenesVehiculos(imagenes);
        servidor.agregarFiltroAdmin(new FiltroSesion(servicio));
        servidor.iniciar();
    }

    private HttpResponse<String> subir(String ruta, byte[] datos, String token) throws Exception {
        return enviar(solicitud(ruta, token).header("Content-Type", "image/png")
                .POST(HttpRequest.BodyPublishers.ofByteArray(datos)).build());
    }

    private void iniciar() throws Exception {
        ServicioAutenticacion servicio = servicio();
        servidor = new ServidorWeb(0, ServidorWeb.FRONTEND_POR_DEFECTO, servicio,
                () -> new ResumenPanel(0, 0, 0, 0, 0, 0), null, stock);
        servidor.agregarFiltroAdmin(new FiltroSesion(servicio));
        servidor.iniciar();
    }

    private static ServicioAutenticacion servicio() {
        CredencialEmpleado admin = new CredencialEmpleado(1, "admin", HASH);
        RepositorioCredenciales credenciales =
                usuario -> "admin".equals(usuario) ? Optional.of(admin) : Optional.empty();
        return new ServicioAutenticacion(credenciales, new AlmacenSesiones(Clock.systemUTC()));
    }

    private String sesion() throws Exception {
        HttpResponse<String> respuesta = enviar(solicitud("/api/admin/login", null)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("usuario=admin&contrasena=" + CLAVE))
                .build());
        Matcher coincidencia = COOKIE_SESION.matcher(respuesta.headers().firstValue("Set-Cookie").orElse(""));
        assertTrue(coincidencia.matches(), "no session cookie");
        return coincidencia.group(1);
    }

    private HttpResponse<String> get(String ruta, String token) throws Exception {
        return enviar(solicitud(ruta, token).GET().build());
    }

    private HttpResponse<String> post(String ruta, Map<String, String> campos, String token) throws Exception {
        String cuerpo = campos.entrySet().stream()
                .map(campo -> URLEncoder.encode(campo.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(campo.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        return enviar(solicitud(ruta, token)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo))
                .build());
    }

    private HttpRequest.Builder solicitud(String ruta, String token) {
        HttpRequest.Builder constructor = HttpRequest.newBuilder(
                URI.create("http://localhost:" + servidor.obtenerPuerto() + ruta));
        if (token != null) {
            constructor.header("Cookie", "ADA_SESION=" + token);
        }
        return constructor;
    }

    private HttpResponse<String> enviar(HttpRequest solicitud) throws Exception {
        return cliente.send(solicitud, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
}
