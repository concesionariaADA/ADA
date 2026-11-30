/*
 * Backoffice "Tipos de estado" page: lists the unit states with Api.estados(),
 * with how many active vehicles have each one (S13).
 * DOM wiring only; the states and counts come from the Java backend.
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

  function fila(estado) {
    const tr = document.createElement("tr");
    tr.appendChild(celda(estado.codigo, "fw-semibold"));
    tr.appendChild(celda(estado.descripcion));
    tr.appendChild(celda(estado.vehiculos.toLocaleString("es-AR"), "text-end"));
    return tr;
  }

  document.addEventListener("DOMContentLoaded", async function () {
    const cuerpo = document.getElementById("estados-filas");
    try {
      const estados = await window.Api.estados();
      const fragmento = document.createDocumentFragment();
      estados.forEach(function (estado) {
        fragmento.appendChild(fila(estado));
      });
      cuerpo.replaceChildren(fragmento);
    } catch (error) {
      if (error && error.sesionVencida) {
        return; // Api is already redirecting to /admin/login.
      }
      cuerpo.replaceChildren();
      const alerta = document.getElementById("estados-error");
      alerta.textContent = "No se pudieron cargar los tipos de estado.";
      alerta.classList.remove("d-none");
    }
  });
})();
