/*
 * Backoffice "Tipos de condición" page: lists the unit conditions with Api.condiciones(),
 * with their mileage rule and how many active vehicles have each one (S12).
 * DOM wiring only; the rules and counts come from the Java backend.
 */
(function () {
  "use strict";

  function celda(texto, clase) {
    const td = document.createElement("td");
    td.textContent = texto;
    if (clase) {
      td.className = clase;
    }
    return td;
  }

  function fila(condicion) {
    const tr = document.createElement("tr");
    tr.appendChild(celda(condicion.codigo, "fw-semibold"));
    tr.appendChild(celda(condicion.descripcion));
    tr.appendChild(celda(condicion.reglaKilometraje));
    tr.appendChild(celda(condicion.vehiculos.toLocaleString("es-AR"), "text-end"));
    return tr;
  }

  document.addEventListener("DOMContentLoaded", async function () {
    const cuerpo = document.getElementById("condiciones-filas");
    try {
      const condiciones = await window.Api.condiciones();
      const fragmento = document.createDocumentFragment();
      condiciones.forEach(function (condicion) {
        fragmento.appendChild(fila(condicion));
      });
      cuerpo.replaceChildren(fragmento);
    } catch (error) {
      if (error && error.sesionVencida) {
        return; // Api is already redirecting to /admin/login.
      }
      cuerpo.replaceChildren();
      const alerta = document.getElementById("condiciones-error");
      alerta.textContent = "No se pudieron cargar los tipos de condición.";
      alerta.classList.remove("d-none");
    }
  });
})();
