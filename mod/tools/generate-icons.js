'use strict';
// MangoConfig's icons are the launcher's: Phosphor, bold weight (MIT, the same `phosphor-svelte` the launcher ships). The glyphs are read
// from that package in ui/node_modules (nothing is downloaded) and rasterised with librsvg's `rsvg-convert` at 64 px.
//
//   node mod/tools/generate-icons.js        module icons (three colours each) into textures/icons
//   node mod/tools/generate-icons.js --ui   the client's own white glyphs into textures/ui (tinted when drawn)
//
// A module without its own Phosphor glyph gets one built from Phosphor parts in Phosphor's own way: a glyph with the 24-unit slash
// that Phosphor's *-slash icons use (the glyph is cut back around it), never a hand-drawn shape.
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

const ROOT = path.join(__dirname, '..', '..');
const PHOSPHOR = path.join(ROOT, 'ui', 'node_modules', 'phosphor-svelte', 'lib');
const ASSETS = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'mangoconfig', 'textures');
const outDir = path.join(ASSETS, 'icons');
const uiDir = path.join(ASSETS, 'ui');
const SIZE = 64;
/**
 * Every icon is also rendered at these sizes (`<name>_s24.png` ...): Ui.texture picks the smallest one at least as large as it is
 * drawn in real pixels, and every file carries `blur: true`, so an icon is never minified with nearest filtering (that made them
 * jagged) and never far from its own size.
 */
const SIZES = [16, 24, 32, 48];
const MCMETA = JSON.stringify({ texture: { blur: true, clamp: true } });

// The launcher's colours (ui/src/app.css): accent, --paper-dim and --paper.
const COLOURS = { on: '#FFAD32', off: '#B8B4A9', hover: '#F4F1EA' };
// Discord's own blurple (its brand guidelines), lighter under the cursor.
const DISCORD = { on: '#7983F5', off: '#5865F2', hover: '#7983F5' };

/** The client's own glyphs (side bar, header, buttons). */
const UI_ICONS = {
  mods: 'SquaresFour', hud: 'Layout', visuals: 'Eye', pvp: 'Sword', lyrics: 'MusicNotes', overlays: 'Stack', cosmetics: 'TShirt',
  video: 'Monitor', controls: 'GameController', client: 'Gear', search: 'MagnifyingGlass', back: 'CaretLeft', down: 'CaretDown',
  right: 'CaretRight', close: 'X', check: 'Check', reset: 'ArrowCounterClockwise', gear: 'Gear', sliders: 'Sliders', tag: 'Tag', replays: 'FilmSlate',
  modlist: 'PuzzlePiece', move: 'ArrowsOutCardinal', user: 'User', power: 'Power', info: 'Info', palette: 'Palette', sparkles: 'Sparkle',
  star: 'Star', heart: 'Heart', globe: 'Globe', web: 'Globe', exit: 'SignOut', play: 'Play', server: 'HardDrives', folder: 'Folder', wings: 'Feather',
  hat: 'Crown', cape: 'Flag', aura: 'Atom', pet: 'PawPrint', refresh: 'ArrowsClockwise', external: 'ArrowSquareOut',
  // the pause menu's buttons (PauseMenuMixin)
  trophy: 'Trophy', chart: 'ChartBar', lan: 'Broadcast', feedback: 'ChatCircleText', bug: 'Bug', link: 'LinkSimple', report: 'Flag', options: 'Gear',
  single: 'User', multi: 'Users', realms: 'Crown', options: 'Gear', access: 'Person', language: 'Translate', quit: 'Power',
};

