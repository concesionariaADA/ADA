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
  // "tipos": ["AUTOMOVIL", ...], "habilitada": bool, "baja": bool}], ordered by name.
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

  window.Api = Object.freeze({
    salud: salud,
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
    abrirMenuConsola: abrirMenuConsola
  });
})();
