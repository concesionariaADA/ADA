/*
 * Backoffice employee pages (EMPLEADOS: Vendedores, Administrativos, Empleados): table of the
 * employees of one función (data-funcion="VENTA" | "ADMINISTRATIVA"), or of both when it is
 * empty, loaded with Api.empleados().
 * - "+ AGREGAR" opens the alta modal (form with CANCELAR / ACEPTAR). On Vendedores and
 *   Administrativos the función is fixed; on Empleados the form lets the user choose it.
 *   An administrator needs a user name and a password typed twice; a seller has none.
 * - The gear in the "Acción" column lists Visualizar (read-only modal) and Editar (same form,
 *   with the legajo fixed). There is no delete: an employee is enabled or disabled (logical
 *   baja) with the Estado field of Editar, and stays listed as Habilitado / Deshabilitado.
 * - An employee is always picked by its legajo; the internal id never reaches the browser.
 * DOM wiring only; the data and every rule come from the Java backend. Values are inserted with
 * textContent, never as HTML.
 */
(function () {
  "use strict";

  const FUNCIONES = [
    { codigo: "VENTA", descripcion: "Vendedor" },
    { codigo: "ADMINISTRATIVA", descripcion: "Administrador" }
  ];

  // Names of the page's employees: [singular, "del ..." for titles].
  const NOMBRES = {
    VENTA: ["vendedor", "del vendedor"],
    ADMINISTRATIVA: ["administrador", "del administrador"],
    "": ["empleado", "del empleado"]
  };

  // Gear icon of the "Acción" column (inline SVG, no icon library).
  const ICONO_TUERCA = "M8 4.754a3.246 3.246 0 1 0 0 6.492 3.246 3.246 0 0 0 0-6.492zM5.754 8a2.246 2.246 0 1 1 "
    + "4.492 0 2.246 2.246 0 0 1-4.492 0zM9.796 1.343c-.527-1.79-3.065-1.79-3.592 0l-.094.319a.873.873 0 0 "
    + "1-1.255.52l-.292-.16c-1.64-.892-3.433.902-2.54 2.541l.159.292a.873.873 0 0 1-.52 1.255l-.319.094c-1.79."
    + "527-1.79 3.065 0 3.592l.319.094a.873.873 0 0 1 .52 1.255l-.16.292c-.892 1.64.901 3.434 2.541 2.54l.292-"
    + ".159a.873.873 0 0 1 1.255.52l.094.319c.527 1.79 3.065 1.79 3.592 0l.094-.319a.873.873 0 0 1 1.255-.52l"
    + ".292.16c1.64.893 3.434-.902 2.54-2.541l-.159-.292a.873.873 0 0 1 .52-1.255l.319-.094c1.79-.527 1.79-3."
    + "065 0-3.592l-.319-.094a.873.873 0 0 1-.52-1.255l.16-.292c.893-1.64-.902-3.433-2.541-2.54l-.292.159a.87"
    + "3.873 0 0 1-1.255-.52l-.094-.319z";

  // funcion: "VENTA", "ADMINISTRATIVA" or "" (Empleados, both).
  const estado = { funcion: "", modoEdicion: false };
  let modalFormulario = null;
  let modalDetalle = null;

  // --- Helpers ---

  function elemento(etiqueta, clase, texto) {
    const nodo = document.createElement(etiqueta);
    if (clase) {
      nodo.className = clase;
    }
    if (texto !== undefined) {
      nodo.textContent = texto;
    }
    return nodo;
  }

  function nombre() {
    return NOMBRES[estado.funcion][0];
  }

  function insigniaEstado(empleado) {
    return elemento("span", "badge " + (empleado.habilitado ? "text-bg-success" : "text-bg-secondary"), empleado.estado);
  }

  // Columns of the table: [label, JSON field or "estado"]; they match the page's <th>.
  function columnas() {
    const lista = [["Legajo", "legajo"], ["Apellido", "apellido"], ["Nombre", "nombre"]];
    if (estado.funcion === "") {
      lista.push(["Función", "funcion"]);
    }
    if (estado.funcion !== "VENTA") {
      lista.push(["Usuario", "nombreUsuario"]);
    }
    lista.push(["Estado", "estado"]);
    return lista;
  }

  function avisarError(mensaje) {
    const alerta = document.getElementById("empleados-error");
    alerta.textContent = mensaje;
    alerta.classList.remove("d-none");
  }

  // --- Table ---

  function botonAcciones(empleado) {
    const td = elemento("td", "text-center");
    const grupo = elemento("div", "dropdown");
    const boton = elemento("button", "btn btn-sm btn-outline-secondary");
    boton.type = "button";
    // Bootstrap opens the menu on click only for buttons marked as dropdown toggles.
    boton.setAttribute("data-bs-toggle", "dropdown");
    boton.setAttribute("aria-expanded", "false");
    boton.setAttribute("aria-label", "Acciones del legajo " + empleado.legajo);
    boton.title = "Acciones";
    const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
    svg.setAttribute("width", "16");
    svg.setAttribute("height", "16");
    svg.setAttribute("viewBox", "0 0 16 16");
    svg.setAttribute("fill", "currentColor");
    svg.setAttribute("aria-hidden", "true");
    const trazo = document.createElementNS("http://www.w3.org/2000/svg", "path");
    trazo.setAttribute("d", ICONO_TUERCA);
    svg.appendChild(trazo);
    boton.appendChild(svg);

    const menu = elemento("ul", "dropdown-menu dropdown-menu-end");
    [["Visualizar", function () { visualizar(empleado.legajo); }],
     ["Editar", function () { abrirEdicion(empleado.legajo); }]].forEach(function (accion) {
      const item = document.createElement("li");
      const opcion = elemento("button", "dropdown-item", accion[0]);
      opcion.type = "button";
      opcion.addEventListener("click", accion[1]);
      item.appendChild(opcion);
      menu.appendChild(item);
    });
    grupo.appendChild(boton);
    grupo.appendChild(menu);
    td.appendChild(grupo);
    // Fixed positioning so the menu is not clipped by the scrolling table.
    new window.bootstrap.Dropdown(boton, { popperConfig: { strategy: "fixed" } });
    return td;
  }

  function mostrar(empleados) {
    const cuerpo = document.getElementById("empleados-filas");
    const fragmento = document.createDocumentFragment();
    const cols = columnas();
    empleados.forEach(function (empleado) {
      const tr = document.createElement("tr");
      cols.forEach(function (columna) {
        const td = document.createElement("td");
        if (columna[1] === "estado") {
          td.appendChild(insigniaEstado(empleado));
        } else {
          const valor = empleado[columna[1]];
          td.textContent = valor === null || valor === undefined || valor === "" ? "—" : String(valor);
        }
        tr.appendChild(td);
      });
      tr.appendChild(botonAcciones(empleado));
      fragmento.appendChild(tr);
    });
    if (empleados.length === 0) {
      const tr = document.createElement("tr");
      const td = elemento("td", "text-muted", "No hay empleados cargados.");
      td.colSpan = cols.length + 1;
      tr.appendChild(td);
      fragmento.appendChild(tr);
    }
    cuerpo.replaceChildren(fragmento);
    document.getElementById("empleados-total").textContent =
      empleados.length.toLocaleString("es-AR") + (empleados.length === 1 ? " empleado" : " empleados");
  }

  async function cargarTabla() {
    const alerta = document.getElementById("empleados-error");
    try {
      mostrar(await window.Api.empleados(estado.funcion));
      alerta.classList.add("d-none");
    } catch (error) {
      if (error && error.sesionVencida) {
        return; // Api is already redirecting to /admin/login.
      }
      document.getElementById("empleados-total").textContent = "";
      avisarError("No se pudieron cargar los empleados.");
    }
  }

  // --- Modals (built once, Bootstrap 5) ---

  function crearModal(id, titulo) {
    const modal = elemento("div", "modal fade");
    modal.id = id;
    modal.tabIndex = -1;
    modal.setAttribute("aria-hidden", "true");
    modal.setAttribute("aria-labelledby", id + "-titulo");
    const dialogo = elemento("div", "modal-dialog modal-lg modal-dialog-scrollable");
    const contenido = elemento("div", "modal-content");
    const cabecera = elemento("div", "modal-header");
    const h = elemento("h2", "modal-title h5", titulo);
    h.id = id + "-titulo";
    const cerrar = elemento("button", "btn-close");
    cerrar.type = "button";
    cerrar.setAttribute("data-bs-dismiss", "modal");
    cerrar.setAttribute("aria-label", "Cerrar");
    cabecera.appendChild(h);
    cabecera.appendChild(cerrar);
    contenido.appendChild(cabecera);
    dialogo.appendChild(contenido);
    modal.appendChild(dialogo);
    document.body.appendChild(modal);
    return { contenido: contenido, titulo: h, bootstrap: new window.bootstrap.Modal(modal) };
  }

  function campo(contenedor, etiqueta, control, ancho) {
    const columna = elemento("div", ancho || "col-md-6");
    const label = elemento("label", "form-label", etiqueta);
    label.htmlFor = control.id;
    columna.appendChild(label);
    columna.appendChild(control);
    columna.appendChild(elemento("div", "invalid-feedback"));
    contenedor.appendChild(columna);
    return control;
  }

  function entrada(nombreCampo, tipo, atributos) {
    const control = elemento("input", "form-control");
    control.id = "empleado-" + nombreCampo;
    control.name = nombreCampo;
    control.type = tipo;
    Object.keys(atributos || {}).forEach(function (clave) {
      control.setAttribute(clave, atributos[clave]);
    });
    return control;
  }

  function lista(nombreCampo, valores) {
    const control = elemento("select", "form-select");
    control.id = "empleado-" + nombreCampo;
    control.name = nombreCampo;
    const opciones = [new Option("Elegir…", "")];
    valores.forEach(function (valor) {
      opciones.push(new Option(valor.descripcion, valor.codigo));
    });
    control.replaceChildren.apply(control, opciones);
    return control;
  }

  function construirFormulario() {
    modalFormulario = crearModal("empleado-modal-formulario", "Alta de " + nombre());
    // The form wraps body and footer, so it must keep the modal's flex column: otherwise the
    // scrollable modal clips the footer and ACEPTAR goes out of view when errors add height.
    const formulario = elemento("form", "d-flex flex-column flex-grow-1 overflow-hidden");
    formulario.style.minHeight = "0";
    formulario.id = "empleado-formulario";
    formulario.noValidate = true;
    const cuerpo = elemento("div", "modal-body");
    const alerta = elemento("div", "alert alert-danger d-none");
    alerta.id = "empleado-formulario-error";
    alerta.setAttribute("role", "alert");
    cuerpo.appendChild(alerta);
    const filas = elemento("div", "row g-3");

    campo(filas, "Legajo", entrada("legajo", "text", { maxlength: "20", autocomplete: "off" }), "col-md-4");
    campo(filas, "Nombre", entrada("nombre", "text", { maxlength: "60" }), "col-md-4");
    campo(filas, "Apellido", entrada("apellido", "text", { maxlength: "60" }), "col-md-4");
    const funcion = campo(filas, "Función", lista("funcion", FUNCIONES));
    // On Vendedores and Administrativos the función is fixed by the page.
    if (estado.funcion !== "") {
      funcion.parentElement.classList.add("d-none");
    }
    const habilitado = campo(filas, "Estado", lista("habilitado",
      [{ codigo: "true", descripcion: "Habilitado" }, { codigo: "false", descripcion: "Deshabilitado" }]));

    // Credentials: only for an administrator.
    const credenciales = elemento("div", "row g-3 mt-0");
    credenciales.id = "empleado-credenciales";
    campo(credenciales, "Usuario", entrada("nombreUsuario", "text", { maxlength: "40", autocomplete: "off" }), "col-md-4");
    campo(credenciales, "Contraseña", entrada("contrasena", "password", { autocomplete: "new-password" }), "col-md-4");
    campo(credenciales, "Repetir contraseña", entrada("confirmacion", "password", { autocomplete: "new-password" }), "col-md-4");
    const ayuda = elemento("p", "form-text mb-0 col-12");
    ayuda.id = "empleado-ayuda-contrasena";
    credenciales.appendChild(ayuda);
    cuerpo.appendChild(filas);
    cuerpo.appendChild(credenciales);

    const pie = elemento("div", "modal-footer");
    const cancelar = elemento("button", "btn btn-outline-secondary", "CANCELAR");
    cancelar.type = "button";
    cancelar.setAttribute("data-bs-dismiss", "modal");
    const aceptar = elemento("button", "btn btn-success fw-semibold", "ACEPTAR");
    aceptar.type = "submit";
    aceptar.id = "empleado-aceptar";
    pie.appendChild(cancelar);
    pie.appendChild(aceptar);
    formulario.appendChild(cuerpo);
    formulario.appendChild(pie);
    modalFormulario.contenido.appendChild(formulario);

    funcion.addEventListener("change", mostrarCredenciales);
    habilitado.dataset.soloEdicion = "true";
    formulario.addEventListener("submit", function (evento) {
      evento.preventDefault();
      guardar(formulario, aceptar);
    });
  }

  // Shows the user name and password fields only for an administrator.
  function mostrarCredenciales() {
    const f = document.getElementById("empleado-formulario").elements;
    const esAdministrador = f.funcion.value === "ADMINISTRATIVA";
    document.getElementById("empleado-credenciales").classList.toggle("d-none", !esAdministrador);
    document.getElementById("empleado-ayuda-contrasena").textContent = estado.modoEdicion
      ? "Mínimo 8 caracteres. Dejá la contraseña vacía para no cambiarla."
      : "Mínimo 8 caracteres. El administrador entra a /admin con este usuario.";
  }

  function limpiarErrores(formulario) {
    formulario.querySelectorAll(".is-invalid").forEach(function (control) {
      control.classList.remove("is-invalid");
    });
    document.getElementById("empleado-formulario-error").classList.add("d-none");
  }

  // The backend names the field with the error.
  function marcarError(formulario, campoError, mensaje) {
    const control = campoError ? formulario.elements[campoError] : null;
    if (control && control.parentElement && !control.parentElement.classList.contains("d-none")) {
      control.classList.add("is-invalid");
      control.parentElement.querySelector(".invalid-feedback").textContent = mensaje;
      control.focus();
    }
    const alerta = document.getElementById("empleado-formulario-error");
    alerta.textContent = mensaje;
    alerta.classList.remove("d-none");
  }

  async function guardar(formulario, aceptar) {
    limpiarErrores(formulario);
    const f = formulario.elements;
    const campos = {
      legajo: f.legajo.value,
      nombre: f.nombre.value,
      apellido: f.apellido.value,
      funcion: f.funcion.value
    };
    if (f.funcion.value === "ADMINISTRATIVA") {
      campos.nombreUsuario = f.nombreUsuario.value;
      campos.contrasena = f.contrasena.value;
      campos.confirmacion = f.confirmacion.value;
    }
    if (estado.modoEdicion) {
      campos.habilitado = f.habilitado.value;
    }
    aceptar.disabled = true;
    try {
      const resultado = estado.modoEdicion
        ? await window.Api.editarEmpleado(campos)
        : await window.Api.altaEmpleado(campos);
      if (!resultado.ok) {
        marcarError(formulario, resultado.campo, resultado.error || "No se pudo guardar el empleado.");
        return;
      }
      modalFormulario.bootstrap.hide();
      await cargarTabla();
    } catch (error) {
      if (!(error && error.sesionVencida)) {
        marcarError(formulario, null, "No se pudo guardar el empleado.");
      }
    } finally {
      // The passwords never stay in the form.
      f.contrasena.value = "";
      f.confirmacion.value = "";
      aceptar.disabled = false;
    }
  }

  function prepararFormulario(modoEdicion) {
    const formulario = document.getElementById("empleado-formulario");
    estado.modoEdicion = modoEdicion;
    formulario.reset();
    limpiarErrores(formulario);
    const f = formulario.elements;
    f.legajo.readOnly = modoEdicion;
    f.habilitado.parentElement.classList.toggle("d-none", !modoEdicion);
    f.funcion.value = estado.funcion;
    return f;
  }

  function abrirAlta() {
    prepararFormulario(false);
    mostrarCredenciales();
    modalFormulario.titulo.textContent = "Alta de " + nombre();
    modalFormulario.bootstrap.show();
  }

  async function abrirEdicion(legajo) {
    let empleado;
    try {
      empleado = await window.Api.detalleEmpleado(legajo);
    } catch (error) {
      if (!(error && error.sesionVencida)) {
        avisarError("No se pudo leer el empleado con legajo " + legajo + ".");
      }
      return;
    }
    const f = prepararFormulario(true);
    // The legajo identifies the employee: shown, never changed.
    f.legajo.value = empleado.legajo;
    f.nombre.value = empleado.nombre;
    f.apellido.value = empleado.apellido;
    f.funcion.value = empleado.funcionCodigo;
    f.nombreUsuario.value = empleado.nombreUsuario || "";
    f.habilitado.value = empleado.habilitado ? "true" : "false";
    mostrarCredenciales();
    modalFormulario.titulo.textContent = "Editar " + nombre() + " — legajo " + empleado.legajo;
    modalFormulario.bootstrap.show();
  }

  function construirDetalle() {
    modalDetalle = crearModal("empleado-modal-detalle", "Datos " + NOMBRES[estado.funcion][1]);
    const cuerpo = elemento("div", "modal-body");
    const datos = elemento("dl", "row mb-0");
    datos.id = "empleado-detalle-datos";
    cuerpo.appendChild(datos);
    const pie = elemento("div", "modal-footer");
    const cerrar = elemento("button", "btn btn-outline-secondary", "CERRAR");
    cerrar.type = "button";
    cerrar.setAttribute("data-bs-dismiss", "modal");
    pie.appendChild(cerrar);
    modalDetalle.contenido.appendChild(cuerpo);
    modalDetalle.contenido.appendChild(pie);
  }

  async function visualizar(legajo) {
    let empleado;
    try {
      empleado = await window.Api.detalleEmpleado(legajo);
    } catch (error) {
      if (!(error && error.sesionVencida)) {
        avisarError("No se pudo leer el empleado con legajo " + legajo + ".");
      }
      return;
    }
    const filas = [["Legajo", empleado.legajo], ["Nombre", empleado.nombre], ["Apellido", empleado.apellido],
      ["Función", empleado.funcion]];
    if (empleado.funcionCodigo === "ADMINISTRATIVA") {
      filas.push(["Usuario", empleado.nombreUsuario]);
    }
    const fragmento = document.createDocumentFragment();
    filas.forEach(function (dato) {
      fragmento.appendChild(elemento("dt", "col-sm-4", dato[0]));
      fragmento.appendChild(elemento("dd", "col-sm-8", dato[1] || "—"));
    });
    fragmento.appendChild(elemento("dt", "col-sm-4", "Estado"));
    const dd = elemento("dd", "col-sm-8");
    dd.appendChild(insigniaEstado(empleado));
    fragmento.appendChild(dd);
    document.getElementById("empleado-detalle-datos").replaceChildren(fragmento);
    modalDetalle.titulo.textContent = "Datos " + NOMBRES[estado.funcion][1] + " — legajo " + empleado.legajo;
    modalDetalle.bootstrap.show();
  }

  document.addEventListener("DOMContentLoaded", async function () {
    const tabla = document.getElementById("empleados-tabla");
    estado.funcion = tabla.dataset.funcion || "";
    construirFormulario();
    construirDetalle();
    document.getElementById("empleado-agregar").addEventListener("click", abrirAlta);
    await cargarTabla();
  });
})();
