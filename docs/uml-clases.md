# Diagrama de clases UML — núcleo POO del TFI

Diagrama de clases del stock de vehículos (Trabajo Final Integrador, eje 13). Refleja el código de
`src/main/java/com/ada/` tal como está: paquetes `dominio`, `persistencia`, `servicio` y `consola`.
Para que se lea bien está dividido en tres diagramas consistentes entre sí:

1. **Dominio**: la clase abstracta `Vehiculo`, sus subclases, las interfaces y los enums.
2. **Excepciones**: las excepciones propias del negocio y la de persistencia.
3. **Capas**: consola (presentación) → servicio (negocio) → persistencia → PostgreSQL.

Notación (Mermaid / UML): `+` público, `-` privado, `#` protegido, `~` de paquete; `*` método
abstracto; `$` miembro estático. Flechas: `<|--` herencia, `<|..` realización (implementa una
interfaz), `-->` asociación (atributo), `..>` dependencia (usa, crea o lanza).

## 1. Dominio (`com.ada.dominio`)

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
        +getTipo() TipoVehiculo*
        +getDetalleTipo() String*
        +validar() void
        #validarDatosPropios() void*
        #validarVin() void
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
    }
    class EstadoUnidad {
        <<enumeration>>
        DISPONIBLE
        RESERVADA
        VENDIDA
        FUERA_DE_EXHIBICION
    }
    class Transmision {
        <<enumeration>>
        AUTOMATICA
        MECANICA
    }
    class TipoCarroceria {
        <<enumeration>>
        SEDAN
        HATCHBACK
        COUPE
    }
    class TipoCabina {
        <<enumeration>>
        SIMPLE
        DOBLE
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
  `Automovil` y `Camioneta` además exigen el VIN de 17 caracteres con `validarVin()` (D12); la
  `Motocicleta` usa número de cuadro.
- `getTipo()` y `getDetalleTipo()` son abstractos y polimórficos: `toString()` de `Vehiculo` los
  llama sin saber de qué subclase se trata.
- `equals()` compara clase y número de serie; `hashCode()` usa los mismos datos.
- Todos los enums implementan `Descriptible` (tienen `getDescripcion()`, con el texto que se
  muestra al usuario, por ejemplo `SEDAN` → "Sedán").

## 2. Excepciones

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
        +VehiculoNoEncontradoException(Long id)
        +getId() Long
    }
    class VehiculoDuplicadoException {
        -String numeroSerie
        +VehiculoDuplicadoException(String numeroSerie)
        +getNumeroSerie() String
    }
    class PersistenciaException {
        +PersistenciaException(String mensaje, Throwable causa)
    }

    Exception <|-- ExcepcionNegocio
    Exception <|-- RuntimeException
    ExcepcionNegocio <|-- DatoInvalidoException
    ExcepcionNegocio <|-- VehiculoNoEncontradoException
    ExcepcionNegocio <|-- VehiculoDuplicadoException
    RuntimeException <|-- PersistenciaException
