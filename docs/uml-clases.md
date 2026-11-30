# Diagrama de clases UML — ADA Concesionaria Multimarcas

Diagrama de clases del sistema (Trabajo Final Integrador, eje 13). Refleja el código de `src/` tal
como está (una carpeta por paquete) y se verificó contra las clases compiladas (`javap -p`).

> **Ver como dibujo (sin leer Mermaid):** abrí las imágenes de [`docs/uml/`](uml/):
>
> | Diagrama | SVG (nítido, ampliable) | PNG | PDF |
> |---|---|---|---|
> | 1. Dominio (`modelo`) | [01-dominio.svg](uml/01-dominio.svg) | [01-dominio.png](uml/01-dominio.png) | |
> | 2. Excepciones (`exception`) | [02-excepciones.svg](uml/02-excepciones.svg) | [02-excepciones.png](uml/02-excepciones.png) | |
> | 3. Capas: consola → servicio → persistencia | [03-capas.svg](uml/03-capas.svg) | [03-capas.png](uml/03-capas.png) | |
> | 4. Arquitectura completa (`main`, `web`, `empleados`, `catalogo`) | [04-arquitectura.svg](uml/04-arquitectura.svg) | [04-arquitectura.png](uml/04-arquitectura.png) | |
> | **Los cuatro juntos, para imprimir o entregar** | | | [**uml-clases.pdf**](uml/uml-clases.pdf) |

Es un **diagrama UML de clases** (clases, atributos, métodos, herencia, interfaces y relaciones
entre objetos), que es lo que pide el eje 13 de la consigna. No es un DER: las tablas de la base
de datos están definidas en `db/init/`.

Para que se lea bien está dividido en cuatro diagramas consistentes entre sí:

1. **Dominio**: la clase abstracta `Vehiculo`, sus subclases, las interfaces y los enums.
2. **Excepciones**: las excepciones propias del negocio, la de persistencia y la de imágenes.
3. **Capas**: consola (presentación) → servicio (negocio) → persistencia → PostgreSQL, con todos
   sus miembros.
4. **Arquitectura completa**: el punto de entrada `main.Main` y los paquetes de la web (`web`),
   empleados (`empleados`) y catálogo público (`catalogo`). Muestra solo nombres de clase y
   relaciones, porque sus miembros no son el núcleo POO del TFI (su detalle está en el JavaDoc,
   `docs/javadoc/index.html`).

Notación (Mermaid / UML): `+` público, `-` privado, `#` protegido, `~` de paquete; `*` método
abstracto; `$` miembro estático. Flechas: `<|--` herencia, `<|..` realización (implementa una
interfaz), `-->` asociación (atributo), `..>` dependencia (usa, crea o lanza).

## 1. Dominio (`modelo`)

