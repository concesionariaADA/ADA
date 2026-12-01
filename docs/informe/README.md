# Informe del TPI — Concesionaria Multimarcas ADA

`Informe_TPI_ADA_Programacion_II.pdf` es el informe completo del proyecto (Programación II, UTN FRRe, comisión 3).

## Archivos

| Archivo | Contenido |
|---|---|
| `Informe_TPI_ADA_Programacion_II.pdf` | Informe final (A4, con carátula, índice, cabecera y numeración de páginas) |
| `guia-para-entender.md` | Guía para entender ADA desde cero (definiciones, ejemplos y preguntas para el oral) |
| `Guia_para_entender_ADA.pdf` | La misma guía exportada a PDF |
| `informe.html` | Fuente HTML del informe; los listados de código se copiaron del repositorio (commit `81d5d72`) |
| `utn_logo.jpg` | Logo de la UTN usado en la carátula y la cabecera ([Wikimedia Commons, File:UTN_logo.jpg](https://commons.wikimedia.org/wiki/File:UTN_logo.jpg)) |
| `mer.mmd`, `mer-a.mmd`, `mer-b.mmd` | MER en Mermaid: completo, vista de catálogo y stock, vista de personas y ventas |
| `mer.svg`, `mer-a.svg`, `mer-b.svg` | MER exportado (lo usa `informe.html`) |
| `render.js` | Script que imprime `informe.html` a PDF con Chrome |

`informe.html` también usa las imágenes UML de `../uml/*.svg`.

## Regenerar el PDF

Desde esta carpeta, con Chrome instalado y las librerías `puppeteer` y `pdf-lib` disponibles para Node:

```
npm install puppeteer@25.19.0 pdf-lib@1.17.1
node render.js informe.html Informe_TPI_ADA_Programacion_II.pdf <carpeta temporal>
```

Si Chrome no está en `C:/Program Files/Google/Chrome/Application/chrome.exe`, indicar su ruta en la variable de entorno `CHROME`. El script imprime en A4 con cabecera (logo + «Programación II») y pie («Página N de M») y reemplaza la primera página por la carátula sin cabecera. `node_modules/` y `package*.json` generados por `npm install` no deben subirse al repositorio.

Si solo se cambió el texto y no se agregaron ni quitaron páginas, también se puede abrir `informe.html` en Chrome e imprimir a PDF (A4, con gráficos de fondo); en ese caso no se agregan la cabecera ni el pie.

Para regenerar el MER: `npx @mermaid-js/mermaid-cli -i mer.mmd -o mer.svg` (ídem `mer-a` y `mer-b`).

Los números de página del índice se calcularon sobre el PDF generado; si el contenido cambia, hay que volver a calcularlos.