/** Module icons, by texture name: a Phosphor glyph, or `{ glyph, slash: true }`. */
const ICONS = {
  fps: 'Gauge', ping: 'WifiHigh', memory: 'Cpu', coords: 'MapPin', direction: 'Compass', biome: 'Tree', worldtime: 'Sun',
  server: 'HardDrives', speed: 'Wind', armour: 'Shield', stats: 'ChartBar', saturation: 'BowlFood', potions: 'Flask', items: 'Package',
  cps: 'CursorClick', reach: 'ArrowsOut', combo: 'Flame', keystrokes: 'Keyboard', movement: 'ArrowsOutCardinal', session: 'Timer',
  clock: 'Clock', zoom: 'MagnifyingGlassPlus', freelook: 'CameraRotate', crosshair: 'Crosshair', no_hurt_cam: 'VideoCameraSlash', fullbright: 'Lightbulb',
  mango_badge: 'SealCheck', lower_shield: 'ShieldChevron', no_explosions: { glyph: 'Bomb', slash: true },
  no_totem_pop: { glyph: 'Ghost', slash: true }, block_overlay: 'Cube', brightness: 'SunDim', colour_saturation: 'Palette',
  custom_chat: 'ChatText', custom_f3: 'Terminal', custom_fog: 'CloudFog', hitboxes: 'BoundingBox', tab_scoreboard: 'Rows',
  ui_scale: 'ArrowsIn', item_view: 'Hand', particles: 'Sparkle', weather_time: 'CloudSun', sky_lyrics: 'MusicNotesSimple',
  lyric_style: 'TextAa', now_playing: 'MusicNotes', music_source: 'Radio', custom_sky: 'CloudSun', low_fire: 'Campfire',
  hide_scoreboard: { glyph: 'Rows', slash: true }, hide_boss_bar: { glyph: 'Skull', slash: true },
  hide_effects: { glyph: 'Flask', slash: true }, hide_portal: { glyph: 'Door', slash: true },
  hide_nausea: { glyph: 'Spiral', slash: true }, hide_item_name: { glyph: 'Tag', slash: true },
  hide_pumpkin: 'EyeSlash', hide_frost: { glyph: 'Snowflake', slash: true }, hide_vignette: { glyph: 'CircleDashed', slash: true },
  hide_underwater: 'DropSlash', single: 'User', multi: 'Users', options: 'Gear', globe: 'Globe', access: 'Person', realms: 'Crown',
  discord: { brand: 'discord' }, mangoconfig: 'Gear',
};

const cache = new Map();
/** The bold path data of a Phosphor glyph (`EyeIcon.svelte`'s `weight === "bold"` branch). */
function bold(name, weight = 'bold') {
  const ck = `${name}:${weight}`;
  if (cache.has(ck)) return cache.get(ck);
  const file = path.join(PHOSPHOR, `${name}Icon.svelte`);
  if (!fs.existsSync(file)) throw new Error(`No Phosphor glyph ${name} (looked for ${file})`);
  const src = fs.readFileSync(file, 'utf8');
  const m = src.match(new RegExp(`weight === "${weight}"\\}([\\s\\S]*?)\\{:else`));
  if (!m) throw new Error(`No ${weight} weight in ${file}`);
  const body = m[1].trim();
  cache.set(ck, body);
  return body;
}

// Phosphor's slash runs corner to corner of the 256 grid at its own stroke weight (bold: 24), and the glyph is cut back around it.
const SLASH = { x1: 48, y1: 40, x2: 208, y2: 216 };
function svgFor(spec, colour) {
  // a brand's own mark (Simple Icons, CC0): its 24-unit path in the brand colour
  if (typeof spec === 'object' && spec.brand) {
    const src = fs.readFileSync(path.join(__dirname, 'brand', `${spec.brand}.svg`), 'utf8');
    const d = src.match(/<path d="([^"]+)"/)[1];
    return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="${SIZE}" height="${SIZE}"><path fill="${colour}" d="${d}"/></svg>`;
  }
  const glyph = typeof spec === 'string' ? spec : spec.glyph;
  const body = bold(glyph, typeof spec === 'string' ? 'bold' : spec.weight ?? 'bold');
  if (typeof spec === 'string' || !spec.slash) {
    // a brand mark (Discord) is the filled glyph: the outline did not read as Discord
    return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256" width="${SIZE}" height="${SIZE}" fill="${colour}">${body}</svg>`;
  }
  const { x1, y1, x2, y2 } = SLASH;
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256" width="${SIZE}" height="${SIZE}">
  <defs><mask id="cut" maskUnits="userSpaceOnUse" x="0" y="0" width="256" height="256">
    <rect width="256" height="256" fill="#fff"/>
    <line x1="${x1}" y1="${y1}" x2="${x2}" y2="${y2}" stroke="#000" stroke-width="56" stroke-linecap="round"/>
  </mask></defs>
  <g fill="${colour}" mask="url(#cut)">${body}</g>
  <line x1="${x1}" y1="${y1}" x2="${x2}" y2="${y2}" stroke="${colour}" stroke-width="24" stroke-linecap="round"/>
