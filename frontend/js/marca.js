/*
 * Vehicle listing of the front office, in two modes chosen by data-modo on <main>:
 * - "marca" (S6, /marca?id=): the available vehicles of one enabled brand, read through
 *   Api.vehiculosDeMarca(id).
 * - "catalogo" (L6, /catalogo): the available vehicles of every enabled brand, read through
 *   Api.catalogoPublico(), with an extra "Marca" filter and the brand on each card.
 * Both show 0 km and usados (Condición "Todos" by default), all 0 km first and then the
 * usados, and filter on the client from the "FILTROS" offcanvas (marca, modelo, condición,
 * tipo, año and precio). On wide screens the open filter panel pushes the page to the right
 * instead of covering it. DOM wiring only: values go in with textContent, and images only
 * take server paths of uploaded files.
 */
(function () {
  "use strict";

  const RUTA_IMAGEN = /^\/img\/(marcas|vehiculos)\/[A-Za-z0-9-]+\.(png|jpg|webp|gif|bmp|avif)$/;
  const IMAGEN_POR_DEFECTO = "/img/vehiculo-sin-imagen.svg";
  // RN31: $ 25.000.000,50 (es-AR, always two decimals).
  const FORMATO_PRECIO = new Intl.NumberFormat("es-AR", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  const FORMATO_ENTERO = new Intl.NumberFormat("es-AR", { maximumFractionDigits: 0 });

  const principal = document.querySelector("main[data-modo]");
  const modo = principal && principal.dataset.modo === "catalogo" ? "catalogo" : "marca";
  let marca = null;
  let vehiculos = [];

  function elemento(id) {
    return document.getElementById(id);
  }

  function mostrar(id, visible) {
    const nodo = elemento(id);
    if (nodo) {
      nodo.classList.toggle("d-none", !visible);
    }
  }

  function crear(etiqueta, clase, texto) {
    const nodo = document.createElement(etiqueta);
    if (clase) {
      nodo.className = clase;
    }
    if (texto !== undefined && texto !== null) {
      nodo.textContent = String(texto);
    }
    return nodo;
  }

  function rutaSegura(ruta) {
    return typeof ruta === "string" && RUTA_IMAGEN.test(ruta) ? ruta : null;
  }

  // L6: every 0 km first, then the usados; Array.prototype.sort is stable, so each group
  // keeps the server order (brand, model, year).
  function ceroKmPrimero(lista) {
    return lista.slice().sort(function (a, b) {
      return (a.condicionCodigo === "NUEVA" ? 0 : 1) - (b.condicionCodigo === "NUEVA" ? 0 : 1);
    });
  }

  // Brand name of a vehicle: its own field, or the brand of the page.
  function marcaDe(vehiculo) {
    return typeof vehiculo.marca === "string" ? vehiculo.marca : (marca ? marca.nombre : "");
  }

  function formatearPrecio(precio) {
    return "$ " + FORMATO_PRECIO.format(Number(precio));
  }

  // Type data of the card: carrocería, cabina and tracción, or estilo and cilindrada.
  function datosDelTipo(vehiculo) {
    const datos = [];
    if (vehiculo.carroceria) {
      datos.push(vehiculo.carroceria);
    }
    if (vehiculo.cabina) {
      datos.push("Cabina " + vehiculo.cabina.toLowerCase());
    }
    if (vehiculo.traccion) {
      datos.push(vehiculo.traccion);
    }
    if (vehiculo.estilo) {
      datos.push(vehiculo.estilo);
    }
    if (vehiculo.cilindrada) {
      datos.push(FORMATO_ENTERO.format(vehiculo.cilindrada) + " cc");
    }
    return datos;
  }

  function tarjetaVehiculo(vehiculo) {
    const item = crear("li", "fo-vehiculo");
    const tarjeta = crear("article", "fo-vehiculo-tarjeta");

    const foto = crear("div", "fo-vehiculo-foto");
    const imagen = document.createElement("img");
    imagen.src = rutaSegura(vehiculo.imagen) || IMAGEN_POR_DEFECTO;
    imagen.alt = marcaDe(vehiculo) + " " + vehiculo.modelo;
    imagen.loading = "lazy";
    imagen.addEventListener("error", function () {
      if (!imagen.src.endsWith(IMAGEN_POR_DEFECTO)) {
        imagen.src = IMAGEN_POR_DEFECTO;
      }
    });
    foto.appendChild(imagen);
    const insignia = crear("span", "fo-insignia " + (vehiculo.condicionCodigo === "NUEVA" ? "fo-insignia-nueva" : "fo-insignia-usada"),
      vehiculo.condicionCodigo === "NUEVA" ? "0 KM" : "USADO");
    foto.appendChild(insignia);
    tarjeta.appendChild(foto);

    const cuerpo = crear("div", "fo-vehiculo-cuerpo");
    cuerpo.appendChild(crear("p", "fo-vehiculo-tipo", vehiculo.tipoDescripcion));
    cuerpo.appendChild(crear("h2", "fo-vehiculo-titulo", vehiculo.modelo));
    cuerpo.appendChild(crear("p", "fo-vehiculo-marca", marcaDe(vehiculo)));

    const resumen = [String(vehiculo.anio), FORMATO_ENTERO.format(vehiculo.kilometraje) + " km", vehiculo.condicion];
    cuerpo.appendChild(crear("p", "fo-vehiculo-resumen", resumen.join(" · ")));

    const detalle = [];
    if (vehiculo.transmision) {
      detalle.push("Transmisión " + vehiculo.transmision.toLowerCase());
    }
    if (vehiculo.color) {
      detalle.push(vehiculo.color);
    }
    const lista = crear("ul", "fo-vehiculo-datos");
    detalle.concat(datosDelTipo(vehiculo)).forEach(function (dato) {
      lista.appendChild(crear("li", null, dato));
    });
    cuerpo.appendChild(lista);
    cuerpo.appendChild(crear("p", "fo-vehiculo-precio", formatearPrecio(vehiculo.precio)));
    tarjeta.appendChild(cuerpo);

    item.appendChild(tarjeta);
    return item;
  }

  function numeroDe(id) {
    const valor = elemento(id).value.trim();
    if (valor === "") {
      return null;
    }
    const numero = Number(valor);
    return Number.isFinite(numero) ? numero : null;
  }

  function valorDe(id) {
    const campo = elemento(id);
    return campo ? campo.value : "";
  }

  function filtrosActuales() {
    return {
      marca: valorDe("filtro-marca"),
      modelo: elemento("filtro-modelo").value,
      condicion: elemento("filtro-condicion").value,
      tipo: elemento("filtro-tipo").value,
      anioDesde: numeroDe("filtro-anio-desde"),
      anioHasta: numeroDe("filtro-anio-hasta"),
      precioDesde: numeroDe("filtro-precio-desde"),
      precioHasta: numeroDe("filtro-precio-hasta")
    };
  }

  function cumple(vehiculo, filtros) {
    const precio = Number(vehiculo.precio);
    return (filtros.marca === "" || String(vehiculo.marcaId) === filtros.marca)
      && (filtros.modelo === "" || vehiculo.modelo === filtros.modelo)
      && (filtros.condicion === "" || vehiculo.condicionCodigo === filtros.condicion)
      && (filtros.tipo === "" || vehiculo.tipo === filtros.tipo)
      && (filtros.anioDesde === null || vehiculo.anio >= filtros.anioDesde)
      && (filtros.anioHasta === null || vehiculo.anio <= filtros.anioHasta)
      && (filtros.precioDesde === null || precio >= filtros.precioDesde)
      && (filtros.precioHasta === null || precio <= filtros.precioHasta);
  }

  function pintarVehiculos() {
    const grilla = elemento("grilla-vehiculos");
    const filtros = filtrosActuales();
    const visibles = vehiculos.filter(function (vehiculo) {
      return cumple(vehiculo, filtros);
    });
    grilla.replaceChildren();
    visibles.forEach(function (vehiculo) {
      grilla.appendChild(tarjetaVehiculo(vehiculo));
    });
    const hayVehiculos = vehiculos.length > 0;
    mostrar("marca-sin-vehiculos", !hayVehiculos);
    // Nothing to filter without vehicles.
    mostrar("barra-resultados", hayVehiculos);
    mostrar("marca-sin-resultados", hayVehiculos && visibles.length === 0);
    elemento("cantidad-resultados").textContent = !hayVehiculos ? ""
      : visibles.length === 1 ? "1 vehículo disponible"
        : visibles.length + " vehículos disponibles";
  }

  // On wide screens the open filter panel pushes the page to the right instead of covering it.
  function moverPaginaConFiltros() {
    const panel = elemento("filtros");
    panel.addEventListener("show.bs.offcanvas", function () {
      document.body.classList.add("fo-filtros-abiertos");
    });
    panel.addEventListener("hide.bs.offcanvas", function () {
      document.body.classList.remove("fo-filtros-abiertos");
    });
  }

  function ordenAlfabetico(a, b) {
    return a.localeCompare(b, "es");
  }

  // Models of the chosen brand (or of every brand); keeps the chosen model when still offered.
  function cargarModelos() {
    const marcaElegida = valorDe("filtro-marca");
    const modelos = Array.from(new Set(vehiculos.filter(function (vehiculo) {
      return marcaElegida === "" || String(vehiculo.marcaId) === marcaElegida;
    }).map(function (vehiculo) {
      return vehiculo.modelo;
    }))).sort(ordenAlfabetico);
    const selector = elemento("filtro-modelo");
    const elegido = selector.value;
    Array.from(selector.options).forEach(function (opcion) {
      if (opcion.value !== "") {
        opcion.remove();
      }
    });
    modelos.forEach(function (modelo) {
      const opcion = crear("option", null, modelo);
      opcion.value = modelo;
      selector.appendChild(opcion);
    });
    selector.value = modelos.indexOf(elegido) >= 0 ? elegido : "";
  }

  // Only the brands, models and types really listed are offered.
  function cargarOpciones() {
    const selectorMarca = elemento("filtro-marca");
    if (selectorMarca) {
      const marcas = new Map();
      vehiculos.forEach(function (vehiculo) {
        marcas.set(String(vehiculo.marcaId), marcaDe(vehiculo));
      });
      Array.from(marcas.entries()).sort(function (a, b) {
        return ordenAlfabetico(a[1], b[1]);
      }).forEach(function (entrada) {
        const opcion = crear("option", null, entrada[1]);
        opcion.value = entrada[0];
        selectorMarca.appendChild(opcion);
      });
    }
    cargarModelos();
    const tipos = new Set(vehiculos.map(function (vehiculo) {
      return vehiculo.tipo;
    }));
    Array.from(elemento("filtro-tipo").options).forEach(function (opcion) {
      if (opcion.value !== "" && !tipos.has(opcion.value)) {
        opcion.remove();
      }
    });
  }

  function limpiarFiltros() {
    elemento("form-filtros").reset();
    cargarModelos();
    pintarVehiculos();
  }

  function pintarMarca() {
    document.title = marca.nombre + " · ADA Concesionaria";
    elemento("marca-nombre").textContent = marca.nombre.toUpperCase();
    const logo = rutaSegura(marca.logo);
    if (logo) {
      const imagen = document.createElement("img");
      imagen.src = logo;
      imagen.alt = "Logo de " + marca.nombre;
      elemento("marca-logo").appendChild(imagen);
    } else {
      mostrar("marca-logo", false);
    }
  }

  function idDeLaUrl() {
    const id = new URLSearchParams(window.location.search).get("id");
    return id !== null && /^[1-9][0-9]{0,8}$/.test(id) ? id : null;
  }

  // Brand mode: the brand and its vehicles; null when ?id= is missing or invalid.
  async function cargarMarca() {
    const id = idDeLaUrl();
    if (id === null) {
      return null;
    }
    const datos = await window.Api.vehiculosDeMarca(id);
    marca = datos.marca;
    pintarMarca();
    return datos.vehiculos;
  }

  async function cargarCatalogo() {
    const datos = await window.Api.catalogoPublico();
    return datos.vehiculos;
  }

  document.addEventListener("DOMContentLoaded", async function () {
    try {
      const lista = modo === "catalogo" ? await cargarCatalogo() : await cargarMarca();
      if (lista === null) {
        mostrar("marca-no-encontrada", true);
        return;
      }
      vehiculos = ceroKmPrimero(Array.isArray(lista) ? lista : []);
      cargarOpciones();
      pintarVehiculos();
      mostrar("marca-contenido", true);
      if (elemento("filtro-marca")) {
        elemento("filtro-marca").addEventListener("change", function () {
          cargarModelos();
          pintarVehiculos();
        });
      }
      ["filtro-modelo", "filtro-condicion", "filtro-tipo"].forEach(function (campo) {
        elemento(campo).addEventListener("change", pintarVehiculos);
      });
      ["filtro-anio-desde", "filtro-anio-hasta", "filtro-precio-desde", "filtro-precio-hasta"].forEach(function (campo) {
        elemento(campo).addEventListener("input", pintarVehiculos);
      });
      elemento("form-filtros").addEventListener("submit", function (evento) {
        evento.preventDefault();
      });
      elemento("limpiar-filtros").addEventListener("click", limpiarFiltros);
      elemento("limpiar-filtros-vacio").addEventListener("click", limpiarFiltros);
      moverPaginaConFiltros();
    } catch (error) {
      mostrar(error && (error.status === 404 || error.status === 400) ? "marca-no-encontrada" : "marca-error", true);
    } finally {
      mostrar("marca-cargando", false);
    }
  });
})();