```mermaid
classDiagram
    direction TB

    class Serializable {
        <<interface>>
    }
    class Comercializable {
        <<interface>>
        +getPrecio() BigDecimal
        +estaALaVenta() boolean
    }
    class Descriptible {
        <<interface>>
        +getDescripcion() String
    }

    class Vehiculo {
        <<abstract>>
        -Pattern VIN$
        +BigDecimal PRECIO_MAXIMO$
        -Long id
        -String numeroSerie
        -Integer modeloId
        -String marca
        -String modelo
        -Integer anio
        -String color
        -Integer kilometraje
        -BigDecimal precio
        -Condicion condicion
        -EstadoUnidad estado
        -Transmision transmision
        +Vehiculo()
        +getTipo() TipoVehiculo*
        +getDetalleTipo() String*
        +validar() void
        #validarDatosPropios() void*
        +validarNumeroSerie(String numeroSerie) void
        #validarFormatoNumeroSerie(String numeroSerie) void
        +validarAnio(Integer anio)$ void
        +validarColor(String color)$ void
        +validarKilometraje(Condicion condicion, Integer kilometraje)$ void
        +validarPrecio(BigDecimal precio)$ void
        -exigirNumeroSerie(String numeroSerie)$ void
        #validarVin(String numeroSerie)$ void
        #estaVacio(String texto)$ boolean
        #describir(Descriptible valor)$ String
        +estaALaVenta() boolean
        +getPrecio() BigDecimal
        +getId() Long
        +setId(Long id) void
        +getNumeroSerie() String
        +setNumeroSerie(String numeroSerie) void
        +equals(Object otro) boolean
        +hashCode() int
        +toString() String
    }

    class Automovil {
        -TipoCarroceria carroceria
        +Automovil()
        +getTipo() TipoVehiculo
        +getDetalleTipo() String
        #validarFormatoNumeroSerie(String numeroSerie) void
        #validarDatosPropios() void
        +getCarroceria() TipoCarroceria
        +setCarroceria(TipoCarroceria carroceria) void
    }
    class Camioneta {
        -TipoCabina cabina
        -Traccion traccion
        +Camioneta()
        +getTipo() TipoVehiculo
        +getDetalleTipo() String
        #validarFormatoNumeroSerie(String numeroSerie) void
        #validarDatosPropios() void
        +getCabina() TipoCabina
        +setCabina(TipoCabina cabina) void
        +getTraccion() Traccion
        +setTraccion(Traccion traccion) void
    }
    class Motocicleta {
        -EstiloMotocicleta estilo
        -Integer cilindrada
        +Motocicleta()
        +getTipo() TipoVehiculo
        +getDetalleTipo() String
        #validarDatosPropios() void
        +validarCilindrada(Integer cilindrada)$ void
        +getEstilo() EstiloMotocicleta
        +setEstilo(EstiloMotocicleta estilo) void
        +getCilindrada() Integer
        +setCilindrada(Integer cilindrada) void
    }

    class TipoVehiculo {
        <<enumeration>>
        AUTOMOVIL
        CAMIONETA
        MOTOCICLETA
        -int id
        -String descripcion
        +getId() int
        +getDescripcion() String
        +desdeId(int id)$ TipoVehiculo
    }
    class Condicion {
        <<enumeration>>
        NUEVA
        USADA
        -String descripcion
        +getDescripcion() String
    }
    class EstadoUnidad {
        <<enumeration>>
        DISPONIBLE
        RESERVADA
        VENDIDA
        FUERA_DE_EXHIBICION
        -String descripcion
        +getDescripcion() String
    }
    class Transmision {
        <<enumeration>>
        AUTOMATICA
        MECANICA
        -String descripcion
        +getDescripcion() String
    }
    class TipoCarroceria {
        <<enumeration>>
        SEDAN
        HATCHBACK
        COUPE
        -String descripcion
        +getDescripcion() String
    }
    class TipoCabina {
        <<enumeration>>
        SIMPLE
        DOBLE
        -String descripcion
        +getDescripcion() String
    }
    class Traccion {
        <<enumeration>>
        T4X2
        T4X4
        -String valorBase
        +getValorBase() String
        +getDescripcion() String
        +desdeValorBase(String valor)$ Traccion
    }
    class EstiloMotocicleta {
        <<enumeration>>
        CALLE
        DEPORTIVA
        SCOOTER
        -String descripcion
        +getDescripcion() String
    }

    Comercializable <|.. Vehiculo
    Serializable <|.. Vehiculo
    Vehiculo <|-- Automovil
    Vehiculo <|-- Camioneta
    Vehiculo <|-- Motocicleta

    Vehiculo --> "1" Condicion : condicion
    Vehiculo --> "1" EstadoUnidad : estado
    Vehiculo --> "1" Transmision : transmision
    Vehiculo ..> TipoVehiculo : getTipo()
    Vehiculo ..> Descriptible : describir()
    Automovil --> "1" TipoCarroceria : carroceria
    Camioneta --> "1" TipoCabina : cabina
    Camioneta --> "1" Traccion : traccion
    Motocicleta --> "1" EstiloMotocicleta : estilo

    Descriptible <|.. TipoVehiculo
    Descriptible <|.. Condicion
    Descriptible <|.. EstadoUnidad
    Descriptible <|.. Transmision
    Descriptible <|.. TipoCarroceria
    Descriptible <|.. TipoCabina
    Descriptible <|.. Traccion
    Descriptible <|.. EstiloMotocicleta
```

Notas del diagrama de dominio:

- `Vehiculo` es un JavaBean: todos sus atributos son privados y cada uno tiene su getter y su
  setter (en el diagrama se muestran solo algunos para que se lea). Las subclases tienen
  constructor público sin argumentos.
- `validar()` es `final` y sigue el patrón *Template Method*: revisa los datos comunes (número de
  serie, modelo, año, color, condición y kilometraje según RN17, precio, estado, transmisión) y al
  final llama al método abstracto `validarDatosPropios()`, que cada subclase sobreescribe.
- `validarNumeroSerie()` es `final` y llama a `validarFormatoNumeroSerie()`: `Automovil` y
  `Camioneta` lo sobreescriben para exigir el VIN de 17 caracteres con `validarVin()` (D12); la
  `Motocicleta` usa número de cuadro y conserva la versión de `Vehiculo`.
- `validarAnio()`, `validarColor()`, `validarKilometraje()`, `validarPrecio()` y
  `Motocicleta.validarCilindrada()` son estáticos y públicos: el menú de consola los usa para
  validar cada dato apenas se escribe.
- `getTipo()` y `getDetalleTipo()` son abstractos y polimórficos: `toString()` de `Vehiculo` los
  llama sin saber de qué subclase se trata.
