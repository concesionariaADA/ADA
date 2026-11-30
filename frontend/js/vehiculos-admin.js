/*
 * Backoffice vehicle pages (Automóviles, Camionetas, Motocicletas): table of the active
 * vehicles of one type, loaded with Api.vehiculos() (S11). The type comes from the
 * data-tipo attribute of the table. Same business layer as the console menu, so what the
 * console loads shows up here and what is saved here shows up in the console.
 *
 * On every page with the "+ AGREGAR" button (Automóviles, Camionetas, Motocicletas):
 * - "+ AGREGAR" opens the alta modal (form with CANCELAR / ACEPTAR).
 * - The gear in the "Acción" column lists Visualizar (read-only modal) and Editar (same form
 *   as the alta, with the VIN fixed). There is no delete: a vehicle leaves the sale through
 *   its state (Vendida, Fuera de exhibición), chosen in Editar.
 * - A vehicle is always picked by its serial number (VIN, or frame number for a motorcycle);
 *   the internal id never reaches the browser.
 * - The form has an optional "Imagen para la web" (S7), used only by the front office: after the
 *   vehicle is saved, the chosen file is uploaded with Api.subirImagenVehiculo(). If the upload
 *   fails the vehicle stays saved and the form stays open in Editar to retry.
 * DOM wiring only; the data and every rule come from the Java backend. Values are inserted
 * with textContent, never as HTML.
 */
