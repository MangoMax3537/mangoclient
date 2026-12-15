// node scripts/import-shots.mjs <lang> <file.png>...  turns real screenshots into the two WebP sizes the site uses
// (assets/shots/<lang>/<name>.webp at full width and <name>-960.webp). Needs ImageMagick (`magick`).
import { execFileSync } from 'node:child_process';
import { basename, extname, join } from 'node:path';
import { mkdirSync } from 'node:fs';

const [lang, ...files] = process.argv.slice(2);
if (!['en', 'de'].includes(lang) || !files.length) { console.error('usage: node scripts/import-shots.mjs <en|de> <file.png>...'); process.exit(1); }
const dir = new URL(`../public/assets/shots/${lang}/`, import.meta.url).pathname;
mkdirSync(dir, { recursive: true });
for (const f of files) {
  const name = basename(f, extname(f));
  execFileSync('magick', [f, '-resize', '1920x>', '-quality', '86', '-define', 'webp:method=6', join(dir, `${name}.webp`)]);
  execFileSync('magick', [f, '-resize', '960x', '-quality', '84', '-define', 'webp:method=6', join(dir, `${name}-960.webp`)]);
  console.log(`${lang}/${name}`);
}
