/*
 * Backoffice "Marcas" page: lists the brands of the local catalog with Api.marcas()
 * and filters them in the browser by name and vehicle type.
 *
 * The brands shown in the front office are chosen here (S3, S4):
 * - "Alta de marca" opens a modal with the brands that are not enabled (and not deleted), with
 *   the same filters; one brand is chosen at a time and its logo is required. ACEPTAR enables it.
 * - The gear in the "Acción" column of an enabled brand offers Deshabilitar (hidden from the
 *   front office; the brand keeps its logo and is not deleted) and Cambiar logo.
 * DOM wiring only; the data and every rule come from the Java backend, which checks each image
 * by its content. Names are inserted with textContent, never as HTML, and logo sources are only
 * server paths under /img/marcas/.
 */
(function () {
  "use strict";

  const NOMBRES_TIPO = {
    AUTOMOVIL: "Automóvil",
    CAMIONETA: "Camioneta",
    MOTOCICLETA: "Motocicleta"
  };

  // Accepted logo formats; the backend checks the content anyway (SVG is refused).
  const TIPOS_IMAGEN = "image/png,image/jpeg,image/webp,image/gif,image/bmp,image/avif";
  const TAMANO_MAXIMO = 2 * 1024 * 1024;
  // Rows listed at once in the "Alta de marca" modal; the filters narrow the rest.
  const MAXIMO_OPCIONES = 200;

  // Gear icon of the "Acción" column (inline SVG, no icon library), same as the vehicle pages.
  const ICONO_TUERCA = "M8 4.754a3.246 3.246 0 1 0 0 6.492 3.246 3.246 0 0 0 0-6.492zM5.754 8a2.246 2.246 0 1 1 "
    + "4.492 0 2.246 2.246 0 0 1-4.492 0zM9.796 1.343c-.527-1.79-3.065-1.79-3.592 0l-.094.319a.873.873 0 0 "
    + "1-1.255.52l-.292-.16c-1.64-.892-3.433.902-2.54 2.541l.159.292a.873.873 0 0 1-.52 1.255l-.319.094c-1.79."
    + "527-1.79 3.065 0 3.592l.319.094a.873.873 0 0 1 .52 1.255l-.16.292c-.892 1.64.901 3.434 2.541 2.54l.292-"
    + ".159a.873.873 0 0 1 1.255.52l.094.319c.527 1.79 3.065 1.79 3.592 0l.094-.319a.873.873 0 0 1 1.255-.52l"
    + ".292.16c1.64.893 3.434-.902 2.54-2.541l-.159-.292a.873.873 0 0 1 .52-1.255l.319-.094c1.79-.527 1.79-3."
    + "065 0-3.592l-.319-.094a.873.873 0 0 1-.52-1.255l.16-.292c.893-1.64-.902-3.433-2.541-2.54l-.292.159a.87"
    + "3.873 0 0 1-1.255-.52l-.094-.319z";

  let marcas = [];
  let modalAlta = null;
  let modalLogo = null;
  // Brand chosen in the "Alta de marca" modal, and brand whose logo is being changed.
  let elegida = null;
  let marcaLogo = null;

  function normalizar(texto) {
    return texto.normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase().trim();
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

  function estado(marca) {
    if (marca.baja) {
      return { texto: "Dada de baja", clase: "text-bg-secondary" };
    }
    return marca.habilitada
      ? { texto: "Habilitada", clase: "text-bg-success" }
      : { texto: "Deshabilitada", clase: "text-bg-light border" };
  }

  function nombresTipos(marca) {
    return marca.tipos.map(function (tipo) {
      return NOMBRES_TIPO[tipo] || tipo;
    }).join(", ") || "—";
  }

  function coincide(marca, texto, tipo) {
    return (texto === "" || normalizar(marca.nombre).includes(texto))
      && (tipo === "" || marca.tipos.includes(tipo));
  }

  // Only paths the backend produces are used as an image source.
  function esRutaLogo(ruta) {
    return typeof ruta === "string" && /^\/img\/marcas\/[0-9a-f-]+\.(png|jpg|webp|gif|bmp|avif)$/.test(ruta);
  }

  function miniatura(marca) {
    if (!esRutaLogo(marca.logoRuta)) {
      return null;
    }
    const imagen = elemento("img", "rounded border bg-white");
    imagen.src = marca.logoRuta;
    imagen.alt = "Logo de " + marca.nombre;
    imagen.width = 48;
    imagen.height = 32;
    imagen.style.objectFit = "contain";
    imagen.loading = "lazy";
    return imagen;
  }

  // --- Table ---

  function celda(texto) {
    return elemento("td", null, texto);
  }

  function botonAcciones(marca) {
    const grupo = elemento("div", "dropdown");
    const boton = elemento("button", "btn btn-sm btn-outline-secondary");
    boton.type = "button";
    // Bootstrap opens the menu on click only for buttons marked as dropdown toggles.
    boton.setAttribute("data-bs-toggle", "dropdown");
    boton.setAttribute("aria-expanded", "false");
    boton.setAttribute("aria-label", "Acciones de " + marca.nombre);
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
    [["Deshabilitar", function () { deshabilitar(marca); }],
     ["Cambiar logo", function () { abrirCambioLogo(marca); }]].forEach(function (accion) {
      const item = document.createElement("li");
      const opcion = elemento("button", "dropdown-item", accion[0]);
      opcion.type = "button";
      opcion.addEventListener("click", accion[1]);
      item.appendChild(opcion);
      menu.appendChild(item);
    });
    grupo.appendChild(boton);
    grupo.appendChild(menu);
    // Fixed positioning so the menu is not clipped by the scrolling table.
    new window.bootstrap.Dropdown(boton, { popperConfig: { strategy: "fixed" } });
    return grupo;
  }

  function fila(marca) {
    const tr = document.createElement("tr");
    tr.appendChild(celda(marca.nombre));
    tr.appendChild(celda(marca.makeIdVpic === null ? "—" : String(marca.makeIdVpic)));
    tr.appendChild(celda(nombresTipos(marca)));
    const td = document.createElement("td");
    const insignia = document.createElement("span");
    const datos = estado(marca);
    insignia.className = "badge " + datos.clase;
    insignia.textContent = datos.texto;
    td.appendChild(insignia);
    tr.appendChild(td);
    const logo = miniatura(marca);
    const tdLogo = logo ? document.createElement("td") : celda("—");
    if (logo) {
      tdLogo.appendChild(logo);
    }
    tr.appendChild(tdLogo);
    const tdAccion = elemento("td", "text-center");
    if (marca.habilitada && !marca.baja) {
      tdAccion.appendChild(botonAcciones(marca));
    }
    tr.appendChild(tdAccion);
    return tr;
  }

  function mostrar() {
    const texto = normalizar(document.getElementById("marcas-buscar").value);
    const tipo = document.getElementById("marcas-tipo").value;
    const visibles = marcas.filter(function (marca) {
      return coincide(marca, texto, tipo);
    });
    const cuerpo = document.getElementById("marcas-filas");
    const fragmento = document.createDocumentFragment();
    visibles.forEach(function (marca) {
      fragmento.appendChild(fila(marca));
    });
    if (visibles.length === 0) {
      const tr = document.createElement("tr");
      const td = celda(marcas.length === 0 ? "No hay marcas cargadas." : "Ninguna marca coincide con el filtro.");
      td.colSpan = 6;
      td.className = "text-muted";
      tr.appendChild(td);
      fragmento.appendChild(tr);
    }
    cuerpo.replaceChildren(fragmento);
    document.getElementById("marcas-total").textContent =
      visibles.length.toLocaleString("es-AR") + " de " + marcas.length.toLocaleString("es-AR") + " marcas";
  }

  async function cargar() {
    const alerta = document.getElementById("marcas-error");
    try {
      marcas = await window.Api.marcas();
      alerta.classList.add("d-none");
      mostrar();
    } catch (error) {
      if (error && error.sesionVencida) {
        return; // Api is already redirecting to /admin/login.
      }
      document.getElementById("marcas-total").textContent = "";
      avisarError("No se pudieron cargar las marcas.");
    }
  }

  function avisarError(mensaje) {
    const alerta = document.getElementById("marcas-error");
    alerta.textContent = mensaje;
    alerta.classList.remove("d-none");
  }

  // --- Modals (built once, Bootstrap 5) ---

  function crearModal(id, titulo, tamano) {
    const modal = elemento("div", "modal fade");
    modal.id = id;
    modal.tabIndex = -1;
    modal.setAttribute("aria-hidden", "true");
    modal.setAttribute("aria-labelledby", id + "-titulo");
    const dialogo = elemento("div", "modal-dialog modal-dialog-scrollable" + (tamano ? " " + tamano : ""));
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

  // Form that wraps body and footer of a modal. It must keep the modal's flex column: otherwise
  // the scrollable modal clips the footer and ACEPTAR goes out of view when errors add height.
  function formularioModal(id) {
    const formulario = elemento("form", "d-flex flex-column flex-grow-1 overflow-hidden");
    formulario.style.minHeight = "0";
    formulario.id = id;
    formulario.noValidate = true;
    return formulario;
  }

  function pieModal() {
    const pie = elemento("div", "modal-footer");
    const cancelar = elemento("button", "btn btn-outline-secondary", "CANCELAR");
    cancelar.type = "button";
    cancelar.setAttribute("data-bs-dismiss", "modal");
    const aceptar = elemento("button", "btn btn-success fw-semibold", "ACEPTAR");
    aceptar.type = "submit";
    pie.appendChild(cancelar);
    pie.appendChild(aceptar);
    return { pie: pie, aceptar: aceptar };
  }

  function alertaModal(id) {
    const alerta = elemento("div", "alert alert-danger d-none");
    alerta.id = id;
    alerta.setAttribute("role", "alert");
    return alerta;
  }

  function mostrarAlerta(alerta, mensaje) {
    alerta.textContent = mensaje;
    alerta.classList.remove("d-none");
  }

  // File input for a logo, with its preview; returns the controls.
  function campoLogo(prefijo) {
    const grupo = elemento("div", "mb-0");
    const etiqueta = elemento("label", "form-label fw-semibold", "Logo de la marca (obligatorio)");
    const archivo = elemento("input", "form-control");
    archivo.type = "file";
    archivo.id = prefijo + "-archivo";
    archivo.accept = TIPOS_IMAGEN;
    archivo.required = true;
    etiqueta.htmlFor = archivo.id;
    const ayuda = elemento("div", "form-text", "PNG, JPG, WEBP, GIF, BMP o AVIF, hasta 2 MB.");
    const vista = elemento("img", "d-none mt-2 rounded border bg-white p-1");
    vista.alt = "Vista previa del logo";
    vista.style.maxHeight = "96px";
    vista.style.maxWidth = "100%";
    vista.style.objectFit = "contain";
    grupo.appendChild(etiqueta);
    grupo.appendChild(archivo);
    grupo.appendChild(ayuda);
    grupo.appendChild(vista);
    let url = null;
    archivo.addEventListener("change", function () {
      if (url) {
        URL.revokeObjectURL(url);
        url = null;
      }
      const elegido = archivo.files && archivo.files[0];
      if (!elegido) {
        vista.removeAttribute("src");
        vista.classList.add("d-none");
        return;
      }
      url = URL.createObjectURL(elegido);
      vista.src = url;
      vista.classList.remove("d-none");
    });
    function limpiar() {
      archivo.value = "";
      archivo.dispatchEvent(new Event("change"));
    }
    return { grupo: grupo, archivo: archivo, limpiar: limpiar };
  }

  // The chosen file, or an error message when none was chosen or it is too large.
  function archivoElegido(archivo) {
    const elegido = archivo.files && archivo.files[0];
    if (!elegido) {
      return { error: "Elija el logo de la marca." };
    }
    if (elegido.size > TAMANO_MAXIMO) {
      return { error: "La imagen supera el máximo de 2 MB." };
    }
    return { archivo: elegido };
  }

  // --- Alta de marca ---

  function construirAlta() {
    modalAlta = crearModal("marca-modal-alta", "Alta de marca", "modal-lg");
    const formulario = formularioModal("marca-alta-formulario");
    const cuerpo = elemento("div", "modal-body");
    const alerta = alertaModal("marca-alta-error");
    cuerpo.appendChild(alerta);
    cuerpo.appendChild(elemento("p", "text-muted",
      "Elija una marca y cargue su logo: al aceptar, la marca aparece en el front office."));

    const filtros = elemento("div", "row g-2 align-items-end mb-2");
    const colTexto = elemento("div", "col-12 col-md-7");
    const etiquetaTexto = elemento("label", "form-label", "Buscar marca");
    const buscar = elemento("input", "form-control");
    buscar.type = "search";
    buscar.id = "marca-alta-buscar";
    buscar.placeholder = "Nombre de la marca";
    buscar.autocomplete = "off";
    etiquetaTexto.htmlFor = buscar.id;
    colTexto.appendChild(etiquetaTexto);
    colTexto.appendChild(buscar);
    const colTipo = elemento("div", "col-12 col-md-5");
    const etiquetaTipo = elemento("label", "form-label", "Tipo de vehículo");
    const tipo = elemento("select", "form-select");
    tipo.id = "marca-alta-tipo";
    etiquetaTipo.htmlFor = tipo.id;
    tipo.appendChild(new Option("Todos", ""));
    Object.keys(NOMBRES_TIPO).forEach(function (codigo) {
      tipo.appendChild(new Option(NOMBRES_TIPO[codigo], codigo));
    });
    colTipo.appendChild(etiquetaTipo);
    colTipo.appendChild(tipo);
    filtros.appendChild(colTexto);
    filtros.appendChild(colTipo);
    cuerpo.appendChild(filtros);

    const total = elemento("p", "small text-muted mb-1");
    total.id = "marca-alta-total";
    total.setAttribute("aria-live", "polite");
    cuerpo.appendChild(total);
    const lista = elemento("div", "list-group mb-3 overflow-auto");
    lista.id = "marca-alta-lista";
    lista.style.maxHeight = "260px";
    lista.setAttribute("role", "radiogroup");
    lista.setAttribute("aria-label", "Marcas sin habilitar");
    cuerpo.appendChild(lista);
    const seleccion = elemento("p", "fw-semibold mb-3", "Ninguna marca elegida.");
    seleccion.id = "marca-alta-elegida";
    cuerpo.appendChild(seleccion);

    const logo = campoLogo("marca-alta");
    cuerpo.appendChild(logo.grupo);

    const pie = pieModal();
    formulario.appendChild(cuerpo);
    formulario.appendChild(pie.pie);
    modalAlta.contenido.appendChild(formulario);
    modalAlta.logo = logo;

    buscar.addEventListener("input", mostrarOpciones);
    tipo.addEventListener("change", mostrarOpciones);
    formulario.addEventListener("submit", function (evento) {
      evento.preventDefault();
      aceptarAlta(alerta, logo, pie.aceptar);
    });
  }

  function mostrarOpciones() {
    const texto = normalizar(document.getElementById("marca-alta-buscar").value);
    const tipo = document.getElementById("marca-alta-tipo").value;
    const candidatas = marcas.filter(function (marca) {
      return !marca.habilitada && !marca.baja && coincide(marca, texto, tipo);
    });
    const lista = document.getElementById("marca-alta-lista");
    const fragmento = document.createDocumentFragment();
    candidatas.slice(0, MAXIMO_OPCIONES).forEach(function (marca) {
      const opcion = elemento("label", "list-group-item list-group-item-action d-flex align-items-center gap-2");
      const radio = elemento("input", "form-check-input m-0");
      radio.type = "radio";
      radio.name = "marca-alta-id";
      radio.value = String(marca.id);
      radio.checked = elegida !== null && elegida.id === marca.id;
      radio.addEventListener("change", function () {
        elegir(marca);
      });
      opcion.appendChild(radio);
      opcion.appendChild(elemento("span", "flex-grow-1", marca.nombre));
      opcion.appendChild(elemento("span", "small text-muted", nombresTipos(marca)));
      fragmento.appendChild(opcion);
    });
    if (candidatas.length === 0) {
      fragmento.appendChild(elemento("div", "list-group-item text-muted", "Ninguna marca sin habilitar coincide con el filtro."));
    }
    lista.replaceChildren(fragmento);
    document.getElementById("marca-alta-total").textContent = candidatas.length > MAXIMO_OPCIONES
      ? "Se muestran " + MAXIMO_OPCIONES + " de " + candidatas.length.toLocaleString("es-AR")
        + " marcas sin habilitar: use los filtros para encontrar la suya."
      : candidatas.length.toLocaleString("es-AR") + (candidatas.length === 1 ? " marca sin habilitar" : " marcas sin habilitar");
  }

  function elegir(marca) {
    elegida = marca;
    document.getElementById("marca-alta-elegida").textContent = "Marca elegida: " + marca.nombre;
  }

  function abrirAlta() {
    elegida = null;
    document.getElementById("marca-alta-buscar").value = "";
    document.getElementById("marca-alta-tipo").value = "";
    document.getElementById("marca-alta-elegida").textContent = "Ninguna marca elegida.";
    document.getElementById("marca-alta-error").classList.add("d-none");
    modalAlta.logo.limpiar();
    mostrarOpciones();
    modalAlta.bootstrap.show();
  }

  async function aceptarAlta(alerta, logo, aceptar) {
    alerta.classList.add("d-none");
    if (elegida === null) {
      mostrarAlerta(alerta, "Elija una marca de la lista.");
      return;
    }
    const elegido = archivoElegido(logo.archivo);
    if (elegido.error) {
      mostrarAlerta(alerta, elegido.error);
      logo.archivo.focus();
      return;
    }
    aceptar.disabled = true;
    try {
      const resultado = await window.Api.habilitarMarca(elegida.id, elegido.archivo);
      if (!resultado.ok) {
        mostrarAlerta(alerta, resultado.error || "No se pudo habilitar la marca.");
        return;
      }
      modalAlta.bootstrap.hide();
      await cargar();
    } catch (error) {
      if (!(error && error.sesionVencida)) {
        mostrarAlerta(alerta, "No se pudo habilitar la marca.");
      }
    } finally {
      aceptar.disabled = false;
    }
  }

  // --- Deshabilitar ---

  async function deshabilitar(marca) {
    if (!window.confirm("¿Deshabilitar la marca " + marca.nombre + "? Dejará de verse en el front office; "
        + "se conserva con su logo y puede volver a habilitarla desde \"Alta de marca\".")) {
      return;
    }
    try {
      const resultado = await window.Api.deshabilitarMarca(marca.id);
      if (!resultado.ok) {
        avisarError(resultado.error || "No se pudo deshabilitar la marca " + marca.nombre + ".");
        return;
      }
      await cargar();
    } catch (error) {
      if (!(error && error.sesionVencida)) {
        avisarError("No se pudo deshabilitar la marca " + marca.nombre + ".");
      }
    }
  }

  // --- Cambiar logo ---

  function construirCambioLogo() {
    modalLogo = crearModal("marca-modal-logo", "Cambiar logo");
    const formulario = formularioModal("marca-logo-formulario");
    const cuerpo = elemento("div", "modal-body");
    const alerta = alertaModal("marca-logo-error");
    cuerpo.appendChild(alerta);
    const actual = elemento("div", "mb-3");
    actual.id = "marca-logo-actual";
    cuerpo.appendChild(actual);
    const logo = campoLogo("marca-logo");
    cuerpo.appendChild(logo.grupo);
    const pie = pieModal();
    formulario.appendChild(cuerpo);
    formulario.appendChild(pie.pie);
    modalLogo.contenido.appendChild(formulario);
    modalLogo.logo = logo;
    formulario.addEventListener("submit", function (evento) {
      evento.preventDefault();
      aceptarCambioLogo(alerta, logo, pie.aceptar);
    });
  }

  function abrirCambioLogo(marca) {
    marcaLogo = marca;
    modalLogo.titulo.textContent = "Cambiar logo de " + marca.nombre;
    document.getElementById("marca-logo-error").classList.add("d-none");
    const actual = document.getElementById("marca-logo-actual");
    const imagen = miniatura(marca);
    actual.replaceChildren(elemento("p", "small text-muted mb-1", "Logo actual"));
    actual.appendChild(imagen || elemento("p", "mb-0", "—"));
    if (imagen) {
      imagen.width = 96;
      imagen.height = 64;
    }
    modalLogo.logo.limpiar();
    modalLogo.bootstrap.show();
  }

  async function aceptarCambioLogo(alerta, logo, aceptar) {
    alerta.classList.add("d-none");
    const elegido = archivoElegido(logo.archivo);
    if (elegido.error) {
      mostrarAlerta(alerta, elegido.error);
      logo.archivo.focus();
      return;
    }
    aceptar.disabled = true;
    try {
      const resultado = await window.Api.cambiarLogoMarca(marcaLogo.id, elegido.archivo);
      if (!resultado.ok) {
        mostrarAlerta(alerta, resultado.error || "No se pudo cambiar el logo.");
        return;
      }
      modalLogo.bootstrap.hide();
      await cargar();
    } catch (error) {
      if (!(error && error.sesionVencida)) {
        mostrarAlerta(alerta, "No se pudo cambiar el logo.");
      }
    } finally {
      aceptar.disabled = false;
    }
  }

  document.addEventListener("DOMContentLoaded", async function () {
    const formulario = document.getElementById("marcas-filtros");
    formulario.addEventListener("submit", function (evento) {
      evento.preventDefault();
    });
    document.getElementById("marcas-buscar").addEventListener("input", mostrar);
    document.getElementById("marcas-tipo").addEventListener("change", mostrar);

    construirAlta();
    construirCambioLogo();
    await cargar();
    const alta = document.getElementById("marca-alta");
    alta.addEventListener("click", abrirAlta);
    alta.disabled = false;
  });
})();
