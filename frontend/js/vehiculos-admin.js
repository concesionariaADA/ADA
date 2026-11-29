/*
 * Backoffice vehicle pages (Automóviles, Camionetas, Motocicletas): read-only table of the
 * active vehicles of one type, loaded with Api.vehiculos() (S11). The type comes from the
 * data-tipo attribute of the table. Same business layer as the console menu, so what the
 * console loads shows up here.
 * DOM wiring only; the data comes from the Java backend. Values are inserted with
 * textContent, never as HTML.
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

  function formatear(valor, tipo) {
    if (valor === null || valor === undefined || valor === "") {
      return "—";
    }
    switch (tipo) {
      case "numero":
        return Number(valor).toLocaleString("es-AR");
      case "precio":
        return "$ " + Number(valor).toLocaleString("es-AR", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
      case "cilindrada":
        return Number(valor).toLocaleString("es-AR") + " cc";
      default:
        return String(valor);
    }
  }

  function celda(texto) {
    const td = document.createElement("td");
    td.textContent = texto;
    return td;
  }

  function fila(vehiculo, columnas) {
    const tr = document.createElement("tr");
    columnas.forEach(function (columna) {
      const valor = vehiculo[columna[0]];
      if (columna[1] === "estado" && valor) {
        const td = document.createElement("td");
        const insignia = document.createElement("span");
        insignia.className = "badge " + (CLASES_ESTADO[valor] || "text-bg-light border");
        insignia.textContent = valor;
        td.appendChild(insignia);
        tr.appendChild(td);
        return;
      }
      const td = celda(formatear(valor, columna[1]));
      if (columna[1] === "numero" || columna[1] === "precio" || columna[1] === "cilindrada") {
        td.className = "text-end";
      }
      tr.appendChild(td);
    });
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
      td.colSpan = columnas.length;
      td.className = "text-muted";
      tr.appendChild(td);
      fragmento.appendChild(tr);
    }
    cuerpo.replaceChildren(fragmento);
    document.getElementById("vehiculos-total").textContent =
      vehiculos.length.toLocaleString("es-AR") + (vehiculos.length === 1 ? " vehículo" : " vehículos");
  }

  document.addEventListener("DOMContentLoaded", async function () {
    const tabla = document.getElementById("vehiculos-tabla");
    const tipo = tabla.dataset.tipo;
    const columnas = COLUMNAS_COMUNES.concat(COLUMNAS_PROPIAS[tipo] || []);
    try {
      mostrar(await window.Api.vehiculos(tipo), columnas);
    } catch (error) {
      if (error && error.sesionVencida) {
        return; // Api is already redirecting to /admin/login.
      }
      document.getElementById("vehiculos-total").textContent = "";
      const alerta = document.getElementById("vehiculos-error");
      alerta.textContent = "No se pudieron cargar los vehículos.";
      alerta.classList.remove("d-none");
    }
  });
})();
