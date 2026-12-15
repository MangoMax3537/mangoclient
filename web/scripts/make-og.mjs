// Link preview images (Open Graph, 1200 x 630) per language, made from the real screenshots, a wallpaper and the logo.
// Needs ImageMagick (`magick`) and the font files in public/assets/fonts. Output: public/assets/og/og-<lang>.png, og-mc-<lang>.png.
import { execFileSync } from 'node:child_process';
import { mkdirSync, readFileSync } from 'node:fs';

const P = (p) => new URL(`../public/assets/${p}`, import.meta.url).pathname;
const T = JSON.parse(readFileSync(new URL('../src/i18n/en.json', import.meta.url))); // only for the build check that keys exist
mkdirSync(P('og'), { recursive: true });
const FONT = P('fonts/bricolage-latin.woff2');
const lines = { en: ['MangoClient', 'Free, open-source', 'Minecraft launcher'], de: ['MangoClient', 'Kostenloser Open-Source-', 'Minecraft-Launcher'] };
const mcLines = { en: ['MangoConfig', 'The launcher\'s menu,', 'in your game'], de: ['MangoConfig', 'Das Menü des Launchers,', 'im Spiel'] };
function make(out, wall, shotFile, [title, sub1, sub2]) {
  execFileSync('magick', [
    '(', P(`wallpapers/${wall}.webp`), '-resize', '1200x630^', '-gravity', 'center', '-extent', '1200x630', '-fill', '#0b0c0e', '-colorize', '62%', ')',
    '(', shotFile, '-resize', '620x', '-bordercolor', '#3a3f48', '-border', '1', ')', '-gravity', 'southeast', '-geometry', '+40+40', '-composite',
    '(', P('brand/128x128.png'), '-resize', '72x72', ')', '-gravity', 'northwest', '-geometry', '+56+64', '-composite',
    '-font', 'DejaVu-Sans-Bold', '-fill', '#f4f1ea', '-pointsize', '60', '-gravity', 'northwest', '-annotate', '+142+66', title,
    '-font', 'DejaVu-Sans', '-fill', '#c4c0b5', '-pointsize', '30', '-annotate', '+58+176', sub1, '-annotate', '+58+216', sub2,
    '-fill', '#ffad32', '-draw', 'rectangle 58,280 238,286',
    out]);
}
for (const lang of ['en', 'de']) {
  make(P(`og/og-${lang}.png`), 'taiga-aurora', P(`shots/${lang}/home.webp`), lines[lang]);
  make(P(`og/og-mc-${lang}.png`), 'badlands', P('shots/en/ingame-hud-play.webp'), mcLines[lang]);
}
console.log('og images written', T ? '' : '');
