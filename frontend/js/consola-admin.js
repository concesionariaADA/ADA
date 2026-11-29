/*
 * Backoffice "Menú consola" page (T6): the button asks the backend, through
 * Api.abrirMenuConsola(), to open the TFI console menu in a terminal window of
 * the server PC, and shows the result. DOM wiring only.
 */
(function () {
  "use strict";

  const EXITO = "Se abrió el menú de consola en una nueva ventana.";
  const ERROR_GENERICO = "No se pudo abrir el menú de consola.";

  function mostrar(alerta, ok, texto) {
    alerta.classList.remove("d-none", "alert-success", "alert-danger");
    alerta.classList.add(ok ? "alert-success" : "alert-danger");
    alerta.textContent = texto;
  }

  document.addEventListener("DOMContentLoaded", function () {
    const boton = document.getElementById("boton-abrir-consola");
    const alerta = document.getElementById("consola-resultado");
    boton.addEventListener("click", async function () {
      boton.disabled = true;
      try {
        const resultado = await window.Api.abrirMenuConsola();
        if (resultado.ok) {
          mostrar(alerta, true, EXITO);
        } else {
          mostrar(alerta, false, resultado.error || ERROR_GENERICO);
        }
      } catch (error) {
        if (error && error.sesionVencida) {
          return; // Api is already redirecting to /admin/login.
        }
        mostrar(alerta, false, ERROR_GENERICO);
      } finally {
        boton.disabled = false;
      }
    });
  });
})();