- `equals()` compara clase y número de serie; `hashCode()` usa los mismos datos.
- Todos los enums implementan `Descriptible` (tienen `getDescripcion()`, con el texto que se
  muestra al usuario, por ejemplo `SEDAN` → "Sedán").

## 2. Excepciones (`exception`)

```mermaid
classDiagram
    direction TB

    class Exception
    class RuntimeException
    class ExcepcionNegocio {
        +ExcepcionNegocio(String mensaje)
    }
    class DatoInvalidoException {
        -String campo
        +DatoInvalidoException(String campo, String mensaje)
        +getCampo() String
    }
    class VehiculoNoEncontradoException {
        -Long id
        -String numeroSerie
        +VehiculoNoEncontradoException(Long id)
        +VehiculoNoEncontradoException(String numeroSerie)
        +getId() Long
        +getNumeroSerie() String
    }
    class VehiculoDuplicadoException {
        -String numeroSerie
        +VehiculoDuplicadoException(String numeroSerie)
        +getNumeroSerie() String
    }
    class EmpleadoNoEncontradoException {
        +EmpleadoNoEncontradoException(String legajo)
    }
    class ImagenInvalidaException {
        <<final>>
        -int codigo
        +ImagenInvalidaException(int codigo, String mensaje)
        +getCodigo() int
    }
    class PersistenciaException {
        +PersistenciaException(String mensaje, Throwable causa)
    }

    Exception <|-- ExcepcionNegocio
    Exception <|-- RuntimeException
    Exception <|-- ImagenInvalidaException
    ExcepcionNegocio <|-- DatoInvalidoException
    ExcepcionNegocio <|-- VehiculoNoEncontradoException
    ExcepcionNegocio <|-- VehiculoDuplicadoException
    ExcepcionNegocio <|-- EmpleadoNoEncontradoException
    RuntimeException <|-- PersistenciaException
```

- `ExcepcionNegocio` y sus subclases son **comprobadas** (*checked*): las lanzan
  `Vehiculo.validar()`, `ServicioStock` y `ServicioEmpleados` (`EmpleadoNoEncontradoException`
  cuando no existe un legajo). El menú de consola las captura y muestra su mensaje con el prefijo
  `⚠ ` (en cmd se ve como `! `, ver `SalidaSinTildes`).
- `ImagenInvalidaException` es **comprobada** pero no es de negocio: la lanza
  `web.AlmacenImagenes` cuando una imagen subida está vacía, es muy grande o no es una imagen
  válida; `codigo` es el estado HTTP que responde la web (400 o 413).
- `PersistenciaException` es **no comprobada** (*unchecked*): los repositorios JDBC envuelven la
  `SQLException` estándar en ella; el menú la muestra como `⚠ Error de base de datos: ...` y sigue
  funcionando.

## 3. Capas: consola → servicio → persistencia

