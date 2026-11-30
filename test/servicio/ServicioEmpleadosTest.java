package servicio;

import empleados.Empleado;
import empleados.FuncionEmpleado;
import empleados.RepositorioEmpleados;
import exception.EmpleadoNoEncontradoException;

import web.HashContrasena;
import exception.DatoInvalidoException;
import exception.ExcepcionNegocio;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rules of the employees managed from the /admin, over an in-memory employee table. */
class ServicioEmpleadosTest {

    private final EnMemoria repositorio = new EnMemoria();
    private final ServicioEmpleados servicio = new ServicioEmpleados(repositorio);

    @Test
    void altaDeVendedorLoGuardaHabilitadoSinCredenciales() throws Exception {
        Empleado empleado = servicio.registrar(" V-001 ", " Ana ", " Pérez ", FuncionEmpleado.VENTA,
                "ana", "clave-larga".toCharArray(), "clave-larga".toCharArray());
        assertEquals(new Empleado("V-001", "Ana", "Pérez", FuncionEmpleado.VENTA, null, false), empleado);
        assertEquals(empleado, repositorio.filas.get("V-001"));
        assertNull(repositorio.hashes.get("V-001"), "a seller has no password");
    }

    @Test
    void altaDeAdministradorGuardaElUsuarioYElHashDeLaContrasena() throws Exception {
        servicio.registrar("A-1", "Luis", "Gómez", FuncionEmpleado.ADMINISTRATIVA, " lgomez ",
                "clave-larga".toCharArray(), "clave-larga".toCharArray());
        assertEquals("lgomez", repositorio.filas.get("A-1").nombreUsuario());
        assertTrue(HashContrasena.verificar("clave-larga".toCharArray(), repositorio.hashes.get("A-1")));
    }

    @Test
    void administradorSinUsuarioOConContrasenaCortaODistintaEsRechazado() {
        assertCampo("nombreUsuario", () -> servicio.registrar("A-1", "Luis", "Gómez",
                FuncionEmpleado.ADMINISTRATIVA, " ", "clave-larga".toCharArray(), "clave-larga".toCharArray()));
        assertCampo("nombreUsuario", () -> servicio.registrar("A-1", "Luis", "Gómez",
                FuncionEmpleado.ADMINISTRATIVA, "l gomez", "clave-larga".toCharArray(), "clave-larga".toCharArray()));
        assertCampo("contrasena", () -> servicio.registrar("A-1", "Luis", "Gómez",
                FuncionEmpleado.ADMINISTRATIVA, "lgomez", new char[0], new char[0]));
        assertCampo("contrasena", () -> servicio.registrar("A-1", "Luis", "Gómez",
                FuncionEmpleado.ADMINISTRATIVA, "lgomez", "corta".toCharArray(), "corta".toCharArray()));
        assertCampo("confirmacion", () -> servicio.registrar("A-1", "Luis", "Gómez",
                FuncionEmpleado.ADMINISTRATIVA, "lgomez", "clave-larga".toCharArray(), "clave-larg0".toCharArray()));
        assertTrue(repositorio.filas.isEmpty());
    }

    @Test
    void legajoVacioConEspaciosORepetidoEsRechazado() throws Exception {
        assertCampo("legajo", () -> vendedor(" "));
        assertCampo("legajo", () -> vendedor("V 1"));
        assertCampo("legajo", () -> vendedor("123456789012345678901"));
        vendedor("V-1");
        DatoInvalidoException repetido = assertThrows(DatoInvalidoException.class, () -> vendedor("V-1"));
        assertEquals("legajo", repetido.getCampo());
        assertEquals("Ya existe un empleado con ese legajo.", repetido.getMessage());
    }

    @Test
    void nombreApellidoYFuncionSonObligatorios() {
        assertCampo("nombre", () -> servicio.registrar("V-1", " ", "Pérez", FuncionEmpleado.VENTA, null, null, null));
        assertCampo("apellido", () -> servicio.registrar("V-1", "Ana", "", FuncionEmpleado.VENTA, null, null, null));
        assertCampo("funcion", () -> servicio.registrar("V-1", "Ana", "Pérez", null, null, null, null));
    }

    @Test
    void lasContrasenasSeBorranDeLaMemoriaAunqueHayaError() {
        char[] contrasena = "clave-larga".toCharArray();
        char[] confirmacion = "otra-clave".toCharArray();
        assertThrows(DatoInvalidoException.class, () -> servicio.registrar("A-1", "Luis", "Gómez",
                FuncionEmpleado.ADMINISTRATIVA, "lgomez", contrasena, confirmacion));
        assertArrayEquals(new char[contrasena.length], contrasena);
        assertArrayEquals(new char[confirmacion.length], confirmacion);
    }

