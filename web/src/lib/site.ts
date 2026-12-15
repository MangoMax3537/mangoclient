// Shared building blocks of the site: strings, links, icons, screenshots and the release / MangoConfig facts.
// Everything here runs at build time (static output); nothing of it ships to the browser except the HTML it produces.
import { readFileSync, existsSync } from 'node:fs';
import { join } from 'node:path';
import en from '../i18n/en.json';
import de from '../i18n/de.json';
import releaseJson from '../data/release.json';
import mangoJson from '../data/mangoconfig.json';
import contributorsJson from '../data/contributors.json';

export const SITE = 'https://mangoclient.com';
export const LANGS = ['en', 'de'] as const;
export type Lang = (typeof LANGS)[number];
export const LINKS = {
  github: 'https://github.com/MangoMax3537/mangoclient',
  releases: 'https://github.com/MangoMax3537/mangoclient/releases',
  issues: 'https://github.com/MangoMax3537/mangoclient/issues',
  discord: 'https://discord.gg/XWNvJTZEWB',
};
const ROOT = process.cwd(); // web/

// ---- strings: every visible text comes from src/i18n/<lang>.json; a key missing in one language fails the build
const STR: Record<Lang, Record<string, string>> = { en, de };
for (const k of Object.keys(en)) if (!(k in de)) throw new Error(`de.json is missing ${k}`);
for (const k of Object.keys(de)) if (!(k in en)) throw new Error(`en.json is missing ${k}`);
export function t(lang: Lang, key: string, vars: Record<string, string | number> = {}): string {
  const s = STR[lang][key];
  if (s == null) throw new Error(`missing string ${lang}:${key}`);
  return s.replace(/\{(\w+)\}/g, (_, k) => String(vars[k] ?? `{${k}}`));
}
export const other = (lang: Lang): Lang => (lang === 'en' ? 'de' : 'en');
/** the same page in the other language: /en/x/ <-> /de/x/ */
export const altPath = (path: string, lang: Lang) => path.replace(/^\/(en|de)\//, `/${other(lang)}/`);
export const esc = (s: unknown) => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

// ---- icons: Phosphor (bold), inlined from @phosphor-icons/core; brand marks from Simple Icons (CC0). Never drawn by hand.
const iconCache = new Map<string, string>();
export function icon(name: string, cls = 'icon'): string {
  if (!iconCache.has(name)) {
    const svg = readFileSync(join(ROOT, `node_modules/@phosphor-icons/core/assets/bold/${name}-bold.svg`), 'utf8');
    iconCache.set(name, svg.replace(/<svg[^>]*>/, '').replace(/<\/svg>\s*$/, '').replace('<rect width="256" height="256" fill="none"/>', ''));
  }
  return `<svg class="${cls}" viewBox="0 0 256 256" aria-hidden="true" focusable="false">${iconCache.get(name)}</svg>`;
}
export function brand(name: string, cls = 'icon brand'): string {
  const d = readFileSync(join(ROOT, `node_modules/simple-icons/icons/${name}.svg`), 'utf8').match(/ d="([^"]+)"/)![1];
  return `<svg class="${cls}" viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path d="${d}"/></svg>`;
}

// ---- operating system marks: the real Apple logo and Tux (Simple Icons); Windows' logo is not in Simple Icons (Microsoft asked for its
// removal), so the filled Phosphor Windows mark stands in: the same four panes.
export function osIcon(os: string, cls = 'icon os'): string {
  if (os === 'mac') return brand('apple', `${cls} brand`);
  if (os === 'linux') return brand('linux', `${cls} brand`);
  const svg = readFileSync(join(ROOT, 'node_modules/@phosphor-icons/core/assets/fill/windows-logo-fill.svg'), 'utf8');
  return `<svg class="${cls}" viewBox="0 0 256 256" aria-hidden="true" focusable="false">${svg.replace(/<svg[^>]*>/, '').replace(/<\/svg>\s*$/, '').replace('<rect width="256" height="256" fill="none"/>', '')}</svg>`;
}