```mermaid
classDiagram
    direction TB

    class AppConsola {
        <<final>>
        -AppConsola()
        +main(String[] args)$ void
    }
    class PrintStream
    class SalidaSinTildes {
        -Pattern MARCAS$
        +SalidaSinTildes(OutputStream destino)
        +quitarTildes(String texto)$ String
        +print(String texto) void
        +print(Object objeto) void
        +print(char caracter) void
        +print(char[] caracteres) void
    }
    class MenuConsola {
        -int MAXIMO_LISTADO$
        -int OPCION_MAXIMA$
        -String AVISO$
        -ServicioStock servicio
        -Scanner entrada
        -PrintStream salida
        +MenuConsola(ServicioStock servicio, InputStream entrada, PrintStream salida)
        +ejecutar() void
        -leerOpcionMenu() int
        -ejecutarOpcion(int opcion) void
        -listarStock() void
        -altaVehiculo() void
        -buscarPorMarca() void
        -modificarVehiculo() void
        -bajaVehiculo() void
        -resumenPorTipo() void
        -crearVehiculo(TipoVehiculo tipo)$ Vehiculo
        -cargarDatosPropios(Vehiculo vehiculo) void
        -elegirMarca(TipoVehiculo tipo) ElementoCatalogo
        -elegirModelo(ElementoCatalogo marca, TipoVehiculo tipo) ElementoCatalogo
        -cargarModeloNuevo(ElementoCatalogo marca, TipoVehiculo tipo) ElementoCatalogo
        -elegirDeLista(String titulo, List~ElementoCatalogo~ elementos, String opcionCero, String opcionFinal) int
        -elegir(String titulo, Class~E~ tipo, E actual) E
        -leerEnRango(int minimo, int maximo) int
        -leerDato(String pregunta, T actual, Conversor~T~ conversor, Regla~T~ regla) T
        -leerVehiculoPorNumeroSerie() Vehiculo
        -leerTexto(String pregunta) String
        -leerLinea(String pregunta) String
        -aEntero(String texto)$ Integer
        -aEnteroNoNegativo(String texto)$ Integer
        -aImporte(String texto)$ BigDecimal
        -imprimirVehiculos(List~Vehiculo~ vehiculos, String mensajeVacio) void
        -mostrar(BigDecimal importe)$ String
    }
    class Conversor~T~ {
        <<interface>>
        +convertir(String texto) T
    }
    class Regla~T~ {
        <<interface>>
        +validar(T valor) void
    }
    class FormatoInvalido {
        <<final>>
        ~FormatoInvalido(String mensaje)
    }

    class ServicioStock {
        -RepositorioVehiculos repositorio
        -CatalogoVehiculos catalogo
        +ServicioStock(RepositorioVehiculos repositorio, CatalogoVehiculos catalogo)
        +listarStock() List~Vehiculo~
        +listarPorTipo(TipoVehiculo tipo) List~Vehiculo~
        +buscarPorId(Long id) Vehiculo
        +buscarPorNumeroSerie(String numeroSerie) Vehiculo
        +buscarPorMarca(String texto) List~Vehiculo~
        +registrar(Vehiculo vehiculo) Vehiculo
        +modificar(Vehiculo vehiculo) Vehiculo
        +verificarNumeroSerieDisponible(String numeroSerie, Long excluirId) void
        +darDeBaja(Long id) void
        +contarPorTipo() Map~TipoVehiculo, Long~
        +contarPorCondicion() Map~Condicion, Long~
        +contarPorEstado() Map~EstadoUnidad, Long~
        +buscarMarcas(TipoVehiculo tipo, String texto) List~ElementoCatalogo~
        +listarModelos(int marcaId, TipoVehiculo tipo) List~ElementoCatalogo~
        +crearModelo(int marcaId, TipoVehiculo tipo, String nombre) int
        -normalizar(Vehiculo vehiculo)$ void
    }

    class RepositorioGenerico~T, ID~ {
        <<interface>>
        +guardar(T entidad) T
        +buscarPorId(ID id) Optional~T~
        +listarTodos() List~T~
        +eliminar(ID id) boolean
    }
    class RepositorioVehiculos {
        <<interface>>
        +buscarPorMarca(String texto) List~Vehiculo~
        +buscarPorNumeroSerie(String numeroSerie) Optional~Vehiculo~
        +existeNumeroSerie(String numeroSerie, Long excluirId) boolean
    }
    class RepositorioVehiculosJdbc {
        <<final>>
        -FuenteConexiones fuente
        +RepositorioVehiculosJdbc(FuenteConexiones fuente)
        +RepositorioVehiculosJdbc()
        +guardar(Vehiculo vehiculo) Vehiculo
        +buscarPorId(Long id) Optional~Vehiculo~
        +listarTodos() List~Vehiculo~
        +buscarPorMarca(String texto) List~Vehiculo~
        +buscarPorNumeroSerie(String numeroSerie) Optional~Vehiculo~
        +eliminar(Long id) boolean
        +existeNumeroSerie(String numeroSerie, Long excluirId) boolean
        -insertar(Connection conexion, Vehiculo vehiculo)$ void
        -actualizar(Connection conexion, Vehiculo vehiculo)$ void
        -escribirSubtipo(Connection conexion, Vehiculo vehiculo, boolean nuevo)$ void
        -mapear(ResultSet fila)$ Vehiculo
        ~enumONulo(Class~E~ tipo, String valor)$ E
    }
    class CatalogoVehiculos {
        <<interface>>
        +buscarMarcas(TipoVehiculo tipo, String texto) List~ElementoCatalogo~
        +listarModelos(int marcaId, TipoVehiculo tipo) List~ElementoCatalogo~
        +crearModelo(int marcaId, TipoVehiculo tipo, String nombre) int
    }
    class CatalogoVehiculosJdbc {
        <<final>>
        -FuenteConexiones fuente
        +CatalogoVehiculosJdbc(FuenteConexiones fuente)
        +CatalogoVehiculosJdbc()
        +buscarMarcas(TipoVehiculo tipo, String texto) List~ElementoCatalogo~
        +listarModelos(int marcaId, TipoVehiculo tipo) List~ElementoCatalogo~
        +crearModelo(int marcaId, TipoVehiculo tipo, String nombre) int
        ~escaparLike(String texto)$ String
    }
    class RepositorioImagenesUnidad {
        <<interface>>
        +buscarImagenWeb(long unidadId) Optional~String~
        +guardarImagenWeb(long unidadId, String ruta) void
    }
    class RepositorioImagenesUnidadJdbc {
        <<final>>
        -FuenteConexiones fuente
        +RepositorioImagenesUnidadJdbc(FuenteConexiones fuente)
        +RepositorioImagenesUnidadJdbc()
        +buscarImagenWeb(long unidadId) Optional~String~
        +guardarImagenWeb(long unidadId, String ruta) void
    }
    class ElementoCatalogo {
        <<final>>
        -int id
        -String nombre
        +ElementoCatalogo(int id, String nombre)
        +getId() int
        +getNombre() String
        +equals(Object otro) boolean
        +hashCode() int
        +toString() String
    }
    class FuenteConexiones {
        <<interface>>
        +abrir() Connection
    }
    class ConexionBaseDatos {
        <<final>>
        -Dotenv ENTORNO$
        -ConexionBaseDatos()
        +obtenerConexion()$ Connection
        ~obtenerUrl()$ String
        -leer(String clave)$ String
    }
    class PersistenciaException
    class Vehiculo {
        <<abstract>>
    }
    class ExcepcionNegocio
    class PostgreSQL {
        <<BaseDeDatos>>
    }

    PrintStream <|-- SalidaSinTildes
    AppConsola ..> SalidaSinTildes : crea
    AppConsola ..> MenuConsola : crea
    AppConsola ..> ServicioStock : crea
    AppConsola ..> RepositorioVehiculosJdbc : crea
    AppConsola ..> CatalogoVehiculosJdbc : crea
    MenuConsola --> "1" ServicioStock : servicio
    MenuConsola --> "1" PrintStream : salida
    MenuConsola ..> Conversor : usa
    MenuConsola ..> Regla : usa
    Conversor ..> FormatoInvalido : lanza
    MenuConsola ..> Vehiculo : crea y muestra
    MenuConsola ..> ElementoCatalogo : elige marca y modelo
    MenuConsola ..> ExcepcionNegocio : captura
    MenuConsola ..> PersistenciaException : captura

    ServicioStock --> "1" RepositorioVehiculos : repositorio
    ServicioStock --> "1" CatalogoVehiculos : catalogo
    ServicioStock ..> Vehiculo : validar()
    ServicioStock ..> ExcepcionNegocio : lanza

    RepositorioGenerico <|-- RepositorioVehiculos : T = Vehiculo, ID = Long
    RepositorioVehiculos <|.. RepositorioVehiculosJdbc
    CatalogoVehiculos <|.. CatalogoVehiculosJdbc
    RepositorioImagenesUnidad <|.. RepositorioImagenesUnidadJdbc
    CatalogoVehiculos ..> ElementoCatalogo
    RepositorioVehiculosJdbc --> "1" FuenteConexiones : fuente
    CatalogoVehiculosJdbc --> "1" FuenteConexiones : fuente
    RepositorioImagenesUnidadJdbc --> "1" FuenteConexiones : fuente
    RepositorioVehiculosJdbc ..> ConexionBaseDatos : obtenerConexion por defecto
    CatalogoVehiculosJdbc ..> ConexionBaseDatos : obtenerConexion por defecto
    RepositorioImagenesUnidadJdbc ..> ConexionBaseDatos : obtenerConexion por defecto
    RepositorioVehiculosJdbc ..> PersistenciaException : lanza
    CatalogoVehiculosJdbc ..> PersistenciaException : lanza
    RepositorioImagenesUnidadJdbc ..> PersistenciaException : lanza
    ConexionBaseDatos ..> PostgreSQL : JDBC con datos del .env
```