</svg>`;
}

/** Renders `svg` at 64 px into `out`, and at every size of SIZES next to it, each with its .mcmeta. */
function render(svg, out) {
  const write = (size, file) => {
    execFileSync('rsvg-convert', ['-w', String(size), '-h', String(size), '-o', file], { input: svg });
    fs.writeFileSync(`${file}.mcmeta`, MCMETA);
  };
  write(SIZE, out);
  for (const size of SIZES) write(size, out.replace(/\.png$/, `_s${size}.png`));
}

function ui() {
  fs.mkdirSync(uiDir, { recursive: true });
  clean(uiDir);
  for (const [key, glyph] of Object.entries(UI_ICONS)) render(svgFor(glyph, '#FFFFFF'), path.join(uiDir, `${key}.png`));
  console.log(`${Object.keys(UI_ICONS).length} UI icons written to ${uiDir}`);
}

function clean(dir) {
  // stale sizes of a renamed icon must not linger
  if (!fs.existsSync(dir)) return;
  for (const f of fs.readdirSync(dir)) if (/(_s\d+\.png|\.mcmeta)$/.test(f)) fs.unlinkSync(path.join(dir, f));
}

function modules() {
  fs.mkdirSync(outDir, { recursive: true });
  clean(outDir);
  for (const [key, spec] of Object.entries(ICONS)) {
    for (const [variant, colour] of Object.entries(key === 'discord' ? DISCORD : COLOURS)) {
      render(svgFor(spec, colour), path.join(outDir, `${key}_${variant}.png`));
    }
  }
  console.log(`${Object.keys(ICONS).length} module icons (x3 colours) written to ${outDir}`);
}

/** The same glyphs for the HTML screens (web/): name -> SVG markup of the 256-unit Phosphor bold glyph, plus brand marks. */
function web() {
  const out = {};
  // Ultralight paints SVG paths without anti-aliasing, so the page gets each glyph as a white 64 px PNG rendered by librsvg (smooth
  // edges) and uses it as a CSS mask over the text colour.
  // Like OneConfig (NanoSVG rasterised at the drawn size), each glyph exists at every pixel size the page can draw it, so it is
  // shown 1:1 and never scaled: web/icons/<name>/<px>.png, 14 to 54 px. WebTitleScreen picks the size the page will use.
  const dir = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'mangoconfig', 'web', 'icons');
  fs.rmSync(dir, { recursive: true, force: true });
  const all = { ...Object.fromEntries(Object.entries(UI_ICONS).map(([k, g]) => [k, g])), discord: { brand: 'discord' } };
  let n = 0;
  for (const [key, spec] of Object.entries(all)) {
    fs.mkdirSync(path.join(dir, key), { recursive: true });
    const svg = svgFor(spec, '#FFFFFF');
    for (let px = 14; px <= 54; px++) {
      execFileSync('rsvg-convert', ['-w', String(px), '-h', String(px), '-o', path.join(dir, key, `${px}.png`)], { input: svg });
      n++;
    }
  }
  fs.rmSync(path.join(dir, '..', 'icons.json'), { force: true });
  console.log(`${n} web icon files written to ${dir}`);
}

if (process.argv.includes('--ui')) ui();
else if (process.argv.includes('--web')) web();
else modules();