    @Test
    void editarDeshabilitaYHabilitaConLaBajaLogicaSinCambiarElLegajo() throws Exception {
        vendedor("V-1");
        Empleado deshabilitado = servicio.modificar("V-1", "Ana María", "Pérez", FuncionEmpleado.VENTA, null,
                false, null, null, "admin");
        assertTrue(deshabilitado.baja());
        assertEquals(new Empleado("V-1", "Ana María", "Pérez", FuncionEmpleado.VENTA, null, true),
                repositorio.filas.get("V-1"));
        servicio.modificar("V-1", "Ana María", "Pérez", FuncionEmpleado.VENTA, null, true, null, null, "admin");
        assertFalse(repositorio.filas.get("V-1").baja());
        assertEquals(1, repositorio.filas.size(), "the employee is never deleted nor duplicated");
    }

    @Test
    void editarUnLegajoInexistenteDevuelveNoEncontrado() {
        EmpleadoNoEncontradoException error = assertThrows(EmpleadoNoEncontradoException.class,
                () -> servicio.modificar("X-9", "Ana", "Pérez", FuncionEmpleado.VENTA, null, true, null, null, "admin"));
        assertEquals("No existe un empleado con legajo X-9.", error.getMessage());
    }

    @Test
    void administradorEditadoConContrasenaVaciaConservaLaActual() throws Exception {
        servicio.registrar("A-1", "Luis", "Gómez", FuncionEmpleado.ADMINISTRATIVA, "lgomez",
                "clave-larga".toCharArray(), "clave-larga".toCharArray());
        String hashAnterior = repositorio.hashes.get("A-1");
        servicio.modificar("A-1", "Luis", "Gómez", FuncionEmpleado.ADMINISTRATIVA, "lgomez", true,
                new char[0], new char[0], "admin");
        assertEquals(hashAnterior, repositorio.hashes.get("A-1"));
        servicio.modificar("A-1", "Luis", "Gómez", FuncionEmpleado.ADMINISTRATIVA, "lgomez", true,
                "nueva-clave-1".toCharArray(), "nueva-clave-1".toCharArray(), "admin");
        assertTrue(HashContrasena.verificar("nueva-clave-1".toCharArray(), repositorio.hashes.get("A-1")));
    }

    @Test
    void vendedorQuePasaAAdministradorNecesitaUsuarioYContrasena() throws Exception {
        vendedor("V-1");
        assertCampo("contrasena", () -> servicio.modificar("V-1", "Ana", "Pérez", FuncionEmpleado.ADMINISTRATIVA,
                "aperez", true, new char[0], new char[0], "admin"));
        assertEquals(FuncionEmpleado.VENTA, repositorio.filas.get("V-1").funcion());
        servicio.modificar("V-1", "Ana", "Pérez", FuncionEmpleado.ADMINISTRATIVA, "aperez", true,
                "clave-larga".toCharArray(), "clave-larga".toCharArray(), "admin");
        assertEquals(FuncionEmpleado.ADMINISTRATIVA, repositorio.filas.get("V-1").funcion());
        assertEquals("aperez", repositorio.filas.get("V-1").nombreUsuario());
    }

    @Test
    void administradorQuePasaAVendedorPierdeSusCredenciales() throws Exception {
        servicio.registrar("A-1", "Luis", "Gómez", FuncionEmpleado.ADMINISTRATIVA, "lgomez",
                "clave-larga".toCharArray(), "clave-larga".toCharArray());
        servicio.modificar("A-1", "Luis", "Gómez", FuncionEmpleado.VENTA, "lgomez", true, null, null, "admin");
        assertNull(repositorio.filas.get("A-1").nombreUsuario());
        assertNull(repositorio.hashes.get("A-1"));
    }

    @Test
    void elAdministradorConectadoNoPuedeDeshabilitarseNiCambiarSuFuncion() throws Exception {
        servicio.registrar("A-1", "Luis", "Gómez", FuncionEmpleado.ADMINISTRATIVA, "lgomez",
                "clave-larga".toCharArray(), "clave-larga".toCharArray());
        DatoInvalidoException baja = assertThrows(DatoInvalidoException.class, () -> servicio.modificar("A-1",
                "Luis", "Gómez", FuncionEmpleado.ADMINISTRATIVA, "lgomez", false, null, null, "lgomez"));
        assertEquals(ServicioEmpleados.ERROR_PROPIA_BAJA, baja.getMessage());
        DatoInvalidoException funcion = assertThrows(DatoInvalidoException.class, () -> servicio.modificar("A-1",
                "Luis", "Gómez", FuncionEmpleado.VENTA, null, true, null, null, "lgomez"));
        assertEquals(ServicioEmpleados.ERROR_PROPIA_FUNCION, funcion.getMessage());
        assertFalse(repositorio.filas.get("A-1").baja());
        // Another administrator can do it.
        servicio.modificar("A-1", "Luis", "Gómez", FuncionEmpleado.ADMINISTRATIVA, "lgomez", false, null, null, "otro");
        assertTrue(repositorio.filas.get("A-1").baja());
    }

