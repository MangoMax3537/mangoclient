// Writes files.txt next to the built in-game menu: the game reads it from its jar to extract the menu for Chromium.
import { readdirSync, statSync, writeFileSync } from 'node:fs';
import { join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('../../mod/src/main/resources/assets/mangoconfig/web/menu', import.meta.url));
const out = [];
const walk = (d) => { for (const f of readdirSync(d)) { const p = join(d, f); if (statSync(p).isDirectory()) walk(p); else out.push(relative(root, p).split('\\').join('/')); } };
walk(root);
writeFileSync(join(root, 'files.txt'), out.filter((f) => f !== 'files.txt').sort().join('\n') + '\n');
console.log(`${out.length} in-game menu files listed`);