// ---- facts
export interface Build { id: string; os: string; arch: string; kind: string; asset: { name: string; size: number; url: string } }
export const release = releaseJson as { version: string; published: string; url: string; builds: Build[]; checksums: { url: string } | null };
export const mango = mangoJson as {
  modVersion: string; versions: string[]; webMenu: string[];
  categories: { id: string; name: Record<Lang, string>; desc: Record<Lang, string>; entries: { id: string; name: Record<Lang, string>; desc: Record<Lang, string>; on: boolean; icon: string; slash: boolean }[] }[];
};
export const contributors = contributorsJson as { login: string; name: string; url: string; commits: number; avatar: string }[];
export const walls = (JSON.parse(readFileSync(join(ROOT, 'public/assets/wallpapers/backgrounds.json'), 'utf8')).wallpapers) as { file: string; label: string; versions?: string[]; generic?: boolean; scrim?: number }[];
export const HERO_WALL = walls.find((w) => w.file === 'taiga-aurora')!;

export const fmtSize = (bytes: number, lang: Lang) => `${Math.round(bytes / 1e6).toLocaleString(lang === 'de' ? 'de-DE' : 'en-US')} MB`;
export const fmtDate = (iso: string, lang: Lang) => new Date(iso).toLocaleDateString(lang === 'de' ? 'de-DE' : 'en-GB', { day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC' });

// ---- a screenshot of the real app (public/assets/shots/<lang>/<name>.webp and -960.webp). In-game shots exist in the game's
// language only so far: a page in another language shows those rather than nothing, marked with their lang.
const SIZES: Record<string, [number, number]> = { 'instance-java': [1280, 800] };
export function shot(lang: Lang, name: string, alt: string, { cls = 'notch', sizes = '(max-width: 899px) 100vw, 60vw', eager = false } = {}): string {
  const has = (l: string) => existsSync(join(ROOT, `public/assets/shots/${l}/${name}.webp`));
  const l = has(lang) ? lang : 'en';
  if (!has(l)) throw new Error(`missing screenshot ${lang}/${name}`);
  const base = `/assets/shots/${l}/${name}`;
  // most launcher shots are 1440 x 900, in-game shots 1280 x 720; a few owner shots are 1280 x 800
  const [w, h] = SIZES[name] ?? (name.startsWith('ingame-') ? [1280, 720] : [1440, 900]);
  return `<img class="${cls}" src="${base}.webp" srcset="${base}-960.webp 960w, ${base}.webp ${w}w" sizes="${sizes}" width="${w}" height="${h}" alt="${esc(alt)}"${l !== lang ? ` lang="${l}"` : ''}${eager ? ' fetchpriority="high"' : ' loading="lazy" decoding="async"'}>`;
}

/** Data the page script needs for the download button and rows; site.js refreshes it live from GitHub. */
export function releaseData(lang: Lang) {
  const builds = Object.fromEntries(release.builds.map((b) => [b.id, { url: b.asset.url, name: b.asset.name, size: fmtSize(b.asset.size, lang) }]));
  const icons = { ...Object.fromEntries(['tag', 'app-window', 'package', 'cpu', 'hard-drive', 'download-simple'].map((n) => [n, icon(n)])), 'windows-logo': osIcon('windows'), 'apple-logo': osIcon('mac'), 'linux-logo': osIcon('linux') };
  return JSON.stringify({
    icons, repo: 'MangoMax3537/mangoclient', lang, builds,
    os: Object.fromEntries(['windows', 'mac', 'linux'].map((o) => [o, t(lang, 'cta.download', { os: t(lang, `os.${o}`) })])),
    osName: Object.fromEntries(['windows', 'mac', 'linux'].map((o) => [o, t(lang, `os.${o}`)])),
    phone: t(lang, 'hero.phoneNote'), unknown: t(lang, 'hero.unknownNote'), all: t(lang, 'cta.downloads'),
  }).replace(/</g, '\\u003c');
}

/** Quiet shell highlighting for one-line commands: the command, its options, paths and files, comments. Escaped. */
export function shellHtml(cmd: string): string {
  return cmd.split('\n').map((line) => {
    if (/^\s*#/.test(line)) return `<span class="tk-c">${esc(line)}</span>`;
    let first = true;
    return line.split(/(\s+)/).map((w) => {
      if (/^\s+$/.test(w) || !w) return w;
      if (first) { first = false; return `<span class="tk-m">${esc(w)}</span>`; }
      if (/^[-+][\w-]+$/.test(w)) return `<span class="tk-k">${esc(w)}</span>`;
      if (/[/.]/.test(w) || /^\.\//.test(w)) return `<span class="tk-s">${esc(w)}</span>`;
      return esc(w);
    }).join('');
  }).join('\n');
}

/** getStaticPaths for every page that exists once per language */
export const langPaths = () => LANGS.map((lang) => ({ params: { lang } }));