Notas del diagrama de capas:

- **Diseño vs. Negocio**: `MenuConsola` solo lee, convierte (con wrappers) y muestra. Toda regla
  vive en `ServicioStock` y en `Vehiculo`. `MenuConsola` recibe el servicio, la entrada y la
  salida por constructor, así se prueba sin terminal (`MenuConsolaTest`).
- `AppConsola.main` arma `new ServicioStock(new RepositorioVehiculosJdbc(), new
  CatalogoVehiculosJdbc())` y le da a `MenuConsola` una `SalidaSinTildes` como salida: un
  `PrintStream` (herencia) que sobreescribe `print(...)` para escribir solo ASCII, así el `cmd` de
  Windows muestra el menú sin caracteres rotos.
- `Conversor<T>`, `Regla<T>` y `FormatoInvalido` son tipos anidados privados de `MenuConsola`:
  `leerDato(...)` es un método genérico que convierte el texto con un `Conversor`, valida con una
  `Regla` y vuelve a preguntar solo ese dato si algo falla.
- Los constructores sin argumentos de los repositorios JDBC usan
  `ConexionBaseDatos::obtenerConexion` como `FuenteConexiones` (referencia a método), y los tests
  pasan otra fuente con una transacción que se deshace.
- `RepositorioGenerico<T, ID>` es la interfaz genérica; `RepositorioVehiculos` la extiende fijando
  `T = Vehiculo` e `ID = Long` y agrega sus consultas. `elegir(...)` de `MenuConsola` es un método
  genérico `<E extends Enum<E> & Descriptible>` que sirve para elegir cualquier enum, y
  `enumONulo(...)` del repositorio es `<E extends Enum<E>>`.