(function () {
  "use strict";

  // Columns of each type after the common ones: [JSON field, kind of value].
  const COLUMNAS_PROPIAS = {
    AUTOMOVIL: [["carroceria", "texto"]],
    CAMIONETA: [["cabina", "texto"], ["traccion", "texto"]],
    MOTOCICLETA: [["estilo", "texto"], ["cilindrada", "cilindrada"]]
  };

  const COLUMNAS_COMUNES = [
    ["numeroSerie", "texto"], ["marca", "texto"], ["modelo", "texto"], ["anio", "anio"],
    ["color", "texto"], ["condicion", "texto"], ["kilometraje", "numero"], ["precio", "precio"],
    ["estado", "estado"], ["transmision", "texto"]
  ];

  const CLASES_ESTADO = {
    "Disponible": "text-bg-success",
    "Reservada": "text-bg-warning",
    "Vendida": "text-bg-secondary",
    "Fuera de exhibición": "text-bg-light border"
  };

  // Rows of the Visualizar modal: [label, JSON field, kind of value].
  const DETALLE = [
    ["Marca", "marca", "texto"], ["Modelo", "modelo", "texto"],
    ["Año", "anio", "anio"], ["Color", "color", "texto"], ["Condición", "condicion", "texto"],
    ["Kilometraje", "kilometraje", "km"], ["Precio", "precio", "precio"],
    ["Estado", "estado", "estado"], ["Transmisión", "transmision", "texto"]
  ];

  // Types with alta, edición and visualización: their name, the label of their serial number,
  // their own choice fields, each [form field, options key in Api.opcionesVehiculo(), label],
  // and their own whole-number fields, each [form field, label, kind of value in Visualizar].
  const TIPOS_EDITABLES = {
    AUTOMOVIL: {
      nombre: "automóvil",
      delTipo: "del automóvil",
      serie: "VIN / chasis",
      ayudaSerie: " (17 caracteres)",
      propios: [["carroceria", "carrocerias", "Carrocería"]],
      numeros: []
    },
    CAMIONETA: {
      nombre: "camioneta",
      delTipo: "de la camioneta",
      serie: "VIN / chasis",
      ayudaSerie: " (17 caracteres)",
      propios: [["cabina", "cabinas", "Cabina"], ["traccion", "tracciones", "Tracción"]],
      numeros: []
    },
    // RN22: a motorcycle is identified by its frame number.
    MOTOCICLETA: {
      nombre: "motocicleta",
      delTipo: "de la motocicleta",
      serie: "Número de cuadro",
      ayudaSerie: "",
      propios: [["estilo", "estilos", "Estilo"]],
      numeros: [["cilindrada", "Cilindrada (cc)", "cilindrada"]]
    }
  };

  // Accepted web image formats; the backend checks the content anyway (SVG is refused).
  const TIPOS_IMAGEN = "image/png,image/jpeg,image/webp,image/gif,image/bmp,image/avif";
  const TAMANO_MAXIMO_IMAGEN = 2 * 1024 * 1024;

  // Only paths the backend produces are used as an image source.
  function esRutaImagen(ruta) {
    return typeof ruta === "string" && /^\/img\/vehiculos\/[0-9a-f-]+\.(png|jpg|webp|gif|bmp|avif)$/.test(ruta);
  }

  function imagenWeb(ruta, alto) {
    const imagen = elemento("img", "rounded border bg-white");
    imagen.src = ruta;
    imagen.alt = "Imagen para la web";
    imagen.style.maxHeight = alto;
    imagen.style.maxWidth = "100%";
    imagen.style.objectFit = "contain";
    return imagen;
  }

  function tipoEditable() {
    return TIPOS_EDITABLES[estado.tipo];
  }

  // Gear icon of the "Acción" column (inline SVG, no icon library).
  const ICONO_TUERCA = "M8 4.754a3.246 3.246 0 1 0 0 6.492 3.246 3.246 0 0 0 0-6.492zM5.754 8a2.246 2.246 0 1 1 "
    + "4.492 0 2.246 2.246 0 0 1-4.492 0zM9.796 1.343c-.527-1.79-3.065-1.79-3.592 0l-.094.319a.873.873 0 0 "
    + "1-1.255.52l-.292-.16c-1.64-.892-3.433.902-2.54 2.541l.159.292a.873.873 0 0 1-.52 1.255l-.319.094c-1.79."
    + "527-1.79 3.065 0 3.592l.319.094a.873.873 0 0 1 .52 1.255l-.16.292c-.892 1.64.901 3.434 2.541 2.54l.292-"
    + ".159a.873.873 0 0 1 1.255.52l.094.319c.527 1.79 3.065 1.79 3.592 0l.094-.319a.873.873 0 0 1 1.255-.52l"
    + ".292.16c1.64.893 3.434-.902 2.54-2.541l-.159-.292a.873.873 0 0 1 .52-1.255l.319-.094c1.79-.527 1.79-3."
    + "065 0-3.592l-.319-.094a.873.873 0 0 1-.52-1.255l.16-.292c.893-1.64-.902-3.433-2.541-2.54l-.292.159a.87"
    + "3.873 0 0 1-1.255-.52l-.094-.319z";

  // conAcciones: true on the pages with alta, edición and visualización (the "+ AGREGAR" button).
  // imagenActual: saved web image path of the vehicle being edited, or null.
  const estado = { tipo: null, columnas: [], opciones: null, modoEdicion: false, conAcciones: false, imagenActual: null };

  // --- Formatting ---

  function formatear(valor, tipo) {
    if (valor === null || valor === undefined || valor === "") {
      return "—";
    }
    switch (tipo) {
      case "numero":
        return Number(valor).toLocaleString("es-AR");
      case "km":
        return Number(valor).toLocaleString("es-AR") + " km";
      case "precio":
        return "$ " + Number(valor).toLocaleString("es-AR", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
      case "cilindrada":
        return Number(valor).toLocaleString("es-AR") + " cc";
      default:
        return String(valor);
    }
  }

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

  function insigniaEstado(valor) {
    return elemento("span", "badge " + (CLASES_ESTADO[valor] || "text-bg-light border"), valor);
  }

  // --- Table ---

  function celda(texto) {
    return elemento("td", null, texto);
  }

  function botonAcciones(vehiculo) {
    const td = elemento("td", "text-center");
    const grupo = elemento("div", "dropdown");
    const boton = elemento("button", "btn btn-sm btn-outline-secondary");
    boton.type = "button";
    // Bootstrap opens the menu on click only for buttons marked as dropdown toggles.
    boton.setAttribute("data-bs-toggle", "dropdown");
    boton.setAttribute("aria-expanded", "false");
    boton.setAttribute("aria-label", "Acciones de " + vehiculo.numeroSerie);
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
    [["Visualizar", function () { visualizar(vehiculo.numeroSerie); }],
     ["Editar", function () { abrirEdicion(vehiculo.numeroSerie); }]].forEach(function (accion) {
      const item = document.createElement("li");
      const enlace = elemento("button", "dropdown-item", accion[0]);
      enlace.type = "button";
      enlace.addEventListener("click", accion[1]);
      item.appendChild(enlace);
      menu.appendChild(item);
    });
    grupo.appendChild(boton);
    grupo.appendChild(menu);
    td.appendChild(grupo);
    // Fixed positioning so the menu is not clipped by the scrolling table.
    new window.bootstrap.Dropdown(boton, { popperConfig: { strategy: "fixed" } });
    return td;
  }

  function fila(vehiculo, columnas) {
    const tr = document.createElement("tr");
    columnas.forEach(function (columna) {
      const valor = vehiculo[columna[0]];
      if (columna[1] === "estado" && valor) {
        const td = document.createElement("td");
        td.appendChild(insigniaEstado(valor));
        tr.appendChild(td);
        return;
      }
      const td = celda(formatear(valor, columna[1]));
      if (columna[1] === "numero" || columna[1] === "precio" || columna[1] === "cilindrada") {
        td.className = "text-end";
      }
      tr.appendChild(td);
    });
    if (estado.conAcciones) {
      tr.appendChild(botonAcciones(vehiculo));
    }
    return tr;
  }

  function mostrar(vehiculos, columnas) {
    const cuerpo = document.getElementById("vehiculos-filas");
    const fragmento = document.createDocumentFragment();
    vehiculos.forEach(function (vehiculo) {
      fragmento.appendChild(fila(vehiculo, columnas));
    });
    if (vehiculos.length === 0) {
      const tr = document.createElement("tr");
      const td = celda("No hay vehículos cargados.");
      td.colSpan = columnas.length + (estado.conAcciones ? 1 : 0);
      td.className = "text-muted";
      tr.appendChild(td);
      fragmento.appendChild(tr);
    }
    cuerpo.replaceChildren(fragmento);
    document.getElementById("vehiculos-total").textContent =
      vehiculos.length.toLocaleString("es-AR") + (vehiculos.length === 1 ? " vehículo" : " vehículos");
  }

  async function cargarTabla() {
    const alerta = document.getElementById("vehiculos-error");
    try {
      mostrar(await window.Api.vehiculos(estado.tipo), estado.columnas);
      alerta.classList.add("d-none");
    } catch (error) {
      if (error && error.sesionVencida) {
        return; // Api is already redirecting to /admin/login.
      }
      document.getElementById("vehiculos-total").textContent = "";
      alerta.textContent = "No se pudieron cargar los vehículos.";
      alerta.classList.remove("d-none");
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
    return { raiz: modal, contenido: contenido, titulo: h, bootstrap: new window.bootstrap.Modal(modal) };
  }

  let modalFormulario = null;
  let modalDetalle = null;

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

  function entrada(nombre, tipo, atributos) {
    const control = elemento("input", "form-control");
    control.id = "vehiculo-" + nombre;
    control.name = nombre;
    control.type = tipo;
    Object.keys(atributos || {}).forEach(function (clave) {
      control.setAttribute(clave, atributos[clave]);
    });
    return control;
  }

  function lista(nombre, valores, textoVacio) {
    const control = elemento("select", "form-select");
    control.id = "vehiculo-" + nombre;
    control.name = nombre;
    llenarLista(control, valores, textoVacio);
    return control;
  }

  // Options of a select: values are [{codigo, descripcion}] or [{id, nombre}].
  function llenarLista(control, valores, textoVacio) {
    const opciones = [new Option(textoVacio || "Elegir…", "")];
    (valores || []).forEach(function (valor) {
      const codigo = valor.codigo !== undefined ? valor.codigo : String(valor.id);
      const texto = valor.descripcion !== undefined ? valor.descripcion : valor.nombre;
      opciones.push(new Option(texto, codigo));
    });
    control.replaceChildren.apply(control, opciones);
  }

  function construirFormulario() {
    modalFormulario = crearModal("vehiculo-modal-formulario", "Alta de " + tipoEditable().nombre);
    // The form wraps body and footer, so it must keep the modal's flex column: otherwise the
    // scrollable modal clips the footer and ACEPTAR goes out of view when errors add height.
    const formulario = elemento("form", "d-flex flex-column flex-grow-1 overflow-hidden");
    formulario.style.minHeight = "0";
    formulario.id = "vehiculo-formulario";
    formulario.noValidate = true;
    const cuerpo = elemento("div", "modal-body");
    const alerta = elemento("div", "alert alert-danger d-none");
    alerta.id = "vehiculo-formulario-error";
    alerta.setAttribute("role", "alert");
    cuerpo.appendChild(alerta);
    const filas = elemento("div", "row g-3");
    const o = estado.opciones;

    campo(filas, tipoEditable().serie + tipoEditable().ayudaSerie,
      entrada("numeroSerie", "text", { maxlength: "40", autocomplete: "off" }), "col-12");
    const marca = campo(filas, "Marca", lista("marcaId", o.marcas));
    const modelo = campo(filas, "Modelo", lista("modeloId", [], "Elija primero la marca"));
    modelo.disabled = true;
    campo(filas, "Año", entrada("anio", "number", { min: "1900", step: "1" }));
    campo(filas, "Color", entrada("color", "text", { maxlength: "40" }));
    const condicion = campo(filas, "Condición", lista("condicion", o.condiciones));
    const kilometraje = campo(filas, "Kilometraje", entrada("kilometraje", "number", { min: "0", step: "1" }));
    campo(filas, "Precio", entrada("precio", "number", { min: "0.01", step: "0.01" }));
    campo(filas, "Estado", lista("estado", o.estados));
    campo(filas, "Transmisión", lista("transmision", o.transmisiones));
    tipoEditable().propios.forEach(function (propio) {
      campo(filas, propio[2], lista(propio[0], o[propio[1]]));
    });
    tipoEditable().numeros.forEach(function (numero) {
      campo(filas, numero[1], entrada(numero[0], "number", { min: "1", step: "1" }));
    });
    // No name: the file is not a form field, it is uploaded on its own after the vehicle is saved.
    const imagen = elemento("input", "form-control");
    imagen.id = "vehiculo-imagen";
    imagen.type = "file";
    imagen.accept = TIPOS_IMAGEN;
    const columnaImagen = elemento("div", "col-12");
    const etiquetaImagen = elemento("label", "form-label", "Imagen para la web (opcional)");
    etiquetaImagen.htmlFor = imagen.id;
    columnaImagen.appendChild(etiquetaImagen);
    columnaImagen.appendChild(imagen);
    columnaImagen.appendChild(elemento("div", "form-text",
      "Solo se usa en el front office; sin imagen se muestra una por defecto. PNG, JPG, WEBP, GIF, BMP o AVIF, hasta 2 MB."));
    const vista = elemento("div", "mt-2");
    vista.id = "vehiculo-imagen-vista";
    columnaImagen.appendChild(vista);
    filas.appendChild(columnaImagen);
    cuerpo.appendChild(filas);

    const pie = elemento("div", "modal-footer");
    const cancelar = elemento("button", "btn btn-outline-secondary", "CANCELAR");
    cancelar.type = "button";
    cancelar.setAttribute("data-bs-dismiss", "modal");
    const aceptar = elemento("button", "btn btn-success fw-semibold", "ACEPTAR");
    aceptar.type = "submit";
    aceptar.id = "vehiculo-aceptar";
    pie.appendChild(cancelar);
    pie.appendChild(aceptar);

    formulario.appendChild(cuerpo);
    formulario.appendChild(pie);
    modalFormulario.contenido.appendChild(formulario);

    marca.addEventListener("change", function () {
      cargarModelos(marca.value, null);
    });
    // RN17: a new unit has exactly 0 km.
    condicion.addEventListener("change", function () {
      if (condicion.value === "NUEVA") {
        kilometraje.value = "0";
      }
    });
    let urlVista = null;
    imagen.addEventListener("change", function () {
      if (urlVista) {
        URL.revokeObjectURL(urlVista);
        urlVista = null;
      }
      const elegido = imagen.files && imagen.files[0];
      if (elegido) {
        urlVista = URL.createObjectURL(elegido);
        vista.replaceChildren(elemento("p", "small text-muted mb-1", "Imagen elegida"), imagenWeb(urlVista, "120px"));
      } else {
        mostrarImagenActual(estado.imagenActual);
      }
    });
    formulario.addEventListener("submit", function (evento) {
      evento.preventDefault();
      guardar(formulario, aceptar);
    });
  }

  // Shows the saved web image of the vehicle being edited under the file input, if it has one.
  function mostrarImagenActual(ruta) {
    const vista = document.getElementById("vehiculo-imagen-vista");
    if (esRutaImagen(ruta)) {
      vista.replaceChildren(elemento("p", "small text-muted mb-1", "Imagen actual"), imagenWeb(ruta, "120px"));
    } else {
      vista.replaceChildren();
    }
  }

  function limpiarImagen() {
    const imagen = document.getElementById("vehiculo-imagen");
    imagen.value = "";
    imagen.dispatchEvent(new Event("change"));
  }

  async function cargarModelos(marcaId, seleccionado) {
    const modelo = document.getElementById("vehiculo-modeloId");
    if (!marcaId) {
      llenarLista(modelo, [], "Elija primero la marca");
      modelo.disabled = true;
      return;
    }
    modelo.disabled = true;
    llenarLista(modelo, [], "Cargando modelos…");
    try {
      const modelos = await window.Api.modelosVehiculo(estado.tipo, marcaId);
      llenarLista(modelo, modelos, modelos.length ? "Elegir…" : "La marca no tiene modelos cargados");
      modelo.disabled = modelos.length === 0;
      if (seleccionado !== null && seleccionado !== undefined) {
        modelo.value = String(seleccionado);
      }
    } catch (error) {
      if (!(error && error.sesionVencida)) {
        llenarLista(modelo, [], "No se pudieron cargar los modelos");
      }
    }
  }

  function limpiarErrores(formulario) {
    formulario.querySelectorAll(".is-invalid").forEach(function (control) {
      control.classList.remove("is-invalid");
    });
    document.getElementById("vehiculo-formulario-error").classList.add("d-none");
  }

  // The backend names the field with the error; marca and modelo are the brand/model selects.
  function marcarError(formulario, campoError, mensaje) {
    const nombres = { marca: "marcaId", modelo: "modeloId" };
    const control = campoError ? formulario.elements[nombres[campoError] || campoError] : null;
    if (control) {
      control.classList.add("is-invalid");
      control.parentElement.querySelector(".invalid-feedback").textContent = mensaje;
      control.focus();
    }
    const alerta = document.getElementById("vehiculo-formulario-error");
    alerta.textContent = mensaje;
    alerta.classList.remove("d-none");
  }

  async function guardar(formulario, aceptar) {
    limpiarErrores(formulario);
    const campos = {};
    Array.from(formulario.elements).forEach(function (control) {
      if (control.name) {
        campos[control.name] = control.value;
      }
    });
    campos.tipo = estado.tipo;
    const control = document.getElementById("vehiculo-imagen");
    const archivo = control.files && control.files[0];
    if (archivo && archivo.size > TAMANO_MAXIMO_IMAGEN) {
      marcarError(formulario, null, "La imagen supera el máximo de 2 MB.");
      return;
    }
    aceptar.disabled = true;
    try {
      const resultado = estado.modoEdicion
        ? await window.Api.editarVehiculo(campos)
        : await window.Api.altaVehiculo(campos);
      if (!resultado.ok) {
        marcarError(formulario, resultado.campo, resultado.error || "No se pudo guardar el vehículo.");
        return;
      }
      if (archivo) {
        const numeroSerie = resultado.datos && typeof resultado.datos.numeroSerie === "string"
          ? resultado.datos.numeroSerie : campos.numeroSerie;
        const subida = await window.Api.subirImagenVehiculo(numeroSerie, archivo);
        if (!subida.ok) {
          // The vehicle is saved: keep the form open as its edición so the image can be retried.
          estado.modoEdicion = true;
          formulario.elements.numeroSerie.value = numeroSerie;
          formulario.elements.numeroSerie.readOnly = true;
          modalFormulario.titulo.textContent = "Editar " + tipoEditable().nombre + " " + numeroSerie;
          await cargarTabla();
          marcarError(formulario, null, "El vehículo se guardó, pero no la imagen: "
            + (subida.error || "no se pudo guardar la imagen."));
          return;
        }
      }
      modalFormulario.bootstrap.hide();
      await cargarTabla();
    } catch (error) {
      if (!(error && error.sesionVencida)) {
        marcarError(formulario, null, "No se pudo guardar el vehículo.");
      }
    } finally {
      aceptar.disabled = false;
    }
  }

  function abrirAlta() {
    const formulario = document.getElementById("vehiculo-formulario");
    estado.modoEdicion = false;
    formulario.reset();
    limpiarErrores(formulario);
    formulario.elements.numeroSerie.readOnly = false;
    estado.imagenActual = null;
    limpiarImagen();
    cargarModelos("", null);
    modalFormulario.titulo.textContent = "Alta de " + tipoEditable().nombre;
    modalFormulario.bootstrap.show();
  }

  async function abrirEdicion(numeroSerie) {
    if (!modalFormulario) {
      avisarError("El formulario todavía se está cargando; intente de nuevo en un momento.");
      return;
    }
    let vehiculo;
    try {
      vehiculo = await window.Api.detalleVehiculo(numeroSerie);
    } catch (error) {
      if (!(error && error.sesionVencida)) {
        avisarError("No se pudo leer el vehículo " + numeroSerie + ".");
      }
      return;
    }
    const formulario = document.getElementById("vehiculo-formulario");
    estado.modoEdicion = true;
    formulario.reset();
    limpiarErrores(formulario);
    const f = formulario.elements;
    // The serial number identifies the vehicle: shown, never changed.
    f.numeroSerie.value = vehiculo.numeroSerie;
    f.numeroSerie.readOnly = true;
    const marca = (estado.opciones.marcas || []).find(function (m) { return m.nombre === vehiculo.marca; });
    f.marcaId.value = marca ? String(marca.id) : "";
    f.anio.value = vehiculo.anio === null ? "" : vehiculo.anio;
    f.color.value = vehiculo.color || "";
    f.condicion.value = vehiculo.condicionCodigo || "";
    f.kilometraje.value = vehiculo.kilometraje === null ? "" : vehiculo.kilometraje;
    f.precio.value = vehiculo.precio === null ? "" : vehiculo.precio;
    f.estado.value = vehiculo.estadoCodigo || "";
    f.transmision.value = vehiculo.transmisionCodigo || "";
    tipoEditable().propios.forEach(function (propio) {
      f[propio[0]].value = vehiculo[propio[0] + "Codigo"] || "";
    });
    tipoEditable().numeros.forEach(function (numero) {
      const valor = vehiculo[numero[0]];
      f[numero[0]].value = valor === null || valor === undefined ? "" : valor;
    });
    estado.imagenActual = vehiculo.imagen || null;
    limpiarImagen();
    modalFormulario.titulo.textContent = "Editar " + tipoEditable().nombre + " " + vehiculo.numeroSerie;
    modalFormulario.bootstrap.show();
    await cargarModelos(f.marcaId.value, vehiculo.modeloId);
  }

  function construirDetalle() {
    modalDetalle = crearModal("vehiculo-modal-detalle", "Datos del vehículo");
    const cuerpo = elemento("div", "modal-body");
    const datos = elemento("dl", "row mb-0");
    datos.id = "vehiculo-detalle-datos";
    cuerpo.appendChild(datos);
    const pie = elemento("div", "modal-footer");
    const cerrar = elemento("button", "btn btn-outline-secondary", "CERRAR");
    cerrar.type = "button";
    cerrar.setAttribute("data-bs-dismiss", "modal");
    pie.appendChild(cerrar);
    modalDetalle.contenido.appendChild(cuerpo);
    modalDetalle.contenido.appendChild(pie);
  }

  async function visualizar(numeroSerie) {
    let vehiculo;
    try {
      vehiculo = await window.Api.detalleVehiculo(numeroSerie);
    } catch (error) {
      if (!(error && error.sesionVencida)) {
        avisarError("No se pudo leer el vehículo " + numeroSerie + ".");
      }
      return;
    }
    const datos = document.getElementById("vehiculo-detalle-datos");
    const fragmento = document.createDocumentFragment();
    const tipo = tipoEditable();
    const filas = [[tipo.serie, "numeroSerie", "texto"]].concat(DETALLE,
      tipo.propios.map(function (propio) { return [propio[2], propio[0], "texto"]; }),
      tipo.numeros.map(function (numero) { return [numero[1].replace(/ \(.*\)$/, ""), numero[0], numero[2]]; }));
    filas.forEach(function (dato) {
      fragmento.appendChild(elemento("dt", "col-sm-4", dato[0]));
      const dd = elemento("dd", "col-sm-8");
      if (dato[2] === "estado" && vehiculo[dato[1]]) {
        dd.appendChild(insigniaEstado(vehiculo[dato[1]]));
      } else {
        dd.textContent = formatear(vehiculo[dato[1]], dato[2]);
      }
      fragmento.appendChild(dd);
    });
    fragmento.appendChild(elemento("dt", "col-sm-4", "Imagen para la web"));
    const ddImagen = elemento("dd", "col-sm-8");
    if (esRutaImagen(vehiculo.imagen)) {
      ddImagen.appendChild(imagenWeb(vehiculo.imagen, "160px"));
    } else {
      ddImagen.textContent = "Sin imagen (el front office usa una por defecto)";
    }
    fragmento.appendChild(ddImagen);
    datos.replaceChildren(fragmento);
    modalDetalle.titulo.textContent = "Datos " + tipoEditable().delTipo + " " + vehiculo.numeroSerie;
    modalDetalle.bootstrap.show();
  }

  function avisarError(mensaje) {
    const alerta = document.getElementById("vehiculos-error");
    alerta.textContent = mensaje;
    alerta.classList.remove("d-none");
  }

  document.addEventListener("DOMContentLoaded", async function () {
    const tabla = document.getElementById("vehiculos-tabla");
    estado.tipo = tabla.dataset.tipo;
    estado.columnas = COLUMNAS_COMUNES.concat(COLUMNAS_PROPIAS[estado.tipo] || []);
    const agregar = document.getElementById("vehiculo-agregar");
    estado.conAcciones = agregar !== null && tipoEditable() !== undefined;
    if (!estado.conAcciones) {
      await cargarTabla(); // A page without "+ AGREGAR": read-only table.
      return;
    }
    agregar.disabled = true;
    construirDetalle();
    await cargarTabla();
    try {
      estado.opciones = await window.Api.opcionesVehiculo(estado.tipo);
      construirFormulario();
      agregar.addEventListener("click", abrirAlta);
      agregar.disabled = false;
    } catch (error) {
      if (!(error && error.sesionVencida)) {
        avisarError("No se pudieron cargar las opciones del formulario de alta.");
      }
    }
  });
})();
