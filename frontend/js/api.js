/*
 * ADA Concesionaria - API client.
 * This is the ONLY file that talks to the backend with fetch (Issue #24).
 * It holds no business logic: RN validations, prices and commissions live
 * in the Java backend.
 */
(function () {
  "use strict";

  // GET /api/salud -> parsed JSON body (e.g. {"estado":"ok"}).
  async function salud() {
    const respuesta = await fetch("/api/salud", {
      method: "GET",
      headers: { Accept: "application/json" },
      credentials: "same-origin"
    });
    if (!respuesta.ok) {
      throw new Error("HTTP " + respuesta.status);
    }
    return respuesta.json();
  }

  // POST /api/admin/login (form-urlencoded) -> {ok, status}.
  async function iniciarSesion(usuario, contrasena) {
    const respuesta = await fetch("/api/admin/login", {
      method: "POST",
      body: new URLSearchParams({ usuario: usuario, contrasena: contrasena }),
      credentials: "same-origin"
    });
    return { ok: respuesta.ok, status: respuesta.status };
  }

  // POST /api/admin/logout -> {ok, status}.
  async function cerrarSesion() {
    const respuesta = await fetch("/api/admin/logout", {
      method: "POST",
      credentials: "same-origin"
    });
    return { ok: respuesta.ok, status: respuesta.status };
  }

  // Shared GET for authenticated /api/admin/* endpoints -> parsed JSON body.
  // A 401 means the admin session expired: redirect to the login page here,
  // centrally, and throw an error flagged with sesionVencida so callers can
  // skip their own error message while the browser navigates away.
  async function obtenerJsonAdmin(ruta) {
    const respuesta = await fetch(ruta, {
      method: "GET",
      headers: { Accept: "application/json" },
      credentials: "same-origin"
    });
    if (respuesta.status === 401) {
      window.location.href = "/admin/login";
      const error = new Error("HTTP 401");
      error.sesionVencida = true;
      throw error;
    }
    if (!respuesta.ok) {
      throw new Error("HTTP " + respuesta.status);
    }
    return respuesta.json();
  }

  // GET /api/admin/sesion -> {"usuario": "..."} of the current session.
  function sesion() {
    return obtenerJsonAdmin("/api/admin/sesion");
  }

  // GET /api/admin/dashboard -> {"unidadesDisponibles": n, "unidadesReservadas": n,
  // "unidadesVendidas": n, "ventasConfirmadas": n, "clientes": n, "empleados": n}.
  function dashboard() {
    return obtenerJsonAdmin("/api/admin/dashboard");
  }

  // GET /api/admin/marcas -> [{"id": n, "makeIdVpic": n|null, "nombre": "...",
  // "tipos": ["AUTOMOVIL", ...], "habilitada": bool, "baja": bool,
  // "logoRuta": "/img/marcas/<uuid>.<ext>"|null}], ordered by name.
  function marcas() {
    return obtenerJsonAdmin("/api/admin/marcas");
  }

  // GET /api/admin/tipos-vehiculo -> [{"id": n, "nombre": "AUTOMOVIL", "tipoVpic": "car"|null,
  // "marcas": n, "modelos": n}], ordered by id.
  function tiposVehiculo() {
    return obtenerJsonAdmin("/api/admin/tipos-vehiculo");
  }

  // GET /api/admin/modelos -> [{"id": n, "modelIdVpic": n|null, "nombre": "...",
  // "marca": "...", "tipo": "AUTOMOVIL", "baja": bool}], ordered by brand and model.
  function modelos() {
    return obtenerJsonAdmin("/api/admin/modelos");
  }

  // GET /api/admin/vehiculos?tipo=AUTOMOVIL|CAMIONETA|MOTOCICLETA -> active vehicles of the
  // type: [{"numeroSerie": "...", "marca": "...", "modelo": "...", "anio": n,
  // "color": "...", "condicion": "Nueva", "kilometraje": n, "precio": n,
  // "estado": "Disponible", "transmision": "Mecánica", ...type fields}], where the type
  // fields are carroceria (automóvil), cabina and traccion (camioneta) or estilo and
  // cilindrada (motocicleta). Enum values come as their descriptions ("Sedán", "4x4").
  function vehiculos(tipo) {
    return obtenerJsonAdmin("/api/admin/vehiculos?tipo=" + encodeURIComponent(tipo));
  }

  // GET /api/admin/condiciones -> [{"codigo": "NUEVA", "descripcion": "Nueva",
  // "reglaKilometraje": "0 km", "vehiculos": n}, ...], one per unit condition (S12),
  // where vehiculos counts the active vehicles with that condition.
  function condiciones() {
    return obtenerJsonAdmin("/api/admin/condiciones");
  }

  // GET /api/admin/estados -> [{"codigo": "DISPONIBLE", "descripcion": "Disponible",
  // "vehiculos": n}, ...], one per unit state (S13), where vehiculos counts the active
  // vehicles in that state.
  function estados() {
    return obtenerJsonAdmin("/api/admin/estados");
  }

  // POST /api/admin/consola -> {ok, status, error}. Opens the TFI console menu in a
  // terminal window of the server PC. error is the backend message ("error" field)
  // or null. A 401 redirects to the login page like the other admin calls.
  async function abrirMenuConsola() {
    const respuesta = await fetch("/api/admin/consola", {
      method: "POST",
      headers: { Accept: "application/json" },
      credentials: "same-origin"
    });
    if (respuesta.status === 401) {
      window.location.href = "/admin/login";
      const error = new Error("HTTP 401");
      error.sesionVencida = true;
      throw error;
    }
    let datos = null;
    try {
      datos = await respuesta.json();
    } catch (error) {
      // Body is not JSON: only the status is reported.
    }
    return {
      ok: respuesta.ok,
      status: respuesta.status,
      error: datos && typeof datos.error === "string" ? datos.error : null
    };
  }

  // Vehicle alta / edición / visualización (AbmVehiculosAdmin). A vehicle is always picked by
  // its serial number (VIN or frame number); the internal id never reaches the browser.

  // GET /api/admin/vehiculos/opciones?tipo= -> {"marcas": [{"id", "nombre"}],
  // "condiciones" | "estados" | "transmisiones" | type choices: [{"codigo", "descripcion"}]}.
  function opcionesVehiculo(tipo) {
    return obtenerJsonAdmin("/api/admin/vehiculos/opciones?tipo=" + encodeURIComponent(tipo));
  }

  // GET /api/admin/vehiculos/modelos?tipo=&marcaId= -> [{"id", "nombre"}].
  function modelosVehiculo(tipo, marcaId) {
    return obtenerJsonAdmin("/api/admin/vehiculos/modelos?tipo=" + encodeURIComponent(tipo)
      + "&marcaId=" + encodeURIComponent(marcaId));
  }

  // GET /api/admin/vehiculos/detalle?numeroSerie= -> one vehicle, each choice as its
  // description ("estado": "Disponible") and its code ("estadoCodigo": "DISPONIBLE").
  function detalleVehiculo(numeroSerie) {
    return obtenerJsonAdmin("/api/admin/vehiculos/detalle?numeroSerie=" + encodeURIComponent(numeroSerie));
  }

  // Shared form POST of the admin altas and ediciones (vehicles, employees) -> {ok, status, error, campo}.
  // error and campo come from the backend ({"error", "campo"}) or are null.
  async function enviarFormularioAdmin(ruta, campos) {
    const respuesta = await fetch(ruta, {
      method: "POST",
      headers: { Accept: "application/json" },
      body: new URLSearchParams(campos),
      credentials: "same-origin"
    });
    return resultadoAdmin(respuesta);
  }

  // Shared image upload of the admin (brand logos, vehicle web images): the File goes as the raw
  // request body. The server checks the format by its content, never by this Content-Type.
  // -> {ok, status, error, campo, datos}, datos being the parsed JSON answer (or null).
  async function enviarImagenAdmin(ruta, archivo) {
    const respuesta = await fetch(ruta, {
      method: "POST",
      headers: { Accept: "application/json", "Content-Type": archivo.type || "application/octet-stream" },
      body: archivo,
      credentials: "same-origin"
    });
    return resultadoAdmin(respuesta);
  }

  // Reads the answer of an admin POST. A 401 redirects to the login page like the other admin calls.
  async function resultadoAdmin(respuesta) {
    if (respuesta.status === 401) {
      window.location.href = "/admin/login";
      const error = new Error("HTTP 401");
      error.sesionVencida = true;
      throw error;
    }
    let datos = null;
    try {
      datos = await respuesta.json();
    } catch (error) {
      // Body is not JSON: only the status is reported.
    }
    return {
      ok: respuesta.ok,
      status: respuesta.status,
      error: datos && typeof datos.error === "string" ? datos.error : null,
      campo: datos && typeof datos.campo === "string" ? datos.campo : null,
      datos: datos
    };
  }

  // POST /api/admin/vehiculos/alta (form fields of the new vehicle, with tipo).
  function altaVehiculo(campos) {
    return enviarFormularioAdmin("/api/admin/vehiculos/alta", campos);
  }

  // POST /api/admin/vehiculos/editar (numeroSerie picks the vehicle and cannot change).
  function editarVehiculo(campos) {
    return enviarFormularioAdmin("/api/admin/vehiculos/editar", campos);
  }

  // POST /api/admin/vehiculos/imagen?numeroSerie= (raw image body: PNG, JPG, WEBP, GIF, BMP or
  // AVIF, at most 2 MB) -> {ok, status, error, campo, datos: {"ok", "numeroSerie", "imagen"}}.
  // The web image of the vehicle (S7); it replaces the previous one.
  function subirImagenVehiculo(numeroSerie, archivo) {
    return enviarImagenAdmin("/api/admin/vehiculos/imagen?numeroSerie=" + encodeURIComponent(numeroSerie), archivo);
  }

  // Brands shown in the front office (AbmMarcasAdmin, S3, S4).

  // POST /api/admin/marcas/habilitar?id= (raw logo body) -> {ok, status, error, campo,
  // datos: {"ok", "id", "logoRuta"}}. Enables the brand with its logo.
  function habilitarMarca(id, archivo) {
    return enviarImagenAdmin("/api/admin/marcas/habilitar?id=" + encodeURIComponent(id), archivo);
  }

  // POST /api/admin/marcas/logo?id= (raw logo body) -> same as habilitarMarca(); only for an
  // enabled brand.
  function cambiarLogoMarca(id, archivo) {
    return enviarImagenAdmin("/api/admin/marcas/logo?id=" + encodeURIComponent(id), archivo);
  }

  // POST /api/admin/marcas/deshabilitar (form field id) -> {ok, status, error, campo}. Hides the
  // brand from the front office; it keeps its logo and is not deleted.
  function deshabilitarMarca(id) {
    return enviarFormularioAdmin("/api/admin/marcas/deshabilitar", { id: String(id) });
  }

  // Employees (AbmEmpleadosAdmin), always picked by legajo; never the internal id nor a hash.

  // GET /api/admin/empleados[?funcion=VENTA|ADMINISTRATIVA] -> [{"legajo", "nombre", "apellido",
  // "funcion": "Vendedor", "funcionCodigo": "VENTA", "nombreUsuario", "habilitado", "estado"}].
  // An empty funcion lists every employee.
  function empleados(funcion) {
    return obtenerJsonAdmin("/api/admin/empleados" + (funcion ? "?funcion=" + encodeURIComponent(funcion) : ""));
  }

  // GET /api/admin/empleados/detalle?legajo= -> one employee, same fields as empleados().
  function detalleEmpleado(legajo) {
    return obtenerJsonAdmin("/api/admin/empleados/detalle?legajo=" + encodeURIComponent(legajo));
  }

  // POST /api/admin/empleados/alta (legajo, nombre, apellido, funcion and, for an
  // administrator, nombreUsuario, contrasena, confirmacion) -> {ok, status, error, campo}.
  function altaEmpleado(campos) {
    return enviarFormularioAdmin("/api/admin/empleados/alta", campos);
  }

  // POST /api/admin/empleados/editar (same fields plus habilitado "true" | "false"; the legajo
  // picks the employee and cannot change; an empty password keeps the current one).
  function editarEmpleado(campos) {
    return enviarFormularioAdmin("/api/admin/empleados/editar", campos);
  }

  // Shared GET for the public front office endpoints (/api/publico/*): no session
  // and no login redirect. The error carries the HTTP status so a page can tell
  // "not found" (404) apart from other failures.
  async function obtenerJsonPublico(ruta) {
    const respuesta = await fetch(ruta, {
      method: "GET",
      headers: { Accept: "application/json" },
      credentials: "same-origin"
    });
    if (!respuesta.ok) {
      const error = new Error("HTTP " + respuesta.status);
      error.status = respuesta.status;
      throw error;
    }
    return respuesta.json();
  }

  // GET /api/publico/marcas -> [{"id": n, "nombre": "...", "logo": "/img/marcas/<uuid>.<ext>"}],
  // only the brands enabled from the admin (S2), ordered by name.
  function marcasPublicas() {
    return obtenerJsonPublico("/api/publico/marcas");
  }

  // GET /api/publico/vehiculos?marca=<id> -> {"marca": {"id", "nombre", "logo"},
  // "vehiculos": [{"tipo": "AUTOMOVIL", "tipoDescripcion": "Automóvil", "modelo", "anio",
  // "color", "condicion": "Nueva", "condicionCodigo": "NUEVA", "kilometraje", "precio",
  // "transmision", ...type fields (carroceria | cabina, traccion | estilo, cilindrada),
  // "imagen": "/img/vehiculos/<uuid>.<ext>" | null}]}: the available units of an enabled
  // brand (S6). Throws with status 404 when the brand is unknown or not enabled.
  function vehiculosDeMarca(marcaId) {
    return obtenerJsonPublico("/api/publico/vehiculos?marca=" + encodeURIComponent(marcaId));
  }

  // GET /api/publico/catalogo -> {"vehiculos": [...]}: the available units of every enabled
  // brand (L6), ordered by brand, model and year, with the same fields as vehiculosDeMarca.
  // In both endpoints every vehicle also carries its brand as "marcaId" and "marca" (name).
  function catalogoPublico() {
    return obtenerJsonPublico("/api/publico/catalogo");
  }

  window.Api = Object.freeze({
    salud: salud,
    marcasPublicas: marcasPublicas,
    vehiculosDeMarca: vehiculosDeMarca,
    catalogoPublico: catalogoPublico,
    iniciarSesion: iniciarSesion,
    cerrarSesion: cerrarSesion,
    sesion: sesion,
    dashboard: dashboard,
    marcas: marcas,
    tiposVehiculo: tiposVehiculo,
    modelos: modelos,
    vehiculos: vehiculos,
    condiciones: condiciones,
    estados: estados,
    opcionesVehiculo: opcionesVehiculo,
    modelosVehiculo: modelosVehiculo,
    detalleVehiculo: detalleVehiculo,
    altaVehiculo: altaVehiculo,
    editarVehiculo: editarVehiculo,
    subirImagenVehiculo: subirImagenVehiculo,
    habilitarMarca: habilitarMarca,
    cambiarLogoMarca: cambiarLogoMarca,
    deshabilitarMarca: deshabilitarMarca,
    empleados: empleados,
    detalleEmpleado: detalleEmpleado,
    altaEmpleado: altaEmpleado,
    editarEmpleado: editarEmpleado,
    abrirMenuConsola: abrirMenuConsola
  });
})();
