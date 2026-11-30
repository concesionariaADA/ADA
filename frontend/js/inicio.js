/*
 * Public home (S1, S2): fills the brand grid with the brands enabled from the admin,
 * read through Api.marcasPublicas(). DOM wiring only; no business logic. Values go in
 * with textContent, and images only take server paths of uploaded files.
 */
(function () {
  "use strict";

  // Brands shown before "VER MÁS" (two rows of seven on desktop).
  const MARCAS_VISIBLES = 14;
  const RUTA_IMAGEN = /^\/img\/(marcas|vehiculos)\/[A-Za-z0-9-]+\.(png|jpg|webp|gif|bmp|avif)$/;

  function mostrar(id, visible) {
    const elemento = document.getElementById(id);
    if (elemento) {
      elemento.classList.toggle("d-none", !visible);
    }
  }

  function tarjetaMarca(marca, oculta) {
    const item = document.createElement("li");
    item.className = "fo-marca" + (oculta ? " d-none" : "");
    const enlace = document.createElement("a");
    enlace.href = "/marca?id=" + encodeURIComponent(marca.id);
    enlace.title = marca.nombre;
    if (typeof marca.logo === "string" && RUTA_IMAGEN.test(marca.logo)) {
      const logo = document.createElement("img");
      logo.src = marca.logo;
      logo.alt = marca.nombre;
      logo.loading = "lazy";
      enlace.appendChild(logo);
    } else {
      const nombre = document.createElement("span");
      nombre.className = "fo-marca-nombre";
      nombre.textContent = marca.nombre;
      enlace.appendChild(nombre);
    }
    item.appendChild(enlace);
    return item;
  }

  function pintarMarcas(marcas) {
    const grilla = document.getElementById("grilla-marcas");
    const verMas = document.getElementById("ver-mas-marcas");
    grilla.replaceChildren();
    marcas.forEach(function (marca, indice) {
      grilla.appendChild(tarjetaMarca(marca, indice >= MARCAS_VISIBLES));
    });
    mostrar("marcas-vacio", marcas.length === 0);
    mostrar("ver-mas-marcas", marcas.length > MARCAS_VISIBLES);
    verMas.addEventListener("click", function () {
      grilla.querySelectorAll(".fo-marca.d-none").forEach(function (item) {
        item.classList.remove("d-none");
      });
      verMas.setAttribute("aria-expanded", "true");
      verMas.classList.add("d-none");
    }, { once: true });
  }

  document.addEventListener("DOMContentLoaded", async function () {
    try {
      const marcas = await window.Api.marcasPublicas();
      pintarMarcas(Array.isArray(marcas) ? marcas : []);
    } catch (error) {
      mostrar("marcas-error", true);
    } finally {
      mostrar("marcas-cargando", false);
    }
  });
})();