- `RepositorioImagenesUnidad` guarda la ruta de la imagen web de cada unidad; lo usa la web
  (`AbmVehiculosAdmin`, diagrama 4), no la consola.

## 4. Arquitectura completa: `main`, `web`, `empleados` y `catalogo`

```mermaid
classDiagram
    direction LR

    namespace main {
        class Main {
            <<final>>
            +main(String[] args)$ void
        }
    }

    namespace servicio {
        class ServicioStock
        class ServicioEmpleados
    }

    namespace web {
        class ServidorWeb {
            <<final>>
        }
        class ManejadorPublico
        class ManejadorAdmin
        class ManejadorApiPublico
        class ManejadorApiAdmin
        class ManejadorSalud
        class HttpHandler {
            <<interface>>
        }
        class Filter {
            <<abstract>>
        }
        class FiltroSesion {
            <<final>>
        }
        class ServicioAutenticacion {
            <<final>>
        }
        class AlmacenSesiones {
            <<final>>
        }
        class CookieSesion
        class HashContrasena {
            <<final>>
        }
        class AbmVehiculosAdmin
        class AbmEmpleadosAdmin
        class AbmMarcasAdmin
        class AlmacenImagenes
        class ArchivosEstaticos
        class Respuestas
        class RepositorioPanel {
            <<interface>>
        }
        class RepositorioPanelJdbc {
            <<final>>
        }
        class ResumenPanel {
            <<record>>
        }
        class LanzadorConsola {
            <<interface>>
        }
        class LanzadorConsolaWindows {
            <<final>>
        }
    }

    namespace empleados {
        class Empleado {
            <<record>>
        }
        class CredencialEmpleado {
            <<record>>
        }
        class FuncionEmpleado {
            <<enumeration>>
        }
        class RepositorioEmpleados {
            <<interface>>
        }
        class RepositorioEmpleadosJdbc {
            <<final>>
        }
        class RepositorioCredenciales {
            <<interface>>
        }
        class RepositorioCredencialesJdbc {
            <<final>>
        }
        class AltaAdministrador {
            <<interface>>
        }
        class AltaAdministradorJdbc {
            <<final>>
        }
        class RegistroAdministrador {
            <<final>>
        }
        class CrearAdministrador {
            <<final>>
        }
    }

    namespace catalogo {
        class CatalogoPublico {
            <<interface>>
        }
        class CatalogoPublicoJdbc {
            <<final>>
        }
        class HabilitacionMarcas {
            <<interface>>
        }
        class HabilitacionMarcasJdbc {
            <<final>>
        }
        class RepositorioCatalogo {
            <<interface>>
        }
        class RepositorioCatalogoJdbc {
            <<final>>
        }
        class Marca {
            <<record>>
        }
        class MarcaPublica {
            <<record>>
        }
        class Modelo {
            <<record>>
        }
        class TipoVehiculoCatalogo["TipoVehiculo"] {
            <<record>>
        }
        class VehiculoPublico {
            <<record>>
        }
    }

    Main ..> ServidorWeb : crea e inicia
    Main ..> ServicioStock : crea
    Main ..> ServicioEmpleados : crea
    Main ..> ServicioAutenticacion : crea
    Main ..> FiltroSesion : crea
    Main ..> LanzadorConsolaWindows : crea
    Main ..> CatalogoPublicoJdbc : crea
    Main ..> HabilitacionMarcasJdbc : crea
    Main ..> RepositorioEmpleadosJdbc : crea

    ServidorWeb --> ServicioAutenticacion : autenticacion
    ServidorWeb --> RepositorioPanel : repositorioPanel
    ServidorWeb --> RepositorioCatalogo : repositorioCatalogo
    ServidorWeb --> ServicioStock : servicioStock
    ServidorWeb ..> ManejadorPublico : crea
    ServidorWeb ..> ManejadorAdmin : crea
    ServidorWeb ..> ManejadorApiPublico : crea
    ServidorWeb ..> ManejadorApiAdmin : crea
    ServidorWeb ..> ManejadorSalud : crea

    HttpHandler <|.. ManejadorPublico
    HttpHandler <|.. ManejadorAdmin
    HttpHandler <|.. ManejadorApiPublico
    HttpHandler <|.. ManejadorApiAdmin
    HttpHandler <|.. ManejadorSalud
    Filter <|-- FiltroSesion

    FiltroSesion --> ServicioAutenticacion
    FiltroSesion ..> CookieSesion : lee la cookie
    ServicioAutenticacion --> RepositorioCredenciales
    ServicioAutenticacion --> AlmacenSesiones
    ServicioAutenticacion ..> HashContrasena : verifica

    ManejadorApiPublico --> CatalogoPublico
    ManejadorApiAdmin --> ServicioAutenticacion
    ManejadorApiAdmin --> RepositorioPanel
    ManejadorApiAdmin --> RepositorioCatalogo
    ManejadorApiAdmin --> LanzadorConsola
    ManejadorApiAdmin --> ServicioStock
    ManejadorApiAdmin --> AbmVehiculosAdmin
    ManejadorApiAdmin --> AbmEmpleadosAdmin
    ManejadorApiAdmin --> AbmMarcasAdmin

    AbmVehiculosAdmin --> ServicioStock
    AbmVehiculosAdmin --> AlmacenImagenes
    AbmEmpleadosAdmin --> ServicioEmpleados
    AbmMarcasAdmin --> HabilitacionMarcas
    AbmMarcasAdmin --> AlmacenImagenes

    RepositorioPanel <|.. RepositorioPanelJdbc
    RepositorioPanel ..> ResumenPanel
    LanzadorConsola <|.. LanzadorConsolaWindows

    ServicioEmpleados --> RepositorioEmpleados
    ServicioEmpleados ..> Empleado
    ServicioEmpleados ..> HashContrasena : genera hash
    RepositorioEmpleados <|.. RepositorioEmpleadosJdbc
    RepositorioCredenciales <|.. RepositorioCredencialesJdbc
    RepositorioCredenciales ..> CredencialEmpleado
    Empleado --> FuncionEmpleado : funcion
    AltaAdministrador <|.. AltaAdministradorJdbc
    RegistroAdministrador --> AltaAdministrador : alta
    RegistroAdministrador ..> HashContrasena : genera hash
    CrearAdministrador ..> RegistroAdministrador : usa
    CrearAdministrador ..> AltaAdministradorJdbc : crea

    CatalogoPublico <|.. CatalogoPublicoJdbc
    CatalogoPublico ..> MarcaPublica
    CatalogoPublico ..> VehiculoPublico
    HabilitacionMarcas <|.. HabilitacionMarcasJdbc
    RepositorioCatalogo <|.. RepositorioCatalogoJdbc
    RepositorioCatalogo ..> Marca
    RepositorioCatalogo ..> Modelo
    RepositorioCatalogo ..> TipoVehiculoCatalogo
```