    @Test
    void elAdministradorConectadoNoPuedeRenombrarseParaDespuesDeshabilitarse() throws Exception {
        servicio.registrar("L1", "Luis", "Gómez", FuncionEmpleado.ADMINISTRATIVA, "admin",
                "clave-larga".toCharArray(), "clave-larga".toCharArray());
        DatoInvalidoException renombre = assertThrows(DatoInvalidoException.class, () -> servicio.modificar("L1",
                "Luis", "Gómez", FuncionEmpleado.ADMINISTRATIVA, "admin2", true, new char[0], new char[0], "admin"));
        assertEquals("nombreUsuario", renombre.getCampo());
        assertEquals(ServicioEmpleados.ERROR_PROPIO_USUARIO, renombre.getMessage());
        // The second step of the bypass still finds them by their unchanged user name.
        assertCampo("habilitado", () -> servicio.modificar("L1", "Luis", "Gómez", FuncionEmpleado.ADMINISTRATIVA,
                "admin2", false, new char[0], new char[0], "admin"));
        assertCampo("funcion", () -> servicio.modificar("L1", "Luis", "Gómez", FuncionEmpleado.VENTA, null, true,
                null, null, "admin"));
        Empleado guardado = repositorio.filas.get("L1");
        assertEquals("admin", guardado.nombreUsuario());
        assertFalse(guardado.baja());
        assertEquals(FuncionEmpleado.ADMINISTRATIVA, guardado.funcion());
        // Editing their own name with the same user name (spaces around it) still works.
        servicio.modificar("L1", "Luis Alberto", "Gómez", FuncionEmpleado.ADMINISTRATIVA, " admin ", true,
                new char[0], new char[0], "admin");
        assertEquals("Luis Alberto", repositorio.filas.get("L1").nombre());
    }

    @Test
    void listarFiltraPorFuncion() throws Exception {
        vendedor("V-1");
        servicio.registrar("A-1", "Luis", "Gómez", FuncionEmpleado.ADMINISTRATIVA, "lgomez",
                "clave-larga".toCharArray(), "clave-larga".toCharArray());
        assertEquals(List.of("V-1"), legajos(servicio.listar(FuncionEmpleado.VENTA)));
        assertEquals(List.of("A-1"), legajos(servicio.listar(FuncionEmpleado.ADMINISTRATIVA)));
        assertEquals(2, servicio.listar(null).size());
    }

    // --- Helpers ---

    private Empleado vendedor(String legajo) throws DatoInvalidoException {
        return servicio.registrar(legajo, "Ana", "Pérez", FuncionEmpleado.VENTA, null, null, null);
    }

    private static List<String> legajos(List<Empleado> empleados) {
        return empleados.stream().map(Empleado::legajo).toList();
    }

    @FunctionalInterface
    private interface Accion {
        void ejecutar() throws ExcepcionNegocio;
    }

    private static void assertCampo(String campo, Accion accion) {
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class, accion::ejecutar);
        assertEquals(campo, error.getCampo(), error.getMessage());
    }

    /** The empleado table in memory, with its unique legajo and user name and the credential rules. */
    private static final class EnMemoria implements RepositorioEmpleados {
        final Map<String, Empleado> filas = new LinkedHashMap<>();
        final Map<String, String> hashes = new LinkedHashMap<>();

        @Override
        public List<Empleado> listar(FuncionEmpleado funcion) {
            List<Empleado> lista = new ArrayList<>();
            for (Empleado empleado : filas.values()) {
                if (funcion == null || empleado.funcion() == funcion) {
                    lista.add(empleado);
                }
            }
            lista.sort(Comparator.comparing(Empleado::apellido).thenComparing(Empleado::legajo));
            return lista;
        }

        @Override
        public Optional<Empleado> buscarPorLegajo(String legajo) {
            return Optional.ofNullable(filas.get(legajo));
        }

        @Override
        public void insertar(Empleado empleado, String hashContrasena) throws DatoInvalidoException {
            if (filas.containsKey(empleado.legajo())) {
                throw new DatoInvalidoException("legajo", ServicioEmpleados.ERROR_LEGAJO_REPETIDO);
            }
            usuarioLibre(empleado);
            filas.put(empleado.legajo(), empleado);
            hashes.put(empleado.legajo(), hashContrasena);
        }

        @Override
        public boolean actualizar(Empleado empleado, String hashContrasena) throws DatoInvalidoException {
            if (!filas.containsKey(empleado.legajo())) {
                return false;
            }
            usuarioLibre(empleado);
            filas.put(empleado.legajo(), empleado);
            if (empleado.funcion() == FuncionEmpleado.VENTA) {
                hashes.put(empleado.legajo(), null);
            } else if (hashContrasena != null) {
                hashes.put(empleado.legajo(), hashContrasena);
            }
            return true;
        }

        private void usuarioLibre(Empleado empleado) throws DatoInvalidoException {
            for (Empleado otro : filas.values()) {
                if (!otro.legajo().equals(empleado.legajo()) && empleado.nombreUsuario() != null
                        && empleado.nombreUsuario().equals(otro.nombreUsuario())) {
                    throw new DatoInvalidoException("nombreUsuario", ServicioEmpleados.ERROR_USUARIO_REPETIDO);
                }
            }
        }
    }
}