```

- `ExcepcionNegocio` y sus subclases (paquete `dominio`) son **comprobadas** (*checked*): las
  lanzan `Vehiculo.validar()` y `ServicioStock`, y el menú de consola las captura y muestra su
  mensaje con el prefijo `⚠ `.
- `PersistenciaException` (paquete `persistencia`) es **no comprobada** (*unchecked*): los
  repositorios JDBC envuelven la `SQLException` estándar en ella; el menú la muestra como
  `⚠ Error de base de datos: ...` y sigue funcionando.

## 3. Capas: consola → servicio → persistencia

```mermaid
classDiagram
    direction TB

    class AppConsola {
        <<final>>
        +main(String[] args)$ void
    }
    class MenuConsola {
        -int MAXIMO_LISTADO$
        -int OPCION_MAXIMA$
        -ServicioStock servicio
        -Scanner entrada
        -PrintStream salida
        +MenuConsola(ServicioStock servicio, InputStream entrada, PrintStream salida)
        +ejecutar() void
        -ejecutarOpcion(int opcion) void
        -listarStock() void
        -altaVehiculo() void
        -buscarPorMarca() void
        -modificarVehiculo() void
        -bajaVehiculo() void
        -resumenPorTipo() void
        -elegir(String titulo, Class~E~ tipo, E actual) E
        -leerEntero(String pregunta, Integer actual) Integer
        -leerLong(String pregunta) Long
        -leerImporte(String pregunta, BigDecimal actual) BigDecimal
    }

    class ServicioStock {
        -RepositorioVehiculos repositorio
        -CatalogoVehiculos catalogo
        +ServicioStock(RepositorioVehiculos repositorio, CatalogoVehiculos catalogo)
        +listarStock() List~Vehiculo~
        +buscarPorId(Long id) Vehiculo
        +buscarPorMarca(String texto) List~Vehiculo~
        +registrar(Vehiculo vehiculo) Vehiculo
        +modificar(Vehiculo vehiculo) Vehiculo
        +darDeBaja(Long id) void
        +contarPorTipo() Map~TipoVehiculo, Long~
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
        +eliminar(Long id) boolean
        +existeNumeroSerie(String numeroSerie, Long excluirId) boolean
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

    AppConsola ..> MenuConsola : crea
    AppConsola ..> ServicioStock : crea
    AppConsola ..> RepositorioVehiculosJdbc : crea
    AppConsola ..> CatalogoVehiculosJdbc : crea
    MenuConsola --> "1" ServicioStock : servicio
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
    CatalogoVehiculos ..> ElementoCatalogo
    RepositorioVehiculosJdbc --> "1" FuenteConexiones : fuente
    CatalogoVehiculosJdbc --> "1" FuenteConexiones : fuente
    RepositorioVehiculosJdbc ..> ConexionBaseDatos : obtenerConexion por defecto
    CatalogoVehiculosJdbc ..> ConexionBaseDatos : obtenerConexion por defecto
    RepositorioVehiculosJdbc ..> PersistenciaException : lanza
    CatalogoVehiculosJdbc ..> PersistenciaException : lanza
    ConexionBaseDatos ..> PostgreSQL : JDBC con datos del .env
```

Notas del diagrama de capas:

- **Diseño vs. Negocio**: `MenuConsola` solo lee, convierte (con wrappers) y muestra. Toda regla
  vive en `ServicioStock` y en `Vehiculo.validar()`. `MenuConsola` recibe el servicio, la entrada y
  la salida por constructor, así se prueba sin terminal (`MenuConsolaTest`).
- `AppConsola.main` arma `new ServicioStock(new RepositorioVehiculosJdbc(), new
  CatalogoVehiculosJdbc())`; los constructores sin argumentos de los repositorios usan
  `ConexionBaseDatos::obtenerConexion` como `FuenteConexiones` (referencia a método), y los tests
  pasan otra fuente con una transacción que se deshace.
- `RepositorioGenerico<T, ID>` es la interfaz genérica; `RepositorioVehiculos` la extiende fijando
  `T = Vehiculo` e `ID = Long` y agrega sus consultas. `elegir(...)` de `MenuConsola` es un método
  genérico `<E extends Enum<E> & Descriptible>` que sirve para elegir cualquier enum, y
  `enumONulo(...)` del repositorio es `<E extends Enum<E>>`.
- La web también es una capa de presentación: el módulo **Menú consola** del `/admin`
  (`POST /api/admin/consola`) usa la interfaz `LanzadorConsola` (implementada por
  `LanzadorConsolaWindows`, paquete `servidor`) para abrir una terminal que ejecuta `AppConsola`.
  Lo que se carga en la consola queda en la misma base PostgreSQL que usa la web.

## Eje del TFI → dónde se cumple

| # | Eje | Dónde se cumple |
|---|-----|-----------------|
| 1 | Dominio y abstracción | Paquete `com.ada.dominio`: `Vehiculo` (abstracta) con `Automovil`, `Camioneta` y `Motocicleta`; condición nueva/usada, estado de la unidad, carrocería/cabina/estilo como en la consigna. |
| 2 | Arquitectura en capas (Diseño vs. Negocio) | `consola` (presentación/diseño: `MenuConsola`, `AppConsola`) → `servicio` (negocio: `ServicioStock`, más `Vehiculo.validar()`) → `persistencia` (`RepositorioVehiculosJdbc`, `CatalogoVehiculosJdbc`) → PostgreSQL. La web (`servidor`, `/admin`) es otra capa de presentación sobre la misma base. Diagrama 3. |
| 3 | POJO / JavaBean | `Vehiculo`, `Automovil`, `Camioneta`, `Motocicleta`: atributos privados, getters/setters y constructor sin argumentos. `ElementoCatalogo` es inmutable (atributos `final` con getters). |
| 4 | Herencia y polimorfismo | `Vehiculo` abstracta con métodos abstractos `getTipo()`, `getDetalleTipo()` y `validarDatosPropios()`, sobreescritos en las tres subclases; `toString()` y `validar()` los invocan polimórficamente. |
| 5 | Interfaces de comportamiento | `Comercializable` (`getPrecio()`, `estaALaVenta()`), implementada por `Vehiculo`; `Descriptible` (`getDescripcion()`), implementada por los 8 enums. También `RepositorioGenerico`, `RepositorioVehiculos`, `CatalogoVehiculos`, `FuenteConexiones`. |
| 6 | Excepciones estándar y propias | Propias: `ExcepcionNegocio` → `DatoInvalidoException`, `VehiculoNoEncontradoException`, `VehiculoDuplicadoException`; `PersistenciaException` (*unchecked*). Estándar: `NumberFormatException` capturada en `MenuConsola`, `SQLException` envuelta en los repositorios JDBC, `IllegalArgumentException` en `TipoVehiculo.desdeId()` y `Traccion.desdeValorBase()`. Diagrama 2. |
| 7 | Enums | `TipoVehiculo`, `Condicion` (nueva/usada), `EstadoUnidad`, `Transmision`, `TipoCarroceria`, `TipoCabina`, `Traccion`, `EstiloMotocicleta`, todos en `com.ada.dominio`. |
| 8 | Interfaz de consola | `com.ada.consola.MenuConsola` (menú con 6 opciones y Salir, re-pide cada dato inválido, mensajes `⚠`/`✔`) y `AppConsola` (`main`). Se abre directo o desde el módulo "Menú consola" del `/admin`. |
| 9 | Wrappers y conversiones | `MenuConsola`: `Integer.valueOf`, `Long.valueOf` y `new BigDecimal(...)` para parsear lo ingresado; `Vehiculo` usa `Long`, `Integer` y `BigDecimal` en sus atributos (admiten "sin dato" con `null`). |
| 10 | Colecciones y sobreescritura | `List<Vehiculo>` en repositorio y servicio; `Map<TipoVehiculo, Long>` (`EnumMap`) en `ServicioStock.contarPorTipo()`; `Optional` en `buscarPorId`. `equals()`, `hashCode()` y `toString()` sobreescritos en `Vehiculo` y en `ElementoCatalogo`. |
| 11 | Persistencia de datos | Base SQL **PostgreSQL** vía **JDBC**: `RepositorioVehiculosJdbc` y `CatalogoVehiculosJdbc`, conexión con `ConexionBaseDatos` (datos del `.env`). |
| 12 | Genéricos | `RepositorioGenerico<T, ID>` extendida por `RepositorioVehiculos` (`<Vehiculo, Long>`); métodos genéricos `MenuConsola.elegir(...)` y `RepositorioVehiculosJdbc.enumONulo(...)`. |
| 13 | Diagrama de clases UML | Este documento (`docs/uml-clases.md`). |
| 14 | Documentación del código | JavaDoc en las clases y métodos públicos de `dominio`, `persistencia`, `servicio` y `consola` (con `@param`, `@return`, `@throws` y referencias `{@link}`), más comentarios técnicos donde la lógica no es obvia. |
