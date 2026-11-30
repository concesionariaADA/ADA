// Prints informe.html to PDF with Chrome (header/footer on every page except the cover).
// Usage (from docs/informe): node render.js informe.html Informe_TPI_ADA_Programacion_II.pdf <carpeta temporal>
// Requires: npm install puppeteer@25.19.0 pdf-lib@1.17.1 (in this folder or reachable through NODE_PATH).
// Chrome path: environment variable CHROME, or the default Windows install path.
const path = require("path");
const fs = require("fs");
const puppeteer = require("puppeteer");
const { PDFDocument } = require("pdf-lib");

const [htmlPath, outPdf, tmpDir] = process.argv.slice(2);
const logo = fs.readFileSync(path.join(path.dirname(path.resolve(htmlPath)), "utn_logo.jpg")).toString("base64");

const header = `
<div style="width:100%; font-family:'Segoe UI',Arial,sans-serif; font-size:8.5px; color:#0b3d6e;
            margin:0 18mm; padding-bottom:3px; border-bottom:0.6px solid #0b3d6e; display:flex; align-items:center;">
  <img src="data:image/jpeg;base64,${logo}" style="height:22px; margin-right:7px;">
  <span style="font-weight:700; font-size:10px;">Programación II</span>
  <span style="flex:1;"></span>
  <span style="color:#5b6470;">TPI — Concesionaria Multimarcas ADA</span>
</div>`;
const footer = `
<div style="width:100%; font-family:'Segoe UI',Arial,sans-serif; font-size:8.5px; color:#5b6470; text-align:center;">
  Página <span class="pageNumber"></span> de <span class="totalPages"></span>
</div>`;

(async () => {
  const browser = await puppeteer.launch({
    executablePath: process.env.CHROME || "C:/Program Files/Google/Chrome/Application/chrome.exe",
    args: ["--no-sandbox", "--allow-file-access-from-files"],
  });
  const page = await browser.newPage();
  await page.goto("file:///" + path.resolve(htmlPath).replace(/\\/g, "/"), { waitUntil: "networkidle0", timeout: 120000 });
  const margin = { top: "25mm", bottom: "18mm", left: "18mm", right: "18mm" };
  const full = path.join(tmpDir, "full.pdf");
  await page.pdf({ path: full, format: "A4", printBackground: true, margin, displayHeaderFooter: true,
                   headerTemplate: header, footerTemplate: footer, timeout: 300000 });
  const cover = path.join(tmpDir, "cover.pdf");
  await page.pdf({ path: cover, format: "A4", printBackground: true, margin, displayHeaderFooter: false,
                   pageRanges: "1", timeout: 300000 });
  await browser.close();
  // Replace page 1 (cover) of the full PDF with the header-less cover.
  const fullDoc = await PDFDocument.load(fs.readFileSync(full));
  const coverDoc = await PDFDocument.load(fs.readFileSync(cover));
  const outDoc = await PDFDocument.create();
  const [c] = await outDoc.copyPages(coverDoc, [0]);
  outDoc.addPage(c);
  const n = fullDoc.getPageCount();
  const rest = await outDoc.copyPages(fullDoc, Array.from({ length: n - 1 }, (_, i) => i + 1));
  rest.forEach((p) => outDoc.addPage(p));
  outDoc.setTitle("Informe TPI ADA — Programación II");
  outDoc.setAuthor("Arce Viñuela, Juan Amaro; Duarte, Javier");
  fs.writeFileSync(outPdf, await outDoc.save());
  console.log("pages:", n);
})().catch((e) => { console.error(e); process.exit(1); });