Notas del diagrama de arquitectura:

- `main.Main` es el punto de entrada de la **web**: arma los servicios y repositorios JDBC, se los
  pasa a `ServidorWeb` (inyección de dependencias por constructor y por los métodos
  `configurar...`) e inicia el servidor HTTP del JDK. `consola.AppConsola` (diagrama 3) es el
  punto de entrada del **menú de consola**; los dos usan la misma base PostgreSQL.
- El `/admin` está protegido por `FiltroSesion` (un `Filter` del JDK): solo deja pasar a quien tiene
  una sesión válida (`ServicioAutenticacion`, `AlmacenSesiones`, `CookieSesion`); las contraseñas
  se guardan con hash (`HashContrasena`).
- `ManejadorApiAdmin` delega en los ABM (`AbmVehiculosAdmin`, `AbmEmpleadosAdmin`,
  `AbmMarcasAdmin`), que usan la capa de negocio (`ServicioStock`, `ServicioEmpleados`) y las
  interfaces de datos; nunca hablan con JDBC directamente.
- El módulo **Menú consola** del `/admin` usa la interfaz `LanzadorConsola` (implementada por
  `LanzadorConsolaWindows`) para abrir una terminal que ejecuta `AppConsola`.
- `catalogo.TipoVehiculo` es un *record* del catálogo de la base (id y nombre del tipo), distinto
  del enum `modelo.TipoVehiculo`; en el diagrama se rotula `TipoVehiculoCatalogo` para no
  confundirlos.
- Todos los repositorios `...Jdbc` de estos paquetes usan `persistencia.ConexionBaseDatos` (o una
  `FuenteConexiones`) y lanzan `PersistenciaException` o `SQLException`, como en el diagrama 3.

## Eje del TFI → dónde se cumple

