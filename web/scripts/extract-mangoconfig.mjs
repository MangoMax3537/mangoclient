// Reads the real MangoConfig sources (read only) and writes data/mangoconfig.json for the site: the module cards of the in-game menu
// (names, descriptions, default state, icon) in English and German, the Minecraft versions a jar is bundled for, and the versions that
// get the launcher-style menu. Run after a mod change; the output is committed so a site build needs no mod checkout.
import { readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

const ROOT = new URL('../../', import.meta.url).pathname;
const SRC = join(ROOT, 'mod/src/client/java/gg/mangoclient/mangoconfig');
const de = JSON.parse(readFileSync(join(ROOT, 'mod/src/main/resources/assets/mangoconfig/lang/menu_de.json'), 'utf8'));
const tr = (s) => de[s] ?? s;

// icon per texture key, as mod/tools/generate-icons.js draws them (Phosphor names, kebab-cased here)
const gen = readFileSync(join(ROOT, 'mod/tools/generate-icons.js'), 'utf8');
const iconBlock = gen.slice(gen.indexOf('const ICONS = {'), gen.indexOf('};', gen.indexOf('const ICONS = {')));
const kebab = (s) => s.replace(/([a-z0-9])([A-Z])/g, '$1-$2').toLowerCase();
const ICON = {};
for (const m of iconBlock.matchAll(/(\w+): (?:'(\w+)'|\{ glyph: '(\w+)', slash: true \})/g)) ICON[m[1]] = { icon: kebab(m[2] ?? m[3]), slash: !!m[3] };
const iconsJava = readFileSync(join(SRC, 'Icons.java'), 'utf8');
const KEY = Object.fromEntries([...iconsJava.matchAll(/put\("([^"]+)", "([^"]+)"\)/g)].map((m) => [m[1], m[2]]));

// option defaults: new Option.Bool("id", "Label", true|false)
const java = ['Mods.java', 'Pvp.java', 'GameSettings.java', 'Visuals.java'].map((f) => readFileSync(join(SRC, f), 'utf8')).join('\n');
const boolDefault = {};
for (const m of java.matchAll(/(?:static final Option\.Bool (\w+) = )?new Option\.Bool\("(\w+)", "[^"]*", (true|false)\)/g)) boolDefault[m[2]] = m[3] === 'true';
const mcj = readFileSync(join(SRC, 'MangoConfig.java'), 'utf8');

function entries(block) {
  const out = [];
  for (const m of block.matchAll(/ModEntry\.of\("([^"]+)", "([^"]+)",\s*([\w.]+(?:\(\))?)/g)) {
    const [, name, desc, toggle] = m;
    const field = toggle.split('.').pop().replace(/\(\)$/, '');
    const id = toggle.includes('fullbright') ? 'fullbright' : (java.match(new RegExp(`Option\\.Bool ${field} = new Option\\.Bool\\("(\\w+)"`))?.[1] ?? field);
    const ic = ICON[KEY[name]] ?? { icon: 'gear', slash: false };
    out.push({ id: KEY[name] ?? id, name: { en: name, de: tr(name) }, desc: { en: desc, de: tr(desc) }, on: boolDefault[id] ?? false, ...ic });
  }
  return out;
}
const cut = (from, to) => mcj.slice(mcj.indexOf(from), mcj.indexOf(to, mcj.indexOf(from)));
const mods = entries(cut('List<ModEntry> mods = new ArrayList<>();', 'CATEGORIES.add(new Category("mods"'));
const pvp = entries(cut('new Category("pvp"', 'new Category("overlays"'));
const overlays = entries(cut('new Category("overlays"', 'new Category("lyrics"'));

const hud = [];
for (const f of readdirSync(join(SRC, 'modules')).sort()) {
  const m = readFileSync(join(SRC, 'modules', f), 'utf8').match(/super\("(\w+)", "([^"]+)", "([^"]+)", (true|false)/);
  if (!m) continue;
  const ic = ICON[KEY[m[1]] ?? m[1]] ?? { icon: 'gear', slash: false };
  hud.push({ id: m[1], name: { en: m[2], de: tr(m[2]) }, desc: { en: m[3], de: tr(m[3]) }, on: m[4] === 'true', ...ic });
}
const catDesc = (id) => { const m = mcj.match(new RegExp(`new Category\\("${id}", "([^"]+)", "([^"]+)"\\)`)); return { name: { en: m[1], de: tr(m[1]) }, desc: { en: m[2], de: tr(m[2]) } }; };
const categories = [
  { id: 'mods', ...catDesc('mods'), entries: mods },
  { id: 'hud', ...catDesc('hud'), entries: hud },
  { id: 'pvp', ...catDesc('pvp'), entries: pvp },
  { id: 'overlays', ...catDesc('overlays'), entries: overlays },
];

// bundled jars: MangoConfig-<mod>+mc<mc>.jar
const jars = readdirSync(join(ROOT, 'bundle/mangoconfig')).map((f) => f.match(/^MangoConfig-(.+)\+mc(.+)\.jar$/)).filter(Boolean);
const vkey = (v) => v.split('.').map((n) => n.padStart(4, '0')).join('.');
const versions = jars.map((m) => m[2]).sort((a, b) => (vkey(a) < vkey(b) ? 1 : -1));
const modVersion = jars[0][1];
// the launcher-style menu page ships for 1.21.11 (mod/build.gradle: web = u1 only for family v12111) and 26.1 to 26.3 (mod26/build.gradle)
const webMenu = versions.filter((v) => v === '1.21.11' || /^26\.[123](\.|$)/.test(v));

writeFileSync(new URL('../src/data/mangoconfig.json', import.meta.url), JSON.stringify({ modVersion, versions, webMenu, categories }, null, 2) + '\n');
console.log(`MangoConfig ${modVersion}: ${versions.length} versions, ${categories.map((c) => `${c.id} ${c.entries.length}`).join(', ')}`);
