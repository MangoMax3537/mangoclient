'use strict';
const fs = require('fs');
const path = require('path');
// Resolved from NODE_PATH first, so the generator runs without a node_modules in the repo.
let Resvg;
try {
  ({ Resvg } = require('@resvg/resvg-js'));
} catch (e) {
  ({ Resvg } = require(path.join(__dirname, '..', '..', 'node_modules', '@resvg/resvg-js')));
}

const outDir = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'mangoconfig', 'textures', 'icons');
fs.mkdirSync(outDir, { recursive: true });

// The client UI's own glyphs: white only, tinted when drawn (Compat.drawTextureTinted),
// so they follow whatever accent the player picks. `--ui` regenerates just these.
const uiDir = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'mangoconfig', 'textures', 'ui');
const UI_ICONS = {
  mods: 'layout-grid',
  hud: 'panels-top-left',
  visuals: 'eye',
  pvp: 'swords',
  lyrics: 'music',
  overlays: 'layers',
  cosmetics: 'shirt',
  video: 'monitor',
  controls: 'gamepad-2',
  client: 'settings',
  search: 'search',
  back: 'chevron-left',
  down: 'chevron-down',
  right: 'chevron-right',
  close: 'x',
  check: 'check',
  reset: 'rotate-ccw',
  gear: 'sliders-horizontal',
  replays: 'clapperboard',
  modlist: 'puzzle',
  move: 'move',
  user: 'user',
  power: 'power',
  info: 'info',
  palette: 'palette',
  sparkles: 'sparkles',
  star: 'star',
  heart: 'heart',
  globe: 'globe',
  exit: 'log-out',
  play: 'play',
  server: 'server',
  folder: 'folder',
  wings: 'feather',
  hat: 'crown',
  cape: 'flag',
  aura: 'orbit',
  pet: 'paw-print',
  refresh: 'refresh-cw',
  external: 'external-link',
};

// Map internal icon key to Lucide icon name or custom SVG generator
const ICONS = {
  // HUD
  fps: { lucide: 'gauge' },
  ping: { lucide: 'wifi' },
  memory: { lucide: 'cpu' },
  coords: { lucide: 'map-pin' },
  direction: { lucide: 'compass' },
  biome: { lucide: 'tree-pine' },
  worldtime: { lucide: 'sun' },
  server: { lucide: 'server' },
  speed: { lucide: 'wind' },
  armour: { lucide: 'shield' },
  stats: { lucide: 'bar-chart-2' },
  saturation: { lucide: 'apple' },
  potions: { lucide: 'flask-conical' },
  items: { lucide: 'package' },
  cps: { lucide: 'mouse-pointer-click' },
  reach: { lucide: 'maximize-2' },
  combo: { lucide: 'flame' },
  keystrokes: { lucide: 'keyboard' },
  movement: { lucide: 'move' },
  session: { lucide: 'timer' },
  clock: { lucide: 'clock' },

  // Standalone / Visuals
  zoom: { lucide: 'zoom-in' },
  crosshair: { lucide: 'crosshair' },
  no_hurt_cam: { lucide: 'video-off' },
  fullbright: { lucide: 'lightbulb' },
  mango_badge: { lucide: 'badge-check' },
  lower_shield: {
    lucide: 'shield',
    extra: '<path d="M12 7v6m-2.5-2.5L12 13l2.5-2.5"/>',
  },
  no_explosions: {
    lucide: 'bomb',
    slash: true,
  },
  no_totem_pop: {
    lucide: 'sparkles',
    slash: true,
  },
  block_overlay: { lucide: 'box' },
  brightness: { lucide: 'sun-medium' },
  colour_saturation: { lucide: 'palette' },
  custom_chat: { lucide: 'message-square' },
  custom_f3: { lucide: 'terminal' },
  custom_fog: { lucide: 'cloud-fog' },
  hitboxes: { lucide: 'scan' },
  tab_scoreboard: { lucide: 'layout-list' },
  ui_scale: { lucide: 'scaling' },
  item_view: { lucide: 'hand' },
  particles: { lucide: 'sparkle' },
  weather_time: { lucide: 'cloud-sun-rain' },

  // Lyrics page
  sky_lyrics: {
    svg: `<path d="M17.5 19H9a7 7 0 1 1 6.71-9h1.79a4.5 4.5 0 1 1 0 9Z"/><path d="M10 13v-3l3-.6v3"/><circle cx="9" cy="13.5" r="1"/><circle cx="12" cy="12.5" r="1"/>`
  },
  lyric_style: { lucide: 'type' },
  now_playing: { lucide: 'music' },
  music_source: { lucide: 'radio' },
  custom_sky: { lucide: 'cloud-sun' },

  // Overlays
  hide_scoreboard: {
    lucide: 'table-properties',
    slash: true,
  },
  hide_boss_bar: {
    lucide: 'crown',
    slash: true,
  },
  hide_effects: {
    lucide: 'sparkles',
    slash: true,
  },
  hide_portal: {
    lucide: 'door-closed',
    slash: true,
  },
  hide_nausea: {
    lucide: 'waves',
    slash: true,
  },
  hide_item_name: {
    lucide: 'tag',
    slash: true,
  },
  low_fire: { lucide: 'flame-kindling' },
  hide_pumpkin: { lucide: 'eye', slash: true },
  hide_frost: { lucide: 'snowflake', slash: true },
  hide_vignette: { lucide: 'circle-dashed', slash: true },
  hide_underwater: { lucide: 'droplets', slash: true },

  // Home screen
  single: { lucide: 'user' },
  multi: { lucide: 'users' },
  options: { lucide: 'settings' },
  globe: { lucide: 'globe' },
  access: { lucide: 'accessibility' },
  realms: { lucide: 'crown' },
  mangoconfig: {
    svg: `<path d="M14 2c0 2-1 4-3 5"/><path d="M12 5c2-2 5-2 6-1s1 4-1 6"/><path d="M12 7c-4.2 0-7 3.5-7 8a7 7 0 0 0 14 0c0-5-2.8-8-7-8z"/>`
  },
  discord: {
    svg: `<path d="M18 6h0a14.5 14.5 0 0 0-4-1.2 9.5 9.5 0 0 0-.4 1.2 12.8 12.8 0 0 0-3.2 0 9.5 9.5 0 0 0-.4-1.2A14.5 14.5 0 0 0 6 6a15.7 15.7 0 0 0-2 9.8 14.6 14.6 0 0 0 4.5 2.2 11 11 0 0 0 1-1.6 9.4 9.4 0 0 1-1.5-.7l.3-.2a10.8 10.8 0 0 0 7.4 0l.3.2a9.4 9.4 0 0 1-1.5.7 11 11 0 0 0 1 1.6 14.6 14.6 0 0 0 4.5-2.2A15.7 15.7 0 0 0 18 6Z"/><circle cx="9.5" cy="11.5" r="1.5"/><circle cx="14.5" cy="11.5" r="1.5"/>`
  }
};

