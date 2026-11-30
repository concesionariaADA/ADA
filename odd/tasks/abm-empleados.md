# ABM de empleados (Vendedores, Administrativos, Empleados)

Objective: alta, edición (habilitar/deshabilitar por baja lógica) y visualización de empleados por legajo en /admin.
Branch: amaro/programacion (no commits unless the user asks). Delivery: ask-on-risk. Test runner: `mvn -q test` (JUnit 5).

## Specs

- **S1 — Vendedores.** "En el modulo de vendedores agregar el boton agregar y tabla de vendedores." The page lists only employees with función VENTA, with a green "+ AGREGAR" button above the table on the right (same as vehicles) that opens the alta form with CANCELAR / ACEPTAR; new employees there get función VENTA.
- **S2 — Administrativos.** "En el modulo de administrador boton agregar y tabla de administradores." Same as S1 for función ADMINISTRATIVA. An administrador needs usuario, contraseña and confirmación (the database requires credentials for ADMINISTRATIVA; minimum 8 characters, same as the existing console command).
- **S3 — Empleados.** "empleados trae tabla de los dos y agregar formulario" — a new page listing both funciones with a Función column; its form lets the user choose the función: "el tipo de función dentro de empleado el cual puede ser vendor o administrador" (VENTA shown as "Vendedor", ADMINISTRATIVA as "Administrador").
- **S4 — Acción.** "columna accion con la tuerca con su respectiva baja logica que se controla con edicion para habilitar y desbilitar y ver que trae los datos del empleado." The gear lists Visualizar (separate read-only modal with the employee's data) and Editar. No delete button.
- **S5 — Habilitar/deshabilitar.** "habilitar y desabilitar lo va a seguir controlando la baja logica, solo cambia el titulo visualmente" — the edit form has Habilitado / Deshabilitado, stored in `empleado.baja` (Deshabilitado = baja true). Disabled employees stay listed with a "Deshabilitado" badge.
- **S6 — Legajo.** "por codigo de recupera por legajo, el numero de legajo no se puede editar ni repetir." Lookup by legajo; shown read-only in the edit; a repeated legajo is rejected (RN21).
- **S7 — Credenciales.** "para eso exite el administrado que va a dar de alta a los emppleados." Vendedores have no usuario/contraseña (D05); only an administrador, logged in to /admin, manages employees.
- **S8 — Persistencia.** Every alta/edición is saved in the `empleado` table; the internal id is never sent to the browser.
- Assumption (A1): on edit, an administrador's contraseña may be left empty to keep the current one; usuario stays editable and unique.
- Assumption (A2): the logged-in administrador cannot disable themself, change their own función or change their own usuario (it would lock them out of /admin).

## Tasks

| ID | Specs | Route | Status | Evidence |
|----|-------|-------|--------|----------|
| T1 | S5-S8, A1, A2 | inline | done | RED: page/script tests failed before T2; GREEN: ServicioEmpleadosTest 13, RepositorioEmpleadosJdbcTest 5 (real DB, rolled back), AbmEmpleadosAdminTest 15 |
| T2 | S1-S4 | inline | done | `mvn -q test`: 264 run, 0 failures; headless Chrome on empleados.html with a fake Api: alta admin/vendedor, error keeps ACEPTAR reachable, Visualizar, Editar → Deshabilitado |
| T3 | all | verifier (risk item 2: credentials) | done | verifier: S1-S6, S8 PASS, S7 PARTIAL (blocker B1); after the fix `mvn -q test`: 265 run, 0 failures, regression test `elAdministradorConectadoNoPuedeRenombrarseParaDespuesDeshabilitarse` GREEN |

- T1: domain + JDBC repository + service + `/api/admin/empleados` endpoints, with tests.
- T2: api.js calls, shared `empleados-admin.js`, the three pages and the menu entry, with page tests and a headless-browser check.
- T3: independent verification of the whole feature (passwords and auth).

## Log

- L1 (2026-11-29, user, verbatim): "quiero la abm que en el modulo de vendedoros alguien que en vehiculo debe tener agregar con formulario y numero de legado para el vendedor sera el que recupere la edición y la habilitar y desabilitar vendedor, también agregar el tipo de función dentro de empleado el cual puede ser vendor o administrador"
- L2 (2026-11-29, user answers, verbatim): "habilitar y desabilitar lo va a seguir controlando la baja logica, solo cambia el titulo visualmente" / "Solo vendedores" / "para eso exite el administrado que va a dar de alta a los emppleados. En el modulo de vendedores agregar el boton agregar y tabla de vendedores. En el modulo de administrador boton agregar y tabla de administradores, y empleados trae tabla de los dos y agregar formulario y columna accion con la tuerca con su respectiva baja logica que se controla con edicion para habilitar y desbilitar y ver que trae los datos del empleado." / "por codigo de recupera por legajo, el numero de legajo no se puede editar ni repetir."
- L4 (verifier, B1): the self-lockout guard compared the row's usuario with the session's; renaming oneself first let a second edit disable or demote oneself. Fix: the logged-in administrador cannot change their own usuario (ServicioEmpleados.modificar), with a regression test. Open notes, not fixed: an already-open session of a disabled admin stays valid until it expires (30 min of inactivity); legajo and usuario uniqueness is case-sensitive.
- L3: existing schema `empleado` (db/init/01_esquema_inicial.sql:150-167) already has legajo UNIQUE, funcion CHECK (VENTA, ADMINISTRATIVA), baja, and the credentials checks; no schema change needed. Login only accepts ADMINISTRATIVA with baja = false (RepositorioCredencialesJdbc).
