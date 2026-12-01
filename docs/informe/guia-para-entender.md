# Guía para entender ADA (explicada desde cero)

> **Para qué es esta guía.** El informe oficial (`Informe_TPI_ADA_Programacion_II.pdf`) es completo pero técnico. Esta guía explica lo mismo **desde cero**, con definiciones, analogías y ejemplos, para que puedas **defenderlo en el oral**.
>
> **Cómo leerla.** En orden. Cada sección arranca con las **definiciones** que necesitás y después muestra **dónde está eso en ADA**. Al final de cada parte hay **preguntas que te pueden hacer** con una respuesta modelo. La sección 13 es un "machete" para repasar el día anterior.

---

## Índice

1. [Qué es ADA, en dos minutos](#1-qué-es-ada-en-dos-minutos)
2. [Diccionario básico (palabras que vas a escuchar)](#2-diccionario-básico)
3. [La idea más importante: arquitectura en capas](#3-la-idea-más-importante-arquitectura-en-capas)
4. [Cómo está organizado el código Java (los paquetes)](#4-cómo-está-organizado-el-código-java)
5. [Los 14 ejes del TPI, uno por uno](#5-los-14-ejes-del-tpi-uno-por-uno)
6. [Cómo arranca el programa (Main y AppConsola)](#6-cómo-arranca-el-programa)
7. [Recorridos completos: qué pasa cuando cargás un vehículo](#7-recorridos-completos)
8. [La web y la seguridad del /admin (login, contraseñas, sesiones)](#8-la-web-y-la-seguridad-del-admin)
9. [La base de datos](#9-la-base-de-datos)
10. [Las pruebas automáticas](#10-las-pruebas-automáticas)
11. [La inteligencia artificial en el proyecto (explicada tranquila)](#11-la-inteligencia-artificial-en-el-proyecto)
12. [Preguntas difíciles que te pueden hacer](#12-preguntas-difíciles-que-te-pueden-hacer)
13. [Machete final](#13-machete-final)

---

## 1. Qué es ADA, en dos minutos

**ADA** es un sistema para una **concesionaria de vehículos** que vende **automóviles, camionetas y motocicletas**, nuevos (0 km) o usados.

El sistema tiene **tres formas de usarlo** ("tres interfaces") y **una sola base de datos**:

```
   ┌────────────────┐   ┌───────────────────┐   ┌────────────────────┐
   │ Menú de consola│   │ Sitio web público │   │ Panel /admin       │
   │ (pantalla negra│   │ (catálogo para    │   │ (con usuario y     │
   │  con opciones) │   │  cualquier persona│   │  contraseña)       │
   └───────┬────────┘   └─────────┬─────────┘   └─────────┬──────────┘
           │                      │                       │
           └──────────────┬───────┴───────────────────────┘
                          ▼
              Las MISMAS reglas de negocio (Java)
                          ▼
              UNA base de datos PostgreSQL (en Docker)
```

**La frase que tenés que saber decir:**
> "ADA es un sistema en Java 17, sin frameworks, que gestiona el stock de una concesionaria. Tiene tres interfaces (consola, web pública y panel de administración) que comparten la misma capa de negocio y la misma base de datos PostgreSQL. Por eso, lo que cargo en la consola aparece en la web y al revés."

Algunos números del proyecto (sirven para mostrar que lo conocés):
- **81 archivos Java** de producción en **9 paquetes**.
- **318 pruebas automáticas** (JUnit 5), todas pasando.
- **15 tablas** en la base de datos.
- **2068 marcas y 3267 modelos** cargados desde una fuente pública (la API vPIC de NHTSA, el organismo de seguridad vial de EE. UU.).
- Dos integrantes: **Juan Amaro Arce Viñuela** y **Javier Duarte**.

---

## 2. Diccionario básico

Leé esto despacio. Si en el oral te trabás con una palabra, volvé acá.

### Programación en general

| Palabra | Qué significa, en simple |
|---|---|
| **Java** | El lenguaje de programación del proyecto. Usamos la versión **17**. |
| **Código fuente** | Los archivos `.java` que escribimos nosotros. |
| **Compilar** | Traducir el código `.java` a algo que la computadora ejecuta (archivos `.class`). |
| **Maven** | Herramienta que **compila, baja librerías y corre las pruebas**. Su configuración está en `pom.xml`. El comando `mvn test` corre todas las pruebas. |
| **Librería / dependencia** | Código hecho por otros que usamos. ADA usa solo dos: el **driver de PostgreSQL** (para hablar con la base) y **dotenv-java** (para leer el archivo `.env`). |
| **Framework** | Un "esqueleto" grande que hace mucho trabajo por vos (ej. Spring). **ADA no usa frameworks**: todo está escrito a mano. Esto fue una decisión del equipo (D03a, D03b, D04 en la Issue #1) para mostrar cada concepto de la materia. |
| **Backend** | La parte que corre "atrás": Java + base de datos. El usuario no la ve. |
| **Frontend** | La parte que se ve en el navegador: HTML, CSS (Bootstrap 5) y JavaScript. |

### Programación orientada a objetos (POO)

| Palabra | Qué significa, en simple | Ejemplo en ADA |
|---|---|---|
| **Clase** | Un **molde** o plano. Describe qué datos y qué comportamiento tiene algo. | `Vehiculo`, `Automovil` |
| **Objeto** | Una **cosa concreta** hecha con el molde. | "El Toyota Corolla rojo con número de serie X" es un objeto `Automovil`. |
| **Atributo** | Un **dato** que guarda el objeto. | `color`, `anio`, `precio` |
| **Método** | Una **acción** que el objeto sabe hacer. | `validar()`, `estaALaVenta()` |
| **Constructor** | Método especial que **crea** el objeto. | `new Automovil()` |
| **Encapsulamiento** | Esconder los datos (`private`) y dejar tocarlos solo con métodos (`getColor()`, `setColor()`). Protege al objeto de que le pongan cualquier cosa. | Todos los atributos de `Vehiculo` son `private`. |
| **Herencia** | Una clase "hija" **recibe** todo lo de la clase "padre" y agrega lo suyo. Se escribe con `extends`. | `Automovil extends Vehiculo` |
| **Clase abstracta** | Una clase que **no se puede instanciar** (no podés hacer `new Vehiculo()`). Existe solo para ser heredada. Se marca con `abstract`. | `Vehiculo` |
| **Método abstracto** | Un método que el padre **declara pero no implementa**: obliga a cada hija a escribirlo. | `getTipo()` en `Vehiculo` |
| **Sobreescritura (override)** | La hija **reemplaza** un método del padre con su propia versión. Se marca con `@Override`. | Cada subclase escribe su `getDetalleTipo()` |
| **Polimorfismo** | "Muchas formas": tratar objetos distintos **como si fueran del mismo tipo** y que cada uno responda **a su manera**. | Una lista `List<Vehiculo>` con autos, camionetas y motos; al llamar `toString()` cada uno se describe distinto. |
| **Interfaz** | Un **contrato**: una lista de métodos que una clase **promete** tener. Se usa con `implements`. | `Comercializable` promete `getPrecio()` y `estaALaVenta()`. |
| **Enum (enumerativo)** | Un tipo con una **lista cerrada de valores** posibles. | `Condicion` solo puede ser `NUEVA` o `USADA`. |
| **Excepción** | Un **aviso de error** que "salta" cuando algo sale mal y corta el flujo normal. | `VehiculoDuplicadoException` |
| **Paquete** | Una **carpeta** que agrupa clases relacionadas. | `modelo`, `servicio`, `persistencia`… |

### Datos, web y base

| Palabra | Qué significa |
|---|---|
| **Base de datos** | Lugar donde los datos quedan **guardados para siempre** (aunque apagues la PC). |
| **PostgreSQL** | El programa de base de datos que usamos (versión 17). |
| **SQL** | El lenguaje para hablarle a la base: `SELECT` (leer), `INSERT` (agregar), `UPDATE` (cambiar), `DELETE` (borrar). |
| **Tabla / fila / columna** | Como una planilla de Excel: la tabla `unidad` tiene una fila por vehículo y columnas como `color`, `precio`. |
| **Clave primaria (PK)** | Columna que identifica **una fila única** (ej. `id`). |
| **Clave foránea (FK)** | Columna que **apunta a otra tabla** (ej. el modelo de un vehículo apunta a la tabla `modelo`). |
| **JDBC** | La forma "oficial" que tiene Java para **conectarse a una base de datos** y mandarle SQL. |
| **Docker** | Programa que corre otros programas en "cajitas" aisladas (contenedores). Lo usamos para levantar PostgreSQL sin instalarlo a mano. Se configura en `docker-compose.yml`. |
| **`.env`** | Archivo con la configuración local (usuario y contraseña de la base, puerto). **No se sube a GitHub** porque tiene datos sensibles. Hay un modelo: `.env.example`. |
| **Servidor web** | Programa que **espera pedidos** del navegador y **devuelve** páginas o datos. ADA usa el `HttpServer` que ya viene con Java. |
| **HTTP** | El "idioma" entre navegador y servidor. Tiene métodos (`GET` = pedir, `POST` = enviar) y códigos de respuesta (`200` OK, `201` creado, `400` dato inválido, `401` no autorizado, `404` no encontrado, `409` conflicto/duplicado, `500` error del servidor). |
| **API** | Un conjunto de direcciones (URLs) que devuelven **datos** en vez de páginas. Ej.: `/api/admin/vehiculos/alta`. |
| **JSON** | Formato de texto para datos: `{"ok": true, "numeroSerie": "ABC..."}`. |
| **Cookie** | Un dato chiquito que el servidor le da al navegador y este devuelve en cada pedido. Sirve para "recordar" que ya iniciaste sesión. |

---

## 3. La idea más importante: arquitectura en capas

### Definición

**Arquitectura en capas** = dividir el programa en **niveles**, donde cada nivel tiene **una sola responsabilidad** y solo habla con el de abajo. La consigna lo llama **"Diseño vs. Negocio"**: separar **lo que se ve** (diseño/presentación) de **las reglas** (negocio).

### Analogía: un restaurante

| Restaurante | ADA | Paquetes |
|---|---|---|
| **Mozo**: te atiende, toma el pedido, te trae el plato. No cocina. | **Capa de presentación**: muestra pantallas y pide datos. | `consola`, `web` |
| **Cocinero**: sabe las recetas y las reglas ("no se sirve pescado crudo"). | **Capa de negocio**: aplica las reglas (RN). | `servicio` (y las validaciones del `modelo`) |
| **Despensa**: guarda los ingredientes. | **Capa de datos**: guarda y lee de la base. | `persistencia` |
| **Los ingredientes** | **El modelo / dominio**: los objetos de la concesionaria. | `modelo` |

```
 PRESENTACIÓN   consola.MenuConsola        web.AbmVehiculosAdmin
                         \                    /
 NEGOCIO                  servicio.ServicioStock
                                 |
 DATOS              persistencia.RepositorioVehiculos (interfaz)
                                 |
                    persistencia.RepositorioVehiculosJdbc (implementación)
                                 |
                         PostgreSQL (Docker)
```

### ¿Por qué sirve? (esto te lo van a preguntar seguro)

1. **Reutilización:** la consola y la web usan **el mismo** `ServicioStock`. La regla "no puede haber dos vehículos con el mismo número de serie" está escrita **una sola vez**.
2. **Cambiar una parte sin romper otra:** si mañana cambiamos PostgreSQL por otra base, solo cambia la capa de datos.
3. **Probar por separado:** como el servicio recibe una **interfaz** de repositorio, en las pruebas le pasamos un repositorio "de mentira" en memoria y no necesitamos la base.

### Inyección de dependencias (concepto clave)

**Definición:** en vez de que una clase **cree** las cosas que necesita, **se las pasan desde afuera** (normalmente por el constructor).

```java
// ServicioStock NO hace "new RepositorioVehiculosJdbc()" adentro.
// Recibe una INTERFAZ por constructor:
public ServicioStock(RepositorioVehiculos repositorio, CatalogoVehiculos catalogo)
```

Así, `ServicioStock` **no sabe ni le importa** si los datos vienen de PostgreSQL o de una lista en memoria. Solo sabe que hay "algo que cumple el contrato `RepositorioVehiculos`".

¿Quién arma todo y "enchufa" las piezas? La clase `main.Main`. Por eso el código la llama **"Composition Root"** (raíz de composición): el único lugar donde se hacen los `new` de las piezas grandes y se conectan entre sí. Como no hay framework (Spring lo haría solo), **lo hicimos a mano**.

---

## 4. Cómo está organizado el código Java

Todo el código está en `src/`, una carpeta por paquete. Las pruebas están en `test/`, con los mismos nombres de paquete.

| Paquete | Para qué sirve (en criollo) | Clases que conviene nombrar |
|---|---|---|
| `modelo` | **Los objetos de la concesionaria**: qué es un vehículo, qué tipos hay. | `Vehiculo` (abstracta), `Automovil`, `Camioneta`, `Motocicleta`, los enums, las interfaces `Comercializable` y `Descriptible` |
| `exception` | **Los errores propios** del sistema. | `ExcepcionNegocio`, `DatoInvalidoException`, `VehiculoDuplicadoException`, `VehiculoNoEncontradoException`, `PersistenciaException` |
| `servicio` | **Las reglas de negocio** (el "cocinero"). | `ServicioStock`, `ServicioEmpleados` |
| `persistencia` | **Hablar con la base de datos**. | `RepositorioGenerico<T, ID>`, `RepositorioVehiculos`, `RepositorioVehiculosJdbc`, `ConexionBaseDatos` |
| `consola` | **El menú de consola** (pantalla negra). | `AppConsola` (arranque), `MenuConsola` (el menú), `SalidaSinTildes` |
| `web` | **El servidor web y el /admin**. | `ServidorWeb`, `ManejadorApiAdmin`, `AbmVehiculosAdmin`, `FiltroSesion`, `HashContrasena`, `AlmacenSesiones` |
| `empleados` | Empleados y el primer administrador. | `ServicioEmpleados`, `CrearAdministrador` |
| `catalogo` | Marcas, modelos y el catálogo público. | `CatalogoPublico`, `HabilitacionMarcas` |
| `main` | **El punto de arranque** del servidor web. | `Main` |

**ABM** = **A**lta, **B**aja, **M**odificación (agregar, sacar, cambiar). Es la palabra que usamos para "pantalla para gestionar algo".

**Tres programas distintos se pueden arrancar** (tres métodos `main`):
1. `main.Main` → levanta el **servidor web** (sitio público + /admin).
2. `consola.AppConsola` → abre el **menú de consola**.
3. `empleados.CrearAdministrador` → crea el **primer usuario administrador** (pide la contraseña sin mostrarla en pantalla).

---

## 5. Los 14 ejes del TPI, uno por uno

Para cada eje: **qué es**, **dónde está en ADA**, **un ejemplo** y **qué te pueden preguntar**. Entre paréntesis va cuánto pesa en la nota según la rúbrica.

### Eje 1 — Dominio y abstracción

**Qué es:** *abstraer* = quedarse con **lo importante** de la realidad y modelarlo en clases. *Dominio* = el "mundo" del problema (la concesionaria).

**En ADA:** la consigna pide marca, modelo, año, color, carrocería o estilo de moto, nuevo/usado con kilometraje y precio. Todo eso son atributos de `Vehiculo` y sus hijas:

- Comunes a todos (en `Vehiculo`): `numeroSerie`, `marca`, `modelo`, `anio`, `color`, `kilometraje`, `precio`, `condicion` (nueva/usada), `estado` (disponible, reservada…), `transmision`.
- Solo del auto (`Automovil`): `carroceria` (sedán, hatchback, coupé).
- Solo de la camioneta (`Camioneta`): `cabina` (simple, doble) y `traccion` (4x2, 4x4).
- Solo de la moto (`Motocicleta`): `estilo` (calle, deportiva, scooter) y `cilindrada`.

**Pregunta posible:** *"¿Por qué el kilometraje está en Vehiculo y la carrocería no?"*
**Respuesta:** "Porque todos los vehículos tienen kilometraje, pero la carrocería es propia del automóvil. Lo común va en el padre y lo específico en cada hija."

### Eje 2 — Arquitectura en capas (10 %)

Ya lo viste en la sección 3. Resumen: **presentación** (`consola`, `web`) → **negocio** (`servicio`) → **datos** (`persistencia`) → **PostgreSQL**.

**Pregunta posible:** *"¿Dónde está la regla de que el número de serie no se repite?"*
**Respuesta:** "En la capa de negocio, `ServicioStock`, en el método `registrar`, que llama a `verificarNumeroSerieDisponible`. Si ya existe, lanza `VehiculoDuplicadoException`. Además, la base de datos tiene una restricción `UNIQUE` sobre `numero_serie` como segunda barrera (RN01)."

### Eje 3 — POJO / JavaBean (5 %, junto con wrappers)

**Definiciones:**
- **POJO** (*Plain Old Java Object*): un objeto Java "común y silvestre", sin depender de ningún framework.
- **JavaBean**: un POJO que además sigue **convenciones**: atributos `private`, un **constructor sin parámetros** y **getters/setters** (`getColor()` / `setColor(...)`). Muchas veces también implementa `Serializable`.
- **Serializable**: interfaz de Java que indica que el objeto **se puede convertir en bytes** (para guardarlo o mandarlo). El número `serialVersionUID` es su "número de versión".

**En ADA:** `Vehiculo` y sus hijas cumplen todo eso: `public abstract class Vehiculo implements Comercializable, Serializable`, atributos privados, getters/setters, constructor vacío.

### Eje 4 — Herencia, clases abstractas y polimorfismo (10 %)

Este es **el corazón** del TPI. Prestale atención.

**Herencia en ADA:**
```
                Vehiculo  (abstract)
              /     |      \
     Automovil  Camioneta  Motocicleta
```

**Métodos abstractos de `Vehiculo`** (cada hija **está obligada** a escribirlos):
- `getTipo()` → devuelve `AUTOMOVIL`, `CAMIONETA` o `MOTOCICLETA`.
- `getDetalleTipo()` → devuelve un texto propio. Ej.: el auto dice "Carrocería: Sedán"; la moto dice estilo y cilindrada.
- `validarDatosPropios()` → valida lo que es solo de esa hija (ej. la moto exige estilo y cilindrada mayor que 0).

**El patrón "Template Method" (método plantilla).** Esto suma mucho si lo explicás bien:

> **Definición:** el padre define **los pasos de un algoritmo en un orden fijo**, y deja **algunos pasos** para que las hijas los completen.

En ADA, el método `validar()` de `Vehiculo` es `final` (**ninguna hija puede cambiarlo**):
1. Valida lo común en orden fijo: número de serie, modelo, año, color, condición, kilometraje, precio, estado, transmisión.
2. Al final llama a `validarDatosPropios()`, **que cada hija escribe a su manera**.

Hay un segundo caso, un **"gancho" (hook)**: `validarFormatoNumeroSerie(...)`. En `Vehiculo` está **vacío** (acepta cualquier cosa). `Automovil` y `Camioneta` lo **sobreescriben** para exigir un **VIN** de 17 caracteres. `Motocicleta` **no** lo sobreescribe, porque el número de cuadro de una moto puede tener otro formato (RN22).

> **Diferencia entre método abstracto y hook:** el abstracto **obliga** a la hija a escribirlo. El hook **ya tiene** una versión por defecto (vacía) y la hija lo sobreescribe **solo si quiere**.

**Polimorfismo en ADA:**
- El servicio maneja una `List<Vehiculo>`. Adentro hay autos, camionetas y motos mezclados.
- Cuando se llama `v.toString()` o `v.getTipo()`, **Java decide en tiempo de ejecución** qué versión usar según el objeto real. Esto se llama **enlace dinámico (dynamic binding)**.
- Ejemplo: `toString()` de `Vehiculo` arma la línea usando `getTipo()` y `getDetalleTipo()`, que son polimórficos. Por eso **un solo `toString()`** sirve para los tres tipos.

**Pregunta posible:** *"¿Por qué Vehiculo es abstracta?"*
**Respuesta:** "Porque en la concesionaria no existe 'un vehículo' a secas: siempre es un auto, una camioneta o una moto. Hacerla abstracta impide crear `new Vehiculo()` y obliga a cada tipo a definir su tipo, su detalle y sus validaciones propias."

**Pregunta posible:** *"¿Por qué `validar()` es `final`?"*
**Respuesta:** "Para que ninguna subclase pueda saltearse las validaciones comunes ni cambiarles el orden. Las hijas solo pueden agregar lo suyo en `validarDatosPropios()`. Eso es el patrón Template Method."

### Eje 5 — Interfaces de comportamiento (10 %, junto con enums)

**Definición de interfaz:** un **contrato**. Dice **qué** se puede hacer, no **cómo**. Una clase puede implementar **varias** interfaces (pero solo puede heredar de **una** clase).

**Interfaces del dominio en ADA:**

| Interfaz | Qué promete | Quién la cumple |
|---|---|---|
| `Comercializable` | `BigDecimal getPrecio()` y `boolean estaALaVenta()` | `Vehiculo` (y por herencia, sus tres hijas) |
| `Descriptible` | `String getDescripcion()` (un texto lindo para mostrar) | Todos los enums del modelo y `FuncionEmpleado` |

Ejemplo: `estaALaVenta()` devuelve `true` solo si el estado es `DISPONIBLE`.

**Interfaces de arquitectura:** además hay 13 interfaces "técnicas", como `RepositorioVehiculos`. Son las que permiten la **inyección de dependencias** (sección 3): el servicio depende de la **interfaz**, no de la clase JDBC concreta.

**Pregunta posible:** *"¿Qué diferencia hay entre una clase abstracta y una interfaz?"*
**Respuesta:** "La clase abstracta puede tener atributos y métodos ya implementados, y se hereda **una sola**: la usamos en `Vehiculo` porque comparte datos y lógica. La interfaz es un contrato de comportamiento y se pueden implementar **varias**: `Vehiculo` hereda de nada (salvo Object) pero implementa `Comercializable` y `Serializable`."

### Eje 6 — Excepciones estándar y propias (10 %)

**Definiciones:**
- **Excepción:** objeto que representa un error. Se **lanza** con `throw` y se **atrapa** con `try { ... } catch (...) { ... }`.
- **Checked (comprobada):** hereda de `Exception`. Java te **obliga** a atraparla o a declararla con `throws`. Se usa para errores **esperables** que el programa debe manejar.
- **Unchecked (no comprobada):** hereda de `RuntimeException`. Java **no** te obliga. Se usa para fallas **de infraestructura** o errores de programación.
- **Estándar:** las que ya trae Java (`IllegalArgumentException`, `IllegalStateException`, `SQLException`, `NumberFormatException`…).
- **Propias:** las que creamos nosotros.

**Jerarquía en ADA:**
```
Exception (Java)
 └── ExcepcionNegocio              ← CHECKED: errores de reglas de negocio
      ├── DatoInvalidoException        (dice QUÉ campo está mal: getCampo())
      ├── VehiculoDuplicadoException   (número de serie repetido)
      ├── VehiculoNoEncontradoException(no existe ese vehículo)
      └── EmpleadoNoEncontradoException

RuntimeException (Java)
 └── PersistenciaException         ← UNCHECKED: falló la base de datos
                                      (envuelve la SQLException original)
```

**¿Por qué una checked y otra unchecked?** (pregunta casi segura)
> "Un error de negocio, como un año inválido, es **esperable**: el usuario se equivoca y el programa debe avisarle y seguir. Por eso es checked, para que el compilador obligue a manejarlo. Que se caiga la base de datos es una falla de **infraestructura** que el usuario no puede corregir. Por eso es unchecked: viaja hasta arriba y se muestra un mensaje genérico."

**Dónde se lanzan:** `ServicioStock` hace `throw new VehiculoDuplicadoException(...)`. `RepositorioVehiculosJdbc` atrapa la `SQLException` y la convierte: `throw new PersistenciaException("...", e)`. A esto se le llama **traducir** o **envolver** la excepción.

**Dónde se atrapan:**
- **Consola** (`MenuConsola`): `catch (ExcepcionNegocio e)` muestra `"⚠ " + mensaje`. `catch (PersistenciaException e)` muestra "Error de base de datos".
- **Web** (`AbmVehiculosAdmin`): traduce cada excepción a un **código HTTP**:

| Excepción | Respuesta HTTP |
|---|---|
| `DatoInvalidoException` | 400 (dato inválido), y dice qué campo |
| `VehiculoNoEncontradoException` | 404 (no encontrado) |
| `VehiculoDuplicadoException` | 409 (conflicto) |
| `PersistenciaException` | 500 (error del servidor) |

### Eje 7 — Enums (10 %, junto con interfaces)

**Definición:** un **enum** es un tipo con una **lista cerrada** de valores. Evita usar textos o números sueltos ("nuevo", 1, 2…) que se pueden escribir mal.

**En Java, un enum puede tener atributos, constructor y métodos.** Ejemplo real, `TipoVehiculo`:
```java
AUTOMOVIL(1, "Automóvil"), CAMIONETA(2, "Camioneta"), MOTOCICLETA(3, "Motocicleta");

private final int id;              // el id en la base de datos
private final String descripcion;  // el texto para mostrar

TipoVehiculo(int id, String descripcion) { ... }   // constructor

static TipoVehiculo desdeId(int id) { ... }  // busca el enum por id; si no existe lanza IllegalArgumentException
```

**Los 9 enums:** `TipoVehiculo`, `Condicion` (NUEVA/USADA), `EstadoUnidad` (DISPONIBLE, RESERVADA, VENDIDA, FUERA_DE_EXHIBICION), `Transmision`, `TipoCarroceria`, `TipoCabina`, `Traccion`, `EstiloMotocicleta`, `FuncionEmpleado`.

**Dato fino:** los enums se comparan con `==` (no con `equals`), porque cada valor existe **una sola vez** en memoria.

### Eje 8 — Menú de consola con data-entry (10 %)

**Definiciones:**
- **Data-entry:** la carga de datos que hace el usuario.
- **Validación por campo:** revisar **cada dato apenas se escribe**. Si está mal, se avisa y se vuelve a pedir **solo ese dato**, no todo el formulario.

**El menú (`MenuConsola`):**
```
1 Listar stock
2 Alta (agregar vehículo)
3 Buscar por marca
4 Modificar
5 Baja (pide confirmación s/n)
6 Resumen por tipo
0 Salir
```

**Cómo funciona la re-pregunta.** Hay un método **genérico**, `leerDato(...)`, que hace un bucle `while (true)`:
1. Lee lo que escribiste.
2. Si lo dejaste vacío y ya había un valor (al modificar), **conserva el anterior**.
3. Lo **convierte** (ej. texto → número). Si no se puede, salta un error de formato.
4. Aplica la **regla** (ej. `Vehiculo::validarAnio`). Si no la cumple, salta una `ExcepcionNegocio`.
5. Si hubo error, muestra el mensaje con "⚠" y **vuelve al paso 1 para ese mismo campo**. Si salió bien, devuelve el valor.

Ejemplo real de uso: `leerDato(..., MenuConsola::aEnteroNoNegativo, Vehiculo::validarAnio)`. Le pasás **cómo convertir** y **qué regla aplicar**. `Conversor` y `Regla` son **interfaces funcionales** (interfaces de un solo método) y `MenuConsola::aEnteroNoNegativo` es una **referencia a método** (una forma corta de pasar un método como parámetro).

**Reutilización importante:** las reglas que usa la consola (`validarAnio`, `validarColor`, `validarKilometraje`, `validarPrecio`) son **las mismas** de `Vehiculo`. No están copiadas: se reutilizan.

`SalidaSinTildes`: la consola de Windows a veces muestra mal las tildes. Esta clase escribe el texto **sin tildes** para que siempre se lea bien.

### Eje 9 — Wrappers y conversiones (5 %, junto con POJO)

**Definiciones:**
- **Tipo primitivo:** `int`, `long`, `double`, `boolean`. Son valores simples y **no pueden ser `null`**.
- **Wrapper (clase envoltorio):** la versión **objeto** de un primitivo: `Integer`, `Long`, `Double`, `Boolean`. **Sí puede ser `null`**.
- **Autoboxing:** Java convierte solo de `int` a `Integer`. **Unboxing:** al revés.
- **Parseo:** convertir texto en número: `Integer.valueOf("2020")`.
- **`BigDecimal`:** clase para números decimales **exactos**. Se usa para dinero porque `double` comete errores de redondeo (por ejemplo, `0.1 + 0.2` da `0.30000000000000004`).

**En ADA:**
- `Integer anio`, `Integer kilometraje`, `Long id`, `BigDecimal precio`.
- **¿Por qué wrappers y no `int`?** Porque `null` significa **"todavía no cargado"**. Con `int`, el valor por defecto sería `0`, y no sabríamos si el kilometraje es 0 de verdad o si nadie lo cargó.
- `Long id` es `null` hasta que la base le asigna un número. Así el servicio sabe si el vehículo es **nuevo** (`id == null`) o ya existe.
- Al leer de la base con JDBC se usa `wasNull()` para distinguir un 0 real de un valor vacío.

### Eje 10 — Colecciones y equals / hashCode / toString (10 %)

**Colecciones** = estructuras para guardar **muchos** objetos:

| Colección | Qué es | En ADA |
|---|---|---|
| `List` | Lista ordenada, admite repetidos | `List<Vehiculo>` del stock |
| `Map` | Pares **clave → valor** | Resumen por tipo: `AUTOMOVIL → 5`, `MOTOCICLETA → 3` |
| `EnumMap` | Un `Map` cuyas claves son de un enum (más rápido y ordenado) | `contarPorTipo()` en `ServicioStock` |
| `ConcurrentHashMap` | Un `Map` seguro cuando **varios hilos** lo usan a la vez | Las sesiones del /admin (`AlmacenSesiones`) |
| `Set` | Conjunto **sin repetidos** | Varios lugares |

Ejemplo real del resumen por tipo:
```java
Map<TipoVehiculo, Long> conteo = new EnumMap<>(TipoVehiculo.class);
// arranca cada tipo en 0 y después, por cada vehículo:
conteo.merge(v.getTipo(), 1L, Long::sum);   // suma 1 al tipo de ese vehículo
```

**equals, hashCode y toString** (todos los objetos los heredan de `Object`):
- **`equals`**: decide si dos objetos son "iguales". Por defecto compara si son **el mismo objeto en memoria**. En `Vehiculo` lo **sobreescribimos**: dos vehículos son iguales si son **de la misma clase** y tienen **el mismo número de serie**.
- **`hashCode`**: un número que usan los `HashMap` y `HashSet` para ubicar rápido un objeto. **Regla de oro (el contrato):** si dos objetos son `equals`, **tienen que tener el mismo `hashCode`**. Por eso usamos los mismos campos en los dos: `Objects.hash(getClass(), numeroSerie)`.
- **`toString`**: cómo se ve el objeto como texto. En `Vehiculo` arma la línea que se muestra en el listado, usando los métodos polimórficos.

**Pregunta posible:** *"¿Qué pasa si sobreescribís equals pero no hashCode?"*
**Respuesta:** "Se rompe el contrato: dos vehículos 'iguales' podrían tener hashCode distinto, y un `HashSet` podría guardar los dos como si fueran diferentes, o un `HashMap` podría no encontrarlo."

### Eje 11 — Persistencia en base de datos SQL (15 %, el que más pesa)

**Definición:** *persistir* = guardar los datos **de forma permanente**, para que sigan ahí al cerrar y volver a abrir el programa. La consigna permitía archivos o base SQL. **Elegimos base SQL: PostgreSQL**.

**Cómo se conecta Java a la base:**
1. `ConexionBaseDatos` lee el `.env` con **dotenv** (host, puerto, nombre de la base, usuario, contraseña).
2. Arma la dirección `jdbc:postgresql://HOST:PUERTO/BASE` y abre la conexión con `DriverManager.getConnection(...)`.
3. Si falta un dato en el `.env`, lanza `IllegalStateException` con un mensaje claro.

**Conceptos de JDBC que tenés que saber:**

| Concepto | Qué es | Por qué importa |
|---|---|---|
| **`PreparedStatement`** | Una consulta SQL con **huecos `?`** que se llenan aparte. | **Evita la inyección SQL**: un usuario malicioso no puede "meter" SQL en un campo de texto. |
| **Transacción** | Un grupo de operaciones que se hacen **todas o ninguna**. | Guardar un auto escribe en **dos tablas** (`unidad` y `automovil`). Si la segunda falla, se deshace la primera. |
| `setAutoCommit(false)` | "No guardes cada cosa sola; esperá mi orden". | Inicia la transacción. |
| `commit()` | "Guardá todo". | Confirma. |
| `rollback()` | "Deshacé todo". | Si algo falló. |
| **try-with-resources** | `try (Connection c = ...) { }` cierra la conexión **sola** al terminar. | Evita dejar conexiones abiertas. |
| **`RETURNING id`** | PostgreSQL devuelve el `id` que generó al insertar. | Así el objeto Java recibe su id. |

**Herencia en la base de datos.** La base **no tiene herencia** como Java. Se resolvió con **una tabla común** (`unidad`, con lo de todos) y **una tabla por subtipo** (`automovil`, `camioneta`, `motocicleta`, con lo propio de cada uno).
- **Al guardar:** se inserta en `unidad` y después en la tabla del subtipo (se detecta con `instanceof`).
- **Al leer:** un solo `SELECT` con `LEFT JOIN` a las tres tablas de subtipo. Después, el método `mapear` mira la columna `tipo_vehiculo_id` y, con un `switch`, crea el objeto correcto: `new Automovil()`, `new Camioneta()` o `new Motocicleta()`. Así, **una fila de la base se convierte en la subclase correcta**.

**Baja lógica** (pregunta muy probable):
> **Definición:** en vez de **borrar** la fila (`DELETE`), se la **marca como dada de baja** (`baja = true`). Los datos quedan para historial y auditoría, pero ya no se muestran.

En ADA: `eliminar` ejecuta `UPDATE unidad SET baja = true WHERE id = ? AND NOT baja`, y **todas** las consultas filtran con `WHERE NOT u.baja`.

### Eje 12 — Genéricos (10 %)

**Definición:** los **genéricos** permiten escribir código que funciona con **cualquier tipo**, indicado entre `< >`, **sin perder el control de tipos**. Ejemplo conocido: `List<String>` es una lista que solo acepta textos.

**En ADA:**

1. **Repositorio genérico** (el ejemplo que pide la consigna):
```java
public interface RepositorioGenerico<T, ID> {
    T guardar(T entidad);
    Optional<T> buscarPorId(ID id);
    List<T> listarTodos();
    boolean eliminar(ID id);
}
```
`T` = el tipo de objeto, `ID` = el tipo de su identificador. Después se **parametriza**:
```java
public interface RepositorioVehiculos extends RepositorioGenerico<Vehiculo, Long> { ... }
```
O sea: "un repositorio de `Vehiculo` cuyo id es `Long`". Y le agrega métodos propios (`buscarPorMarca`, `existeNumeroSerie`).

2. **Método genérico con cota (bounded generic)**, en `MenuConsola`:
```java
private <E extends Enum<E> & Descriptible> E elegir(String titulo, Class<E> tipo, E actual)
```
Se lee: "este método sirve para **cualquier tipo E** que **sea un enum Y además implemente `Descriptible`**". Así, **un solo método** muestra el menú para elegir carrocería, cabina, tracción, estilo, transmisión… Usa `getEnumConstants()` para listar los valores y `getDescripcion()` para mostrarlos lindo.

3. `leerDato<T>` (eje 8) también es genérico: sirve para leer un `Integer`, un `BigDecimal`, un `String`…

**`Optional<T>`:** una "cajita" que puede tener un valor o estar vacía. Evita devolver `null`. Ej.: `buscarPorId` devuelve `Optional<Vehiculo>`, y el servicio hace `.orElseThrow(...)`: "dame el vehículo o lanzá la excepción".

### Eje 13 — Diagrama de clases UML (5 %)

**Definición:** **UML** es un lenguaje **gráfico** estándar para dibujar el diseño. El **diagrama de clases** muestra clases, atributos, métodos y relaciones (herencia con flecha de triángulo, implementación de interfaz con línea punteada).

**En ADA:** hay 4 diagramas en `docs/uml/`: `01-dominio` (Vehiculo y familia), `02-excepciones`, `03-capas` y `04-arquitectura`. Están hechos en Mermaid y fueron **verificados contra el código compilado**. Abrilos y practicá explicar el `01-dominio` señalando con el dedo.

### Eje 14 — Documentación del código (5 %)

- **JavaDoc:** comentarios especiales `/** ... */` arriba de clases y métodos, con etiquetas `@param` (parámetro), `@return` (qué devuelve) y `@throws` (qué excepción puede lanzar). Con ellos se genera un **sitio web de documentación**: está en `docs/javadoc/` (abrí `index.html`).
- **Comentarios por línea ("remarks"):** el código tiene comentarios casi en cada línea explicando qué hace.
- **Etiquetas entre corchetes:** comentarios como `// [Wrapper] unboxing...` que marcan **dónde se cumple cada concepto del TPI**. **Truco para el oral:** si te piden "mostrame dónde usaste wrappers", buscás `[Wrapper]` en el código.

---

## 6. Cómo arranca el programa

### Servidor web: `main.Main`

Cuando ejecutás `main.Main`, pasa esto, en orden:

1. **Crea la autenticación:** `new ServicioAutenticacion(new RepositorioCredencialesJdbc(), new AlmacenSesiones(...))`.
2. **Crea el servidor web** y le pasa todo lo que necesita, incluido `new ServicioStock(new RepositorioVehiculosJdbc(), new CatalogoVehiculosJdbc())`.
3. **Le "enchufa" los módulos:** el lanzador de la consola, el ABM de empleados, las marcas, las imágenes, el catálogo público y el **filtro de sesión** del /admin.
4. `servidor.iniciar()` lo pone a escuchar.
5. Registra un **shutdown hook** (código que corre al cerrar el programa) para apagar el servidor prolijamente.
6. Imprime la dirección para abrir en el navegador.

Datos del servidor:
- **Puerto:** sale de `SERVIDOR_PUERTO` en el `.env`; si no está, usa **8080**.
- **Solo escucha en la propia PC** (*loopback*, `127.0.0.1`). Nadie de afuera puede entrar.
- Atiende con **8 hilos** (puede atender hasta 8 pedidos a la vez).

> **Esto es la "Composition Root"**: el único lugar donde se crean y conectan las piezas. Es la inyección de dependencias hecha a mano.

### Consola: `consola.AppConsola`

1. Crea `SalidaSinTildes` para escribir en pantalla.
2. Crea **el mismo** `ServicioStock` con el **mismo** repositorio JDBC que usa la web.
3. Crea `MenuConsola` y llama a `ejecutar()`.
4. Si falta configuración en `.env`, muestra un mensaje y termina con `System.exit(1)`.

> Por eso consola y web ven **los mismos datos**: usan el mismo servicio y la misma base.

La consola también se puede abrir **desde un botón del /admin** (módulo "Menú consola"). Ese botón solo funciona en **Windows** y en la **misma PC** del servidor (`LanzadorConsolaWindows`).

---

## 7. Recorridos completos

Contar uno de estos recorridos de punta a punta **impresiona mucho** en un oral. Practicalo en voz alta.

### Recorrido A: alta de un vehículo desde la consola

1. El usuario elige **"2 Alta"** en `MenuConsola`.
2. Elige el tipo (auto, camioneta o moto) y `crearVehiculo` hace `new Automovil()` (o el que corresponda) con un `switch`.
3. Se piden los datos **uno por uno** con `leerDato(...)`. Cada uno se valida al instante (ej. el número de serie se valida con `validarNumeroSerie` y además se verifica que no exista). Si uno está mal, se re-pregunta **solo ese**.
4. Con todo cargado, se llama `servicio.registrar(vehiculo)`.
5. `ServicioStock.registrar`:
   - comprueba que el `id` sea `null` (es nuevo);
   - **normaliza** (ej. pasa el número de serie a mayúsculas);
   - llama `vehiculo.validar()` (**Template Method**: lo común y después lo propio);
   - verifica que el número de serie no esté repetido;
   - llama `repositorio.guardar(vehiculo)`.
6. `RepositorioVehiculosJdbc.guardar` abre una **transacción**, hace `INSERT` en `unidad` (recibe el `id` con `RETURNING`), hace `INSERT` en `automovil`, y **`commit`**. Si algo falla: **`rollback`** y `PersistenciaException`.
7. La consola muestra "✔". Si abrís el /admin o el catálogo público, **el vehículo ya está ahí**.

### Recorrido B: alta de un vehículo desde el /admin (web)

1. El navegador manda un **POST** a `/api/admin/vehiculos/alta` con los datos del formulario (formato `application/x-www-form-urlencoded`, **no JSON**; la respuesta sí es JSON).
2. Antes de llegar, pasa por **`FiltroSesion`**: si no tenés sesión iniciada, responde **401**.
3. `ManejadorApiAdmin` le pasa el pedido a `AbmVehiculosAdmin`.
4. `AbmVehiculosAdmin` crea la subclase correcta según el campo `tipo`, convierte los textos a `Integer`, `BigDecimal` y enums, y verifica que la marca y el modelo existan en el catálogo.
5. Llama al **mismo** `servicio.registrar(vehiculo)` del recorrido A. De ahí en adelante es **idéntico**.
6. Responde `201 {"ok":true,"numeroSerie":"..."}`, o el código de error que corresponda (400, 409, 500), según la tabla del eje 6.

> **Mensaje clave:** los pasos 5 y 6 del recorrido A son **el mismo código** que el paso 5 del B. **Eso es la arquitectura en capas funcionando.**

---

## 8. La web y la seguridad del /admin

### El frontend (lo que se ve)

- HTML + **Bootstrap 5** (librería de estilos) + **JavaScript** puro, sin React. Está en la carpeta `frontend/`.
- Estilo inspirado en meucci.com.ar, pero con textos e imágenes propios (Issues #14 y #25).
- **Frontoffice público** (sin login): la portada `/` con las **marcas habilitadas**, la página de cada marca `/marca?id=N` y el catálogo completo `/catalogo` con filtros.
- **Backoffice `/admin`** (con login): dashboard, ABM de automóviles, camionetas y motos, ABM de empleados, marcas y el botón de la consola.
- `api.js` es el **único** archivo JavaScript que habla con el servidor.

### Login, paso a paso

1. El usuario escribe usuario y contraseña. El navegador hace **POST** a `/api/admin/login`.
2. La contraseña se guarda en un `char[]` (no en `String`) y **se borra de la memoria** apenas se usa.
3. `ServicioAutenticacion.iniciarSesion` busca un administrador **activo** con ese usuario.
4. Compara la contraseña con el **hash** guardado (ver abajo).
5. Si está bien, crea una **sesión** y manda una **cookie** al navegador.
6. Si el usuario **no existe**, igual hace la comparación contra un **hash ficticio**. Así tarda lo mismo y un atacante **no puede adivinar qué usuarios existen** midiendo el tiempo de respuesta.

### Contraseñas: hash (`HashContrasena`)

- **Hash:** una función que convierte la contraseña en un texto ilegible **que no se puede revertir**. **Nunca guardamos la contraseña**, solo su hash. Para verificar, se calcula el hash de lo que escribís y se compara con el guardado.
- **Sal (salt):** 16 bytes **al azar** que se mezclan con la contraseña antes del hash. Así, dos personas con la misma contraseña tienen hashes distintos.
- **Algoritmo:** **PBKDF2 con HMAC-SHA256**, repetido **310.000 veces**. Repetirlo tantas veces lo hace **lento a propósito**, para que probar millones de contraseñas sea carísimo.
- Se guarda así: `pbkdf2_sha256$310000$<sal>$<hash>`.
- La comparación es de **tiempo constante** (`MessageDigest.isEqual`), para no dar pistas por el tiempo.

### Sesiones (`AlmacenSesiones`) y cookie (`CookieSesion`)

- **Sesión:** el servidor recuerda "este token pertenece al usuario X".
- **Token:** 32 bytes al azar (imposible de adivinar).
- Se guardan en un **`ConcurrentHashMap`**, porque el servidor tiene **8 hilos** y varios pueden tocar las sesiones a la vez. (Este es un buen ejemplo de **concurrencia** si te lo preguntan.)
- **Vencen tras 30 minutos sin uso.** Cada uso renueva el plazo (vencimiento "deslizante").
- La cookie se llama `ADA_SESION` y tiene:
  - `HttpOnly`: JavaScript **no puede leerla** (protege contra robo por scripts).
  - `SameSite=Strict`: otro sitio **no puede usarla** para hacer pedidos en tu nombre (protege contra el ataque CSRF).

### El guardia: `FiltroSesion`

Es un **filtro**: código que se ejecuta **antes** de cada pedido al `/admin` o a `/api/admin`.
- Si el pedido es el login o el logout, lo deja pasar.
- Si trae una cookie con sesión válida, lo deja pasar y anota quién es el usuario.
- Si no:
  - si es un pedido a la API, responde **401**;
  - si es una página, **redirige** (302) a `/admin/login`.

Además, el servidor **se niega a arrancar** si hay autenticación configurada pero falta el filtro. Es una protección contra un olvido.

---

## 9. La base de datos

- **PostgreSQL 17 dentro de Docker**, configurado en `docker-compose.yml`. Incluye **pgAdmin**, una página web para mirar la base.
- Los scripts de `db/init/` crean todo la primera vez:
  - `01_esquema_inicial.sql`: las tablas.
  - `02_marcas_vpic.sql`: las marcas.
  - `03_modelos_vpic.sql`: los modelos.
- **15 tablas**, en cuatro grupos:
  - **Catálogo:** `tipo_vehiculo`, `marca`, `marca_tipo_vehiculo`, `modelo`.
  - **Stock:** `unidad` (lo común) + `automovil`, `camioneta`, `motocicleta` (lo propio) + `imagen_unidad`.
  - **Personas:** `empleado`, `cliente`, `atencion`.
  - **Ventas y control:** `venta`, `certificado_venta`, `auditoria`.
- **La base también valida reglas** (doble barrera):
  - `CHECK`: condiciones; por ejemplo, que un valor no sea negativo.
  - `UNIQUE`: valores que no se repiten; por ejemplo, el número de serie (RN01).
  - **Claves foráneas**: no podés cargar un vehículo de un modelo que no existe.

  Así, aunque alguien cargue datos **por fuera** del programa (con SQL directo), los datos siguen siendo **consistentes**.
- **MER** (Modelo Entidad-Relación): el dibujo de las tablas y cómo se relacionan, con **cardinalidades**. Por ejemplo, "una marca tiene **muchos** modelos" (1 a N). Está en `docs/informe/mer.svg`.

**Pregunta posible:** *"Si la validación ya está en Java, ¿para qué la repetís en la base?"*
**Respuesta:** "Porque la base es la última defensa. Si alguien carga datos por SQL directo, o hay un error en el código, la base igual rechaza datos inválidos. Java da mensajes claros al usuario; la base garantiza la consistencia."

---

## 10. Las pruebas automáticas

- **Prueba automática:** código que **verifica** que otro código funciona. Se corre con `mvn test`.
- **JUnit 5:** la librería de pruebas. Cada prueba es un método con `@Test`.
- **318 pruebas en 29 clases**, todas pasando.
- **TDD / test-first (RED → GREEN → refactor):**
  1. **RED:** escribís la prueba **antes** del código. Falla, porque el código todavía no existe.
  2. **GREEN:** escribís el código **mínimo** para que pase.
  3. **Refactor:** lo mejorás sin romper la prueba.

**Tipos de prueba en ADA:**
- **Unitarias del servicio** (sin base de datos). `ServicioStockTest` usa **repositorios falsos en memoria** (`RepositorioEnMemoria`), posibles gracias a que el servicio depende de **interfaces**. Rápidas y sin Docker.
- **De integración con la base real.** Ej. `RepositorioVehiculosJdbcTest`:
  - Cada prueba trabaja dentro de una **transacción** que al final se **deshace (`rollback`)**, así **no ensucia la base**.
  - Si la base no está levantada, la prueba **se saltea** en vez de fallar.
- **HTTP contra el servidor real**, para la parte web.

**Pregunta posible:** *"¿Cómo probás el servicio sin base de datos?"*
**Respuesta:** "Como `ServicioStock` recibe un `RepositorioVehiculos`, que es una interfaz, en las pruebas le paso una implementación en memoria hecha con una lista. Es la ventaja de la inyección de dependencias."

---

## 11. La inteligencia artificial en el proyecto

> Esta parte te la van a preguntar seguro. Lo más importante para el oral: **la IA fue una herramienta dirigida por personas. Las decisiones las tomamos nosotros, y todo lo que hizo quedó verificado con pruebas.**

### 11.1 Definiciones previas

| Palabra | Qué significa, en simple |
|---|---|
| **IA generativa / LLM** | *Large Language Model*: un modelo entrenado con muchísimo texto que **genera** texto (y código) prediciendo qué viene después. Ejemplos: Claude, ChatGPT. |
| **Chatbot** | Un LLM con el que conversás. Solo **responde texto**. |
| **Agente** | Un LLM que además puede **hacer cosas**: leer archivos, editarlos, ejecutar comandos, correr pruebas. No solo "contesta": **actúa** sobre el proyecto. |
| **Prompt** | El pedido o instrucción que le das a la IA. |
| **Contexto** | Todo lo que la IA "tiene en la cabeza" en ese momento: tu pedido, los archivos que leyó, las reglas. Es **limitado**. |
| **Token** | Pedacito de texto (más o menos ¾ de una palabra). El contexto se mide en tokens. |
| **Compactación** | Cuando el contexto se llena, se **resume** la conversación y se pierden detalles. Por eso hace falta **memoria** externa. |
| **Sub-agente** | Un agente "ayudante" que el agente principal lanza para **una tarea puntual**, con su propio contexto. |
| **Orquestador** | El agente principal que **coordina**: decide qué hace él y qué delega en sub-agentes. |
| **MCP** | *Model Context Protocol*: un **"enchufe estándar"** para conectar herramientas externas a un agente (una memoria, documentación…). Un **servidor MCP** es una de esas herramientas. |
| **Hook** | Un comando que se ejecuta **automáticamente** en ciertos momentos (al empezar una sesión, al terminar una respuesta…). |
| **Skill** | Una **receta guardada** de pasos que el agente sigue cuando se la pide. |

### 11.2 Las herramientas, una por una

#### 1) Claude Code: el agente que programa
- **Qué es:** el programa de **Anthropic** que se usa desde la terminal. Es un **agente**: lee el código, edita archivos, ejecuta comandos y corre las pruebas.
- **Cómo sabe las reglas del proyecto:** lee el archivo **`CLAUDE.md`** de la raíz al empezar cada sesión. Ahí escribimos:
  - el stack (Java 17, Maven, PostgreSQL en Docker, sin frameworks);
  - "**preguntá antes de agregar cualquier dependencia**";
  - que la **Issue #1** es la fuente de verdad de las reglas;
  - "**una decisión pendiente (D##) la toma el usuario, no la tomes vos en el código**";
  - los nombres en español, las ramas y el formato de los commits.
- **Evidencia:** **22 commits** tienen la marca `Co-Authored-By: Claude...`, que indica que se hicieron con Claude Code. Los commits del núcleo POO de Javier (26 y 29/11) no la tienen.

#### 2) gentle-ai: el "director de orquesta"
- **Qué es:** un configurador que instala sobre Claude Code un **protocolo de trabajo** llamado **"Agent Teams Lite"**. Convierte al agente en un **orquestador**. El equipo también lo llamó "gentle-shell".
- **Su idea central:** "**pedido chico → lo hace directo; trabajo grande → usa ODD y lleva el seguimiento**".
- **Reglas principales:**
  - **Presupuesto de evidencia:** para entender algo, lee como mucho un lote chico de archivos. Si necesita más, lanza un **explorador** de solo lectura que le devuelve un **mapa** resumido.
  - **Escritores delegados:** lanza sub-agentes que escriben código **solo** si hay tareas independientes en paralelo o si su propio contexto se está llenando. Cada uno recibe la **lista exacta de archivos que puede tocar**.
  - **Verificador independiente:** solo cuando un cambio es de **alto riesgo**: datos irreversibles, **seguridad o contraseñas**, contratos públicos, concurrencia, instalación o dependencias, o algo que ninguna prueba detectaría. Cada cambio cierra con una línea `Risk: item N` o `Risk: none`.
  - **Control humano:** **no hace commits** si no se lo piden. **Push, Pull Request y merge los decide el humano.**
- **Sub-agentes revisores instalados** (en `.claude/agents/`):
  - 4 revisores por "lente": riesgo/seguridad, legibilidad, confiabilidad/pruebas y resiliencia.
  - un "refutador" que busca contradecir los hallazgos;
  - dos "jueces ciegos" que revisan en paralelo sin ver el trabajo del otro;
  - un agente que solo aplica los arreglos que los jueces confirmaron.
- **Hooks** (en `.claude/settings.json`): al empezar y al terminar cada respuesta se ejecuta la revisión de gentle-ai; con cada mensaje se actualiza el registro de skills.

#### 3) ODD (Organic Driven Development): el método de trabajo
Es el **flujo de 7 pasos** que el orquestador aplica a **cada pedido**:

| Paso | Nombre | Qué significa |
|---|---|---|
| 1 | **Autorizar** | ¿Me piden **cambiar** algo o solo **mirar/explicar**? Si solo es mirar, no toca nada. |
| 2 | **Explorar** | Leer el código y los requisitos **antes** de proponer. |
| 3 | **Resolver dudas** | Preguntar al humano **solo** las decisiones reales. |
| 4 | **Clasificar** | ¿Es **chica** (se entiende, poco riesgo, se puede retomar con el `git diff`) o **grande**? |
| 5 | **Registrar antes de escribir** | Si es grande, crear `odd/tasks/<funcionalidad>.md` y una copia en la memoria Engram. |
| 6 | **Implementar tarea por tarea** | Test-first: **RED → GREEN → refactor**. |
| 7 | **Cerrar** | Informar el resultado verificado y lo que quedó pendiente. |

**El documento ODD** (ejemplos reales: `odd/tasks/abm-empleados.md` y `odd/tasks/frontoffice-marcas.md`) tiene siempre:
- **Encabezado:** objetivo, rama, cómo se corren las pruebas.
- **`## Specs`:** requisitos numerados **S1, S2…** que **citan textualmente** lo que pidió el usuario. Ej. S1: *"En el modulo de vendedores agregar el boton agregar y tabla de vendedores."*
- **`## Tasks`:** tareas **T1, T2…** con su estado y su evidencia (cuántas pruebas pasaron).
- **`## Log`:** **L1** es el pedido original **palabra por palabra**. Después se agregan correcciones y decisiones.

**¿Para qué sirve citar textual?** Para que la IA **no "interprete"** ni invente requisitos, y para que cualquiera (o una sesión nueva) pueda retomar sabiendo **exactamente** qué se pidió.

**Ejemplo real de que funcionó** (muy bueno para contar en el oral):
- En el ABM de empleados, el **verificador independiente** (lanzado porque tocaba **credenciales**, que es alto riesgo) encontró un **error real**. La protección "un administrador no puede deshabilitarse a sí mismo" se podía **eludir**: primero se cambiaba el nombre de usuario y después se deshabilitaba.
- **Se corrigió** impidiendo que el administrador conectado cambie su propio usuario, y se agregó una **prueba de regresión** para que no vuelva a pasar: `elAdministradorConectadoNoPuedeRenombrarseParaDespuesDeshabilitarse`.
- En el frontoffice, el verificador detectó que se estaban **reutilizando títulos de Meucci**. Se reemplazaron por títulos propios.

#### 4) Engram: la memoria
- **Problema:** la IA **olvida** todo entre una sesión y otra, y cuando el contexto se compacta.
- **Solución:** **Engram** es un **servidor MCP de memoria persistente**. El agente **guarda** decisiones, descubrimientos y los documentos ODD, y los **recupera** en la sesión siguiente.
- Configuración: `.claude/mcp/engram.json`. La carpeta local `.engram/` **no se sube** a GitHub.
- Para retomar una tarea: `mem_context` (qué hay) → `mem_search` (buscar) → `mem_get_observation` (leer completo) → leer el archivo `odd/tasks/...`.
- En el proyecto guardó, por ejemplo, las memorias "ABM de empleados — feature document" y "Front office + alta de marcas — feature document".

#### 5) RDD (receipt-driven development): revisión con "recibos"
- Mecanismo de **revisión** de gentle-ai. Después de un cambio, evalúa el riesgo: bajo, medio o alto.
- Si es **alto**, y con **permiso del humano**, arranca una revisión con los revisores por "lentes", un refutador y como máximo **una** corrección.
- **La revisión no autoriza** commits ni PRs: eso sigue siendo decisión humana.
- **Honestidad para el oral:** el mecanismo estaba instalado y activo, pero en el repositorio **no hay evidencia de una revisión RDD completa**. La verificación efectiva se hizo con los **verificadores independientes** de ODD.

#### 6) Skills y Context7
- **Skill `/issue <N>`** (`.claude/skills/issue/SKILL.md`). Cuando escribís `/issue 13`, el agente:
  1. lee la Issue #13;
  2. lee la Issue #1 y **copia textual** las reglas RN y decisiones D que la Issue cita;
  3. revisa bloqueos y **pregunta** si falta una decisión;
  4. crea la rama `<nombre>/<tema>` desde `dev`;
  5. resume el plan y **espera confirmación**.

  Solo se ejecuta cuando **el humano** la invoca: la IA no puede llamarla sola.
- **Context7:** servidor MCP que da **documentación actualizada** de librerías, para que la IA no use información vieja de su entrenamiento.

#### 7) OpenCode
Otro agente de terminal que el equipo también usó. **No deja configuración** en el repositorio, así que no hay detalles documentados.

### 11.3 Cómo funcionó todo junto (contalo como una historia)

1. **Los humanos planifican en GitHub.** Escribimos las reglas (RN01–RN32) y las decisiones (D01–D31) en la **Issue #1**, y dividimos el trabajo en Issues (#2 en adelante).
2. **Empieza una tarea.** Con `/issue <N>`, Claude Code lee la Issue, sus reglas y bloqueos, y crea la rama.
3. **El orquestador clasifica.** Si es chico lo hace directo. Si es grande crea el documento ODD (Specs con nuestras palabras textuales, Tasks y Log) y lo guarda en Engram.
4. **Implementa con pruebas primero:** RED → GREEN → refactor, con `mvn test`.
5. **Si el cambio es riesgoso** (contraseñas, subida de archivos), lanza un **verificador independiente**. Encontró errores reales, que se corrigieron con pruebas.
6. **Los humanos deciden la entrega:** hacemos los commits (Conventional Commits con `#N`), el push, los Pull Requests `<nombre>/<tema> → dev → main` y los merges.
7. **Memoria:** Engram guarda lo importante para retomar otro día sin volver a explicar todo.

### 11.4 Uso responsable (la parte que más valoran)

- **Las decisiones fueron humanas:** las reglas y decisiones de diseño las definimos nosotros. El `CLAUDE.md` le **prohíbe** a la IA tomar una decisión pendiente.
- **Nada se dio por terminado sin pruebas:** 318 pruebas, 0 fallos.
- **Verificación independiente** en lo riesgoso, con errores reales encontrados y corregidos.
- **Trazabilidad:** los documentos ODD guardan nuestros pedidos textuales y los commits declaran la coautoría de la IA.
- **Entendimiento:** el código está comentado línea por línea y con etiquetas del TPI, para que **podamos explicarlo nosotros**.

**Pregunta posible (y picante):** *"¿Entonces el código lo hizo la IA?"*
**Respuesta sugerida:** "La IA fue una herramienta, como un compañero muy rápido al que hay que dirigir y controlar. Nosotros definimos las reglas de negocio y las decisiones de diseño en la Issue #1, le pusimos límites en el `CLAUDE.md`, revisamos y fusionamos cada Pull Request, y exigimos pruebas automáticas para cada cambio. Parte del núcleo de POO lo escribimos sin IA. Y el código está documentado línea por línea justamente para que podamos explicar cada concepto, como estoy haciendo ahora."

---

## 12. Preguntas difíciles que te pueden hacer

**¿Qué es el polimorfismo? Mostrame un ejemplo en tu código.**
→ Tratar objetos distintos con el mismo tipo y que cada uno responda a su manera. En `ServicioStock` hay una `List<Vehiculo>` con autos, camionetas y motos. Al llamar `getTipo()` o `toString()`, cada objeto ejecuta su propia versión. Java elige en tiempo de ejecución (enlace dinámico).

**¿Qué es sobrecarga y en qué se diferencia de sobreescritura?**
→ **Sobrecarga** (*overload*): mismo nombre de método con **distintos parámetros**, en la misma clase. Ej.: `VehiculoNoEncontradoException` tiene dos constructores, uno con `Long id` y otro con `String numeroSerie`. **Sobreescritura** (*override*): la hija **reemplaza** un método del padre con la **misma firma**. Ej.: `getDetalleTipo()`.

**¿Qué hace `final`?**
→ En un método, impide que las hijas lo sobreescriban (ej. `validar()`). En una clase, impide heredarla (ej. `RepositorioVehiculosJdbc`, `ConexionBaseDatos`). En un atributo, no se puede cambiar después de asignado (ej. los atributos de los enums).

**¿Qué es `static`?**
→ Pertenece a la **clase**, no a cada objeto. Ej.: `Vehiculo.validarAnio(...)` se puede llamar sin crear un vehículo; por eso la consola lo usa para validar campo por campo.

**¿Qué es la inyección SQL y cómo la evitaste?**
→ Cuando un atacante escribe código SQL dentro de un campo de texto para que la base lo ejecute. Se evita con `PreparedStatement` y parámetros `?`: el valor se manda **separado** de la consulta y nunca se interpreta como SQL.

**¿Por qué `BigDecimal` para el precio?**
→ Porque `double` tiene errores de redondeo con decimales, y con dinero no se puede perder ni un centavo. `BigDecimal` es exacto.

**¿Qué pasa si se corta la base a mitad de un alta?**
→ El alta está en una transacción. Si falla entre el insert en `unidad` y el insert en `automovil`, se hace `rollback` y no queda nada a medias. La `SQLException` se envuelve en `PersistenciaException`, y la consola o la web muestran un error genérico (500 en la web).

**¿Por qué baja lógica y no borrar?**
→ Para conservar el historial (ventas, auditoría) y no romper relaciones con otras tablas. Se marca `baja = true` y todas las consultas filtran `NOT baja`.

**¿Por qué no usaron Spring?**
→ Por decisión del equipo (D03a, D03b, D04): Java "puro" para aplicar **a mano** cada concepto de la materia. Spring haría automáticamente la inyección de dependencias, el ruteo web y el mapeo a la base. Nosotros los escribimos explícitamente (ej. la Composition Root en `Main`).

**¿Qué es `Optional`?**
→ Una caja que puede tener un valor o estar vacía. Evita los `null` y los `NullPointerException`. `buscarPorId` devuelve `Optional<Vehiculo>`, y el servicio hace `orElseThrow` para lanzar `VehiculoNoEncontradoException`.

**¿Qué es una interfaz funcional y una lambda?**
→ Interfaz funcional: una interfaz con **un solo método** (marcada `@FunctionalInterface`), como `Regla<T>` o `FuenteConexiones`. Lambda: una función corta y anónima que la implementa, ej. `serie -> vehiculo.validarNumeroSerie(serie)`. `Clase::metodo` es una **referencia a método**: otra forma corta de lo mismo.

**¿Qué pasa con varios usuarios a la vez en la web?**
→ El servidor usa 8 hilos. Por eso las sesiones se guardan en un `ConcurrentHashMap`, que es seguro para acceso concurrente. Además, cada operación abre su propia conexión a la base.

**¿Qué falta o qué mejorarían?** (mostrar honestidad suma)
→ Los módulos de Clientes, Ventas, Resumen y Auditoría del /admin todavía dicen "Próximamente": las tablas existen, pero falta el código Java. La regla RN18 dice que el catálogo público debería mostrar también las unidades **reservadas** con una leyenda, y hoy solo muestra las disponibles. El botón de consola solo funciona en Windows. Y una sesión de un administrador deshabilitado sigue válida hasta que vencen sus 30 minutos.

**¿Cómo organizaron el trabajo en equipo?**
→ GitHub: la Issue #1 con las reglas y decisiones, Issues como unidades de trabajo, ramas `<nombre>/<tema>` que salen de `dev`, Pull Request a `dev` y después `dev` a `main`. Commits con **Conventional Commits** (`feat:`, `fix:`, `docs:`…) que mencionan la Issue `#N`.

---

## 13. Machete final

**Una frase por concepto:**

- **Clase abstracta:** `Vehiculo`, no se instancia, obliga a las hijas con `getTipo()`, `getDetalleTipo()` y `validarDatosPropios()`.
- **Herencia:** `Automovil`, `Camioneta` y `Motocicleta` `extends Vehiculo`.
- **Polimorfismo:** `List<Vehiculo>` + `toString()`/`getTipo()` → cada uno responde a su manera.
- **Template Method:** `validar()` es `final`, valida lo común y llama a `validarDatosPropios()`. Hook: `validarFormatoNumeroSerie` (VIN en auto y camioneta, no en moto).
- **Interfaces:** `Comercializable` (precio, está a la venta) y `Descriptible` (descripción de los enums). Además, repositorios como interfaces para la inyección de dependencias.
- **Enums:** 9, con atributos y constructor. `TipoVehiculo(id, descripcion)` y `desdeId`.
- **Excepciones:** `ExcepcionNegocio` **checked** (errores esperables del usuario). `PersistenciaException` **unchecked** (falla de la base). Consola: "⚠". Web: 400/404/409/500.
- **Consola:** `leerDato` genérico re-pregunta **solo el campo inválido**.
- **Wrappers:** `Integer`/`Long`/`BigDecimal` porque `null` = "no cargado". `BigDecimal` = dinero exacto.
- **Colecciones:** `List`, `EnumMap` (resumen por tipo con `merge`), `ConcurrentHashMap` (sesiones).
- **equals/hashCode:** misma clase + mismo número de serie. Contrato: si son iguales, mismo hash.
- **Persistencia:** PostgreSQL en Docker, JDBC puro, `PreparedStatement`, transacciones (`commit`/`rollback`), tabla `unidad` + tabla por subtipo, baja lógica.
- **Genéricos:** `RepositorioGenerico<T, ID>` → `RepositorioVehiculos extends RepositorioGenerico<Vehiculo, Long>`. `<E extends Enum<E> & Descriptible>`.
- **Capas:** consola/web → `ServicioStock` → repositorio (interfaz) → JDBC → PostgreSQL. `Main` es la Composition Root.
- **Seguridad:** PBKDF2-SHA256 con 310.000 iteraciones y sal. Cookie `HttpOnly` + `SameSite=Strict`. Sesión de 30 min. `FiltroSesion`. Solo escucha en la propia PC.
- **Pruebas:** 318 con JUnit 5. Repositorios falsos en memoria para el servicio. Rollback para las pruebas con base.
- **IA:** Claude Code (agente) + gentle-ai (orquestador "Agent Teams Lite") + ODD (7 pasos, Specs textuales, test-first) + Engram (memoria MCP) + verificadores independientes en lo riesgoso + skill `/issue` + Context7. **Decisiones humanas, todo verificado con pruebas.**

**Antes del oral, practicá en voz alta:**
1. Explicar el diagrama `docs/uml/01-dominio.svg` señalando herencia e interfaces.
2. Contar el **Recorrido A** (alta por consola) de punta a punta.
3. Responder "¿por qué una excepción checked y otra unchecked?".
4. Responder "¿la IA hizo el código?" con la respuesta de la sección 11.4.
5. Abrir `src/modelo/Vehiculo.java` y mostrar `validar()`, `equals()` y `hashCode()`.

¡Éxitos! 💪