const THEMES = {
  on: '#E89A2C',      // Theme.BRAND
  off: '#C9C1B5',     // Theme.TEXT_2
  hover: '#FFFFFF',   // Theme.TEXT
  brand_hover: '#F6A93C',
  discord: '#5865F2',
  discord_hover: '#7983F5',
};

async function fetchLucide(name) {
  const url = `https://unpkg.com/lucide-static@0.469.0/icons/${name}.svg`;
  const res = await fetch(url);
  if (!res.ok) throw new Error(`Failed to fetch ${name} (${res.status})`);
  const text = await res.text();
  // Extract content inside <svg ...>(...)</svg>
  const match = text.match(/<svg[^>]*>([\s\S]*?)<\/svg>/i);
  return match ? match[1].trim() : text;
}

async function ui() {
  fs.mkdirSync(uiDir, { recursive: true });
  for (const [key, name] of Object.entries(UI_ICONS)) {
    const body = await fetchLucide(name);
    const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="64" height="64" viewBox="0 0 24 24" fill="none" stroke="#FFFFFF" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${body}</svg>`;
    const png = new Resvg(svg, { fitTo: { mode: 'width', value: 64 } }).render().asPng();
    fs.writeFileSync(path.join(uiDir, `${key}.png`), png);
    process.stdout.write(`✓ ${key} `);
  }
  console.log('\nUI icons written to ' + uiDir);
}

async function main() {
  if (process.argv.includes('--ui')) return ui();
  console.log(`Generating high-res Lucide icons for ${Object.keys(ICONS).length} entries...`);
  const cache = new Map();

  for (const [key, conf] of Object.entries(ICONS)) {
    let body = conf.svg;
    if (!body && conf.lucide) {
      if (!cache.has(conf.lucide)) {
        try {
          cache.set(conf.lucide, await fetchLucide(conf.lucide));
        } catch (e) {
          console.error(`Error fetching ${conf.lucide}:`, e.message);
          continue;
        }
      }
      body = cache.get(conf.lucide);
    }
    if (conf.extra) body += conf.extra;
    if (conf.slash) body += '<line x1="2" y1="2" x2="22" y2="22" stroke-width="2.2"/>';

    // Generate color variations
    const variants = {
      on: THEMES.on,
      off: THEMES.off,
      hover: THEMES.hover,
    };
    if (key === 'discord') {
      variants.off = THEMES.discord;
      variants.hover = THEMES.discord_hover;
      variants.on = THEMES.discord_hover;
    }

    for (const [variant, color] of Object.entries(variants)) {
      const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="64" height="64" viewBox="0 0 24 24" fill="none" stroke="${color}" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${body}</svg>`;
      const resvg = new Resvg(svg, {
        fitTo: { mode: 'width', value: 64 },
      });
      const png = resvg.render().asPng();
      const filename = path.join(outDir, `${key}_${variant}.png`);
      fs.writeFileSync(filename, png);
    }
    process.stdout.write(`✓ ${key} `);
  }
  console.log('\nAll high-res icons generated successfully in ' + outDir);
}

main().catch(err => {
  console.error(err);
  process.exit(1);
});