| # | Eje | Dónde se cumple |
|---|-----|-----------------|
| 1 | Dominio y abstracción | Paquete `modelo`: `Vehiculo` (abstracta) con `Automovil`, `Camioneta` y `Motocicleta`; condición nueva/usada, estado de la unidad, carrocería/cabina/estilo como en la consigna. |
| 2 | Arquitectura en capas (Diseño vs. Negocio) | `consola` (presentación/diseño: `MenuConsola`, `AppConsola`, `SalidaSinTildes`) → `servicio` (negocio: `ServicioStock`, más las validaciones de `Vehiculo`) → `persistencia` (`RepositorioVehiculosJdbc`, `CatalogoVehiculosJdbc`) → PostgreSQL. La web (`web`, `/admin`) es otra capa de presentación sobre la misma base. Diagramas 3 y 4. |
| 3 | POJO / JavaBean | `Vehiculo`, `Automovil`, `Camioneta`, `Motocicleta`: atributos privados, getters/setters y constructor sin argumentos. `ElementoCatalogo` es inmutable (atributos `final` con getters). |
| 4 | Herencia y polimorfismo | `Vehiculo` abstracta con métodos abstractos `getTipo()`, `getDetalleTipo()` y `validarDatosPropios()`, sobreescritos en las tres subclases; `toString()` y `validar()` los invocan polimórficamente. `validarFormatoNumeroSerie()` sobreescrito en `Automovil` y `Camioneta`. `SalidaSinTildes` hereda de `PrintStream` y sobreescribe `print(...)`. |
| 5 | Interfaces de comportamiento | `Comercializable` (`getPrecio()`, `estaALaVenta()`), implementada por `Vehiculo`; `Descriptible` (`getDescripcion()`), implementada por los 8 enums de `modelo` y por `FuncionEmpleado`. También `RepositorioGenerico`, `RepositorioVehiculos`, `CatalogoVehiculos`, `FuenteConexiones` y las interfaces de la web (diagrama 4). |
| 6 | Excepciones estándar y propias | Propias: `ExcepcionNegocio` → `DatoInvalidoException`, `VehiculoNoEncontradoException`, `VehiculoDuplicadoException`, `EmpleadoNoEncontradoException`; `ImagenInvalidaException` (*checked*) y `PersistenciaException` (*unchecked*). Estándar: `NumberFormatException` capturada en `MenuConsola`, `SQLException` envuelta en los repositorios JDBC, `IllegalArgumentException` en `TipoVehiculo.desdeId()` y `Traccion.desdeValorBase()`. Diagrama 2. |
| 7 | Enums | `TipoVehiculo`, `Condicion` (nueva/usada), `EstadoUnidad`, `Transmision`, `TipoCarroceria`, `TipoCabina`, `Traccion`, `EstiloMotocicleta`, todos en `modelo`; `FuncionEmpleado` en `empleados`. |
| 8 | Interfaz de consola | `consola.MenuConsola` (menú con 6 opciones y Salir, re-pide cada dato inválido, mensajes `⚠`/`✔`, que `SalidaSinTildes` muestra como `!`/`OK` en cmd) y `AppConsola` (`main`). Se abre directo o desde el módulo "Menú consola" del `/admin`. |
| 9 | Wrappers y conversiones | `MenuConsola`: `Integer.valueOf(...)` y `new BigDecimal(...)` para convertir lo ingresado; `Vehiculo` usa `Long`, `Integer` y `BigDecimal` en sus atributos (admiten "sin dato" con `null`); `Map<TipoVehiculo, Long>` en `ServicioStock`. |
| 10 | Colecciones y sobreescritura | `List<Vehiculo>` en repositorio y servicio; `Map<TipoVehiculo, Long>`, `Map<Condicion, Long>` y `Map<EstadoUnidad, Long>` (`EnumMap`) en `ServicioStock`; `Optional` en `buscarPorId` y `buscarPorNumeroSerie`. `equals()`, `hashCode()` y `toString()` sobreescritos en `Vehiculo` y en `ElementoCatalogo`. |
| 11 | Persistencia de datos | Base SQL **PostgreSQL** vía **JDBC**: `RepositorioVehiculosJdbc`, `CatalogoVehiculosJdbc` y los demás repositorios `...Jdbc`, conexión con `ConexionBaseDatos` (datos del `.env`). |
| 12 | Genéricos | `RepositorioGenerico<T, ID>` extendida por `RepositorioVehiculos` (`<Vehiculo, Long>`); métodos genéricos `MenuConsola.elegir(...)`, `MenuConsola.leerDato(...)` y `RepositorioVehiculosJdbc.enumONulo(...)`; interfaces genéricas `Conversor<T>` y `Regla<T>`. |
| 13 | Diagrama de clases UML | Este documento (`docs/uml-clases.md`) y sus imágenes en `docs/uml/` (SVG, PNG y el PDF `uml-clases.pdf`). |
| 14 | Documentación del código | JavaDoc en todas las clases y métodos de todos los paquetes (con `@param`, `@return`, `@throws` y referencias `{@link}`), comentarios técnicos (remarks) con etiquetas del TFI, y el sitio HTML generado en `docs/javadoc/index.html`. |
