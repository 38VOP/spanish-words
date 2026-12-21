// Копіює веб-апку з кореня репо у www/, звідки її бере Capacitor.
// www/ не комітиться: єдине джерело коду — файли в корені.
import { cpSync, mkdirSync, rmSync } from "node:fs";

const FILES = ["index.html", "manifest.json", "sw.js"];

rmSync("www", { recursive: true, force: true });
mkdirSync("www");
for (const file of FILES) cpSync(file, `www/${file}`);
console.log(`www/: ${FILES.join(", ")}`);
