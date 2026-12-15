// Builds mangoclient.com into dist/: the home page and the docs, in English (/) and German (/de/).
// No framework and no runtime dependency: plain HTML, one stylesheet, one small script, self-hosted fonts and images.
// Inputs: src/i18n/*.json (every string), content/docs/<lang>/**/*.md, data/release.json (scripts/fetch-release.mjs),
// data/mangoconfig.json (scripts/extract-mangoconfig.mjs), ../CHANGELOG.md, assets/.
import { readFileSync, writeFileSync, mkdirSync, rmSync, cpSync, existsSync, readdirSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { createHash } from 'node:crypto';
import { Marked } from 'marked';

const HERE = dirname(new URL(import.meta.url).pathname);
const OUT = join(HERE, 'dist');
const SITE = 'https://mangoclient.com';
const LINKS = { github: 'https://github.com/MangoMax3537/mangoclient', releases: 'https://github.com/MangoMax3537/mangoclient/releases', issues: 'https://github.com/MangoMax3537/mangoclient/issues', discord: 'https://discord.gg/XWNvJTZEWB', impressum: '/impressum.html' };
const LANGS = ['en', 'de'];
const read = (p) => readFileSync(join(HERE, p), 'utf8');
const json = (p) => JSON.parse(read(p));
const STR = Object.fromEntries(LANGS.map((l) => [l, json(`src/i18n/${l}.json`)]));
const release = json('data/release.json');
const mango = json('data/mangoconfig.json');
const contributors = json('data/contributors.json'); // scripts/fetch-contributors.mjs
const walls = json('assets/wallpapers/backgrounds.json').wallpapers;

// strings: t(lang, key, vars). A missing key fails the build, so the two languages stay in step.
function t(lang, key, vars = {}) {
  const s = STR[lang][key];
  if (s == null) throw new Error(`missing string ${lang}:${key}`);
  return s.replace(/\{(\w+)\}/g, (_, k) => (vars[k] ?? `{${k}}`));
}
for (const k of Object.keys(STR.en)) if (!(k in STR.de)) throw new Error(`de is missing ${k}`);
for (const k of Object.keys(STR.de)) if (!(k in STR.en)) throw new Error(`en is missing ${k}`);
const esc = (s) => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

// icons: Phosphor, bold weight, inlined from @phosphor-icons/core (never drawn by hand)
const iconCache = new Map();
function icon(name, cls = 'icon') {
  if (!iconCache.has(name)) {
    const svg = readFileSync(join(HERE, `node_modules/@phosphor-icons/core/assets/bold/${name}-bold.svg`), 'utf8');
    iconCache.set(name, svg.replace(/<svg[^>]*>/, '').replace(/<\/svg>\s*$/, '').replace(/<rect width="256" height="256" fill="none"\/>/, ''));
  }
  return `<svg class="${cls}" viewBox="0 0 256 256" aria-hidden="true" focusable="false">${iconCache.get(name)}</svg>`;
}

// brand logos (GitHub, Discord): Simple Icons (CC0), the official marks, not Phosphor look-alikes
function brand(name) {
  const svg = readFileSync(join(HERE, `node_modules/simple-icons/icons/${name}.svg`), 'utf8');
  const d = svg.match(/ d="([^"]+)"/)[1];
  return `<svg class="icon brand" viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path d="${d}"/></svg>`;
}

// assets: copied as they are; the stylesheet and script get a content hash in their name for long caching
rmSync(OUT, { recursive: true, force: true });
mkdirSync(OUT, { recursive: true });
cpSync(join(HERE, 'assets'), join(OUT, 'assets'), { recursive: true });
// static/: files served from the site root as they are (the existing impressum.html goes here)
if (existsSync(join(HERE, 'static'))) cpSync(join(HERE, 'static'), OUT, { recursive: true });
const hashed = (src, name, ext) => {
  const body = read(src);
  const h = createHash('sha256').update(body).digest('hex').slice(0, 10);
  writeFileSync(join(OUT, 'assets', `${name}.${h}.${ext}`), body);
  return `/assets/${name}.${h}.${ext}`;
};
const CSS = hashed('src/site.css', 'site', 'css');
const JS = hashed('src/site.js', 'site', 'js');

const fmtSize = (bytes, lang) => `${Math.round(bytes / 1e6).toLocaleString(lang === 'de' ? 'de-DE' : 'en-US')} MB`;
const fmtDate = (iso, lang) => new Date(iso).toLocaleDateString(lang === 'de' ? 'de-DE' : 'en-GB', { day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC' });
const prefix = (lang) => `/${lang}`; // every language has its own folder: /en/ and /de/; / sends you to one of them
const other = (lang) => (lang === 'en' ? 'de' : 'en');

// a screenshot of the real app, per language: assets/shots/<lang>/<name>.webp (+ -960)
function shot(lang, name, alt, { cls = 'notch', sizes = '(max-width: 899px) 120vw, 60vw', eager = false } = {}) {
  // in-game shots exist in the game's language only (English so far); a page in another language shows those rather than nothing
  const l = existsSync(join(HERE, `assets/shots/${lang}/${name}.webp`)) ? lang : 'en';
  const base = `/assets/shots/${l}/${name}`;
  if (!existsSync(join(HERE, `assets/shots/${l}/${name}.webp`))) throw new Error(`missing screenshot ${lang}/${name}`);
  const [w, h] = name.startsWith('ingame-') ? [1280, 720] : [1440, 900];
  return `<img class="${cls}" src="${base}.webp" srcset="${base}-960.webp 960w, ${base}.webp ${w}w" sizes="${sizes}" width="${w}" height="${h}" alt="${esc(alt)}"${l !== lang ? ` lang="${l}"` : ''}${eager ? ' fetchpriority="high"' : ' loading="lazy" decoding="async"'}>`;
}

function head(lang, { title, description, path, extra = '' }) {
  const alt = other(lang);
  const altPath = path.replace(/^\/(en|de)\//, `/${alt}/`);
  return `<!doctype html>
<html lang="${lang}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${esc(title)}</title>
<meta name="description" content="${esc(description)}">
<meta name="theme-color" content="#0b0c0e">
<link rel="canonical" href="${SITE}${path}">
<link rel="alternate" hreflang="${lang}" href="${SITE}${path}">
<link rel="alternate" hreflang="${alt}" href="${SITE}${altPath}">
<link rel="alternate" hreflang="x-default" href="${SITE}${lang === 'en' ? path : altPath}">
<link rel="icon" type="image/png" sizes="32x32" href="/assets/brand/32x32.png">
<link rel="icon" type="image/png" sizes="256x256" href="/assets/brand/256x256.png">
<link rel="apple-touch-icon" href="/assets/brand/256x256.png">
<meta property="og:title" content="${esc(title)}">
<meta property="og:description" content="${esc(description)}">
<meta property="og:image" content="${SITE}/assets/shots/${lang}/home.webp">
<meta property="og:locale" content="${lang === 'de' ? 'de_DE' : 'en_GB'}">
<link rel="preload" href="/assets/fonts/bricolage-latin.woff2" as="font" type="font/woff2" crossorigin>
<link rel="preload" href="/assets/fonts/inter-latin.woff2" as="font" type="font/woff2" crossorigin>
<link rel="stylesheet" href="${CSS}">
${extra}<script src="${JS}" defer></script>
</head>`;
}

function header(lang, current, path) {
  const p = prefix(lang);
  const alt = other(lang);
  const altPath = path.replace(/^\/(en|de)\//, `/${alt}/`);
  const nav = [
    ['launcher', `${p}/launcher/`], ['mangoconfig', `${p}/mangoconfig/`], ['docs', `${p}/docs/`], ['changelog', `${p}/docs/changelog/`], ['download', `${p}/download/`],
  ].map(([k, href]) => `<a href="${href}"${current === k ? ' aria-current="page"' : ''}>${t(lang, `nav.${k}`)}</a>`).join('');
  // shown by site.js only when the browser's language is the other one; written in that language
  const hint = `<div class="lang-hint" lang="${alt}" data-lang-hint="${alt}" hidden><div class="wrap">${icon('translate')}<span>${t(alt, 'langhint.text')}</span><a class="link" href="${altPath}" hreflang="${alt}" data-lang-go>${t(alt, 'langhint.go')}</a><button class="btn ghost small" type="button" data-lang-close aria-label="${esc(t(alt, 'langhint.close'))}">${icon('x')}</button></div></div>`;
  return `<a class="skip" href="#main">${t(lang, 'skip')}</a>
${hint}
<header class="site-head" data-open="false">
<div class="wrap">
<a class="brand" href="${p}/"><img src="/assets/brand/64x64.png" width="28" height="28" alt="">MangoClient</a>
<nav class="nav" id="site-nav" aria-label="${esc(t(lang, 'nav.label'))}">${nav}</nav>
<button class="btn menu-btn" type="button" aria-expanded="false" aria-controls="site-nav" data-menu>${icon('list')}<span>${t(lang, 'nav.menu')}</span></button>
<div class="head-end">
<a class="btn ghost small hide-sm" href="${LINKS.github}">${brand('github')}<span>${t(lang, 'nav.github')}</span></a>
<a class="btn ghost small hide-sm" href="${LINKS.discord}">${brand('discord')}<span>${t(lang, 'nav.discord')}</span></a>
</div>
</div>
</header>`;
}

function footer(lang, wallName, path) {
  const p = prefix(lang);
  const alt = other(lang);
  const altPath = path.replace(/^\/(en|de)\//, `/${alt}/`);
  return `<footer class="site-foot">
<div class="wrap">
<div class="foot-grid">
<div><a class="brand" href="${p}/"><img src="/assets/brand/64x64.png" width="28" height="28" alt="">MangoClient</a><p style="margin-top:12px;max-width:32em">${t(lang, 'foot.tag')}</p></div>
<div><h2>${t(lang, 'foot.product')}</h2><ul><li><a href="${p}/download/">${t(lang, 'nav.download')}</a></li><li><a href="${p}/launcher/">${t(lang, 'nav.launcher')}</a></li><li><a href="${p}/mangoconfig/">${t(lang, 'nav.mangoconfig')}</a></li><li><a href="${p}/docs/changelog/">${t(lang, 'nav.changelog')}</a></li></ul></div>
<div><h2>${t(lang, 'foot.docs')}</h2><ul><li><a href="${p}/docs/">${t(lang, 'docs.home')}</a></li><li><a href="${p}/docs/install/">${t(lang, 'dl.docs')}</a></li><li><a href="${p}/docs/troubleshooting/">${docTitle(lang, 'troubleshooting')}</a></li><li><a href="${p}/docs/privacy/">${docTitle(lang, 'privacy')}</a></li></ul></div>
<div><h2>${t(lang, 'foot.community')}</h2><ul><li><a href="${LINKS.github}">${brand('github')} GitHub</a></li><li><a href="${LINKS.discord}">${brand('discord')} Discord</a></li><li><a href="${LINKS.issues}">Issues</a></li><li><a href="${p}/impressum.html">${t(lang, 'foot.impressum')}</a></li><li><a href="${altPath}" hreflang="${alt}" lang="${alt}">${icon('translate')} ${t(alt, 'langName')}</a></li></ul></div>
</div>
<div class="foot-small"><span>© ${new Date().getFullYear()} MangoClient. ${t(lang, 'foot.rights')}</span><span>${t(lang, 'foot.disclaimer')}</span>${wallName ? `<span data-wall-name data-tpl="${esc(t(lang, 'foot.wallpaper', { name: '{name}' }))}">${esc(t(lang, 'foot.wallpaper', { name: wallName }))}</span>` : ''}</div>
</div>
</footer>`;
}

// loader and Modrinth names in running text get their logo in front, like in the launcher. Only text between tags inside
// <main> is touched (never attributes, code, scripts); Vanilla gets the launcher's own fallback, a cube.
const MARKS = {
  NeoForge: '<img class="mark" src="/assets/loaders/neoforge.png" width="16" height="16" alt="">',
  Forge: '<img class="mark" src="/assets/loaders/forge.svg" width="16" height="16" alt="">',
  Fabric: '<img class="mark" src="/assets/loaders/fabric.png" width="16" height="16" alt="">',
  Quilt: '<img class="mark" src="/assets/loaders/quilt.png" width="16" height="16" alt="">',
};
function markNames(html) {
  const a = html.indexOf('<main'); const b = html.lastIndexOf('</main>');
  if (a < 0 || b < 0) return html;
  const parts = html.slice(a, b).split(/(<[^>]+>)/);
  let skip = 0;
  for (let i = 0; i < parts.length; i++) {
    const p = parts[i];
    if (p.startsWith('<')) { if (/^<(code|pre|script|kbd|title|figcaption|h1)\b/.test(p)) skip++; else if (/^<\/(code|pre|script|kbd|title|figcaption|h1)>/.test(p)) skip--; continue; }
    if (skip > 0 || !p.trim()) continue;
    parts[i] = p.replace(/\b(NeoForge|Forge|Fabric|Quilt|Vanilla|Modrinth)\b(?! API)/g, (m) => {
      const mk = m === 'Vanilla' ? icon('cube', 'icon mark') : m === 'Modrinth' ? brand('modrinth').replace('class="icon brand"', 'class="icon brand mark modrinth"') : MARKS[m];
      return `<span class="named">${mk}${m}</span>`;
    });
  }
  return html.slice(0, a) + parts.join('') + html.slice(b);
}
// links to other sites open in a new tab (owner); file downloads from the release stay in place so no empty tab is left behind
const newTab = (html) => html.replace(/<a ([^>]*?)href="(https?:\/\/[^"]+)"([^>]*)>/g, (m, a, href, b) =>
  /\/releases\/download\//.test(href) || /target=/.test(a + b) ? m : `<a ${a}href="${href}"${b} target="_blank" rel="noopener">`);
const page = (file, html) => { html = newTab(markNames(html)); const f = join(OUT, file); mkdirSync(dirname(f), { recursive: true }); writeFileSync(f, html); };

// ---------------------------------------------------------------------------------------------------- home
const OS = { windows: 'windows-logo', mac: 'apple-logo', linux: 'linux-logo' };
function downloads(lang) {
  const by = (os) => release.builds.filter((b) => b.os === os);
  const fileRow = (b) => {
    const label = b.kind === 'dmg' ? t(lang, `dl.k.dmg.${b.arch}`) : t(lang, `dl.k.${b.kind}`);
    return `<li><a href="${b.asset.url}" data-build="${b.id}">${icon('download-simple')}<span class="what"><b>${esc(label)}</b><span data-rel-name>${esc(b.asset.name)}</span></span><span class="size" data-rel-size>${fmtSize(b.asset.size, lang)}</span></a></li>`;
  };
  const code = (cmd) => `<div class="code notch"><pre><code>${esc(cmd)}</code></pre><button class="btn small copy" type="button" data-copy data-label="${esc(t(lang, 'copy'))}" data-done-label="${esc(t(lang, 'copied'))}">${icon('copy')}<span>${t(lang, 'copy')}</span></button></div>`;
  const card = (os, req, note) => `<article class="dl-os nb" data-os="${os}">
<h3>${icon(OS[os])}${t(lang, `os.${os}`)}<span class="mine-tag" hidden>${t(lang, 'dl.mine')}</span></h3>
<p class="req">${t(lang, req)}</p>
<ul class="dl-files">${by(os).map(fileRow).join('')}</ul>
<div class="dl-note">${note}</div>
</article>`;
  return `<div class="dl-grid">
${card('windows', 'dl.win.req', `<p>${t(lang, 'dl.winNote')}</p>`)}
${card('mac', 'dl.mac.req', `<p>${t(lang, 'dl.macNote')}</p>${code('xattr -cr /Applications/MangoClient.app')}`)}
${card('linux', 'dl.linux.req', `<p>${t(lang, 'dl.linuxNote')}</p>${code(`chmod +x ${by('linux').find((b) => b.kind === 'appimage')?.asset.name ?? 'MangoClient.AppImage'}`).replace('<code>', '<code data-rel-chmod>')}`)}
</div>
<ul class="facts icons dl-meta"><li>${icon('tag')}<span data-rel-version>${release.version}</span></li><li>${icon('shield-check')}<a class="link" data-rel-sums href="${release.checksums?.url ?? release.url}">${t(lang, 'dl.sums')}</a></li><li>${brand('github')}<a class="link" href="${LINKS.releases}">${t(lang, 'dl.all')}</a></li><li>${icon('book-open')}<a class="link" href="${prefix(lang)}/docs/install/">${t(lang, 'dl.docs')}</a></li></ul>`;
}

function feats(lang, base, n, icons) {
  return `<ul class="feat">${Array.from({ length: n }, (_, i) => `<li>${icon(icons[i])}<h3>${t(lang, `${base}.f${i + 1}.t`)}</h3><p>${t(lang, `${base}.f${i + 1}.d`)}</p></li>`).join('')}</ul>`;
}

function moduleBoard(lang) {
  const cats = mango.categories;
  const tabs = cats.map((c, i) => `<button type="button" role="tab" id="mt-${c.id}" aria-controls="mp-${c.id}" aria-selected="${i === 0}" tabindex="${i === 0 ? 0 : -1}">${esc(c.name[lang])}</button>`).join('');
  const panels = cats.map((c, i) => `<div role="tabpanel" id="mp-${c.id}" aria-labelledby="mt-${c.id}"${i === 0 ? '' : ' hidden'}>
<p class="menu-foot" style="margin:0 0 12px">${esc(c.desc[lang])}</p>
<ul class="mods" style="list-style:none;margin:0;padding:0">${c.entries.map((e) => `<li class="mod nb"><span class="mod-icon${e.slash ? ' slash' : ''}">${icon(e.icon)}</span><h4>${esc(e.name[lang])}</h4><p>${esc(e.desc[lang])}</p><button class="toggle" type="button" aria-pressed="${e.on}" aria-label="${esc(e.name[lang])}" data-on="${esc(t(lang, 'mc.enabled'))}" data-off="${esc(t(lang, 'mc.disabled'))}">${t(lang, e.on ? 'mc.enabled' : 'mc.disabled')}</button></li>`).join('')}</ul>
</div>`).join('');
  return `<section class="menu nb" aria-label="${esc(t(lang, 'mc.menuLabel'))}">
<div class="menu-top"><img src="/assets/brand/64x64.png" width="28" height="28" alt=""><b>MangoConfig</b><span class="facts" style="margin-left:auto"><span>${mango.modVersion}</span></span></div>
<div class="menu-tabs" role="tablist" aria-label="MangoConfig">${tabs}</div>
${panels}
<p class="menu-foot">${t(lang, 'mc.menuFoot')}</p>
</section>`;
}

function versionPicker(lang) {
  const shown = ['26.4', '26.3', '26.2', '26.1.2', '1.21.11', '1.21.10', '1.21.4', '1.20.6', '1.20.1', '1.19.4'].filter((v) => mango.versions.includes(v));
  const loaders = ['fabric', 'quilt', 'forge', 'neoforge'];
  const LN = { fabric: 'Fabric', quilt: 'Quilt', forge: 'Forge', neoforge: 'NeoForge' };
  const radio = (name, v, label, checked) => `<label><input type="radio" name="${name}" value="${v}"${checked ? ' checked' : ''}><span>${label}</span></label>`;
  const data = { versions: mango.versions, web: mango.webMenu, mod: mango.modVersion, walls, loaders: LN,
    s: Object.fromEntries(['mc.v.web', 'mc.v.webD', 'mc.v.noweb', 'mc.v.nowebD', 'mc.v.loader', 'mc.v.loaderD', 'mc.v.wall'].map((k) => [k, t(lang, k)])) };
  return `<form class="picker" data-picker>
<h3 style="font-size:var(--fs-xl)">${t(lang, 'mc.pickTitle')}</h3>
<fieldset><legend>${t(lang, 'mc.pickVersion')}</legend><div class="seg">${shown.map((v) => radio('mcv', v, v, v === '1.21.11')).join('')}</div></fieldset>
<fieldset><legend>${t(lang, 'mc.pickLoader')}</legend><div class="seg">${loaders.map((l) => radio('mcl', l, LN[l], l === 'fabric')).join('')}</div></fieldset>
<div class="verdict nb" aria-live="polite" data-verdict><b><span class="sq ok"></span><span data-v-title>${t(lang, 'mc.v.web')}</span></b><p data-v-text>${esc(t(lang, 'mc.v.webD', { mod: mango.modVersion, mc: '1.21.11' }))}</p><span class="wall-name" data-v-wall></span></div>
<script type="application/json" data-picker-data>${JSON.stringify(data).replace(/</g, '\\u003c')}</script>
</form>`;
}

const HERO_WALL = walls.find((w) => w.file === 'taiga-aurora');
const ramRowsFor = (lang) => [['perf.ram.r1', t(lang, 'perf.ram.v1')], ['perf.ram.r2', '3 GB'], ['perf.ram.r3', '4 GB'], ['perf.ram.r4', '5 GB'], ['perf.ram.r5', '6 GB']];
// release data for site.js (hero button, download rows); it refreshes them live from GitHub
function releaseData(lang) {
  const builds = Object.fromEntries(release.builds.map((b) => [b.id, { url: b.asset.url, name: b.asset.name, size: fmtSize(b.asset.size, lang) }]));
  const icons = Object.fromEntries(['tag', 'app-window', 'package', 'cpu', 'hard-drive', 'windows-logo', 'apple-logo', 'linux-logo'].map((n) => [n, icon(n)]));
  const d = { icons, repo: 'MangoMax3537/mangoclient', lang, builds, os: Object.fromEntries(['windows', 'mac', 'linux'].map((o) => [o, t(lang, 'cta.download', { os: t(lang, `os.${o}`) })])), phone: t(lang, 'hero.phoneNote'), unknown: t(lang, 'hero.unknownNote'), all: t(lang, 'cta.downloads') };
  return `<script type="application/json" data-hero-data>${JSON.stringify(d).replace(/</g, '\\u003c')}</script>`;
}
function shell(lang, current, path, title, description, body, extra = '') {
  return `${head(lang, { title, description, path, extra })}
<body>
${header(lang, current, path)}
<main id="main">
${body}
</main>
${footer(lang, current === '' ? HERO_WALL.label : null, path)}
</body>
</html>
`;
}

function home(lang) {
  const p = prefix(lang);
  const path = `/${lang}/`;
  const hero = `<section class="hero" aria-labelledby="hero-title">
<div class="hero-wall"><img data-hero-wall data-walls="${esc(JSON.stringify(walls.map((w) => [w.file, w.label])))}" src="/assets/wallpapers/${HERO_WALL.file}.webp" srcset="/assets/wallpapers/${HERO_WALL.file}-800.webp 800w, /assets/wallpapers/${HERO_WALL.file}.webp 1920w" sizes="100vw" alt=""></div>
<div class="wrap">
<div class="hero-copy">
<h1 id="hero-title"><img class="hero-mark" src="/assets/brand/256x256.png" width="256" height="256" alt="">${t(lang, 'hero.title')}</h1>
<p class="hero-lede">${t(lang, 'hero.lede')}</p>
<div class="hero-actions">
<div class="hero-cta">
<a class="btn accent big" href="${p}/download/" data-primary>${icon('download-simple')}<span data-primary-label>${t(lang, 'cta.downloads')}</span></a>
<a class="link" href="${p}/download/" data-other>${t(lang, 'hero.other')}</a>
</div>
<ul class="facts icons" data-primary-facts><li>${icon('tag')}<span data-rel-version>${release.version}</span></li><li>${icon('windows-logo')}Windows</li><li>${icon('apple-logo')}macOS</li><li>${icon('linux-logo')}Linux</li></ul>
</div>
<p class="hero-note" data-primary-note hidden></p>
${releaseData(lang)}
</div>
<div class="hero-shots">
<figure class="hero-shot back">${shot(lang, 'home', t(lang, 'hero.shotAlt'), { cls: 'shot-img', eager: true, sizes: '(max-width: 899px) 92vw, 52vw' })}</figure>
<figure class="hero-shot front">${shot(lang, 'cosmetics', t(lang, 'accounts.shotAlt'), { cls: 'shot-img', sizes: '(max-width: 899px) 60vw, 28vw' })}</figure>
</div>
</div>
<div class="hero-edge step-edge" aria-hidden="true"></div>
</section>`;
  const key = `<section class="sec" id="what" aria-labelledby="what-title">
<div class="wrap">
<div class="split">
<div>
<h2 id="what-title" class="sr-only">${t(lang, 'home.keyTitle')}</h2>
<ul class="feat key">${[['stack', 1, '/launcher/'], ['game-controller', 2, '/mangoconfig/'], ['lock-key', 3, '/launcher/#privacy']].map(([ic, i, href]) => `<li>${icon(ic)}<h3>${t(lang, `home.key${i}.t`)}</h3><p>${t(lang, `home.key${i}.d`)} <a class="link" href="${p}${href}">${t(lang, `home.key${i}.more`)}</a></p></li>`).join('')}</ul>
</div>
<figure class="shot">${shot(lang, 'discover', t(lang, 'launcher.shotAlt'))}<figcaption>${t(lang, 'home.want')} <a class="link want" href="${p}/download/">${t(lang, 'home.wantLink')}</a></figcaption></figure>
</div>
</div>
</section>`;
  const gh = `<section class="sec gh" aria-labelledby="gh-title">
<div class="wrap">
<div class="gh-head">
<div class="gh-left">
<h2 id="gh-title">${t(lang, 'gh.title')}</h2>
<ul class="avatars" aria-label="${esc(t(lang, 'gh.people'))}">${contributors.map((c) => `<li><a href="${c.url}" data-name="${esc(c.login)}" aria-label="${esc(c.login)}"><img src="${c.avatar}" width="56" height="56" alt=""></a></li>`).join('')}</ul>
<p class="gh-bug">${icon('bug')}${t(lang, 'gh.bug')} <a class="link" href="${LINKS.issues}">${t(lang, 'gh.bugLink')}</a></p>
</div>
<a class="btn accent big" href="${LINKS.github}">${brand('github')}<span>${t(lang, 'gh.cta')}</span></a>
</div>
<div class="legal">
<h3>${t(lang, 'gh.l.title')}</h3>
<p>${t(lang, 'gh.l.code', { link: `<a href="${LINKS.github}">${t(lang, 'gh.l.codeLink')}</a>` })}</p>
<p>${t(lang, 'gh.l.assets')}</p>
<p>${t(lang, 'gh.l.site', { link: `<a href="${LINKS.github}">${t(lang, 'gh.l.siteLink')}</a>` })}</p>
</div>
</div>
</section>`;
  return shell(lang, '', path, t(lang, 'meta.title'), t(lang, 'meta.description'), hero + '\n' + key + '\n' + gh,
    '');
}

function launcherPage(lang) {
  const p = prefix(lang);
  const path = `${p}/launcher/`;
  const ramRows = ramRowsFor(lang);
  return shell(lang, 'launcher', path, `${t(lang, 'nav.launcher')} · MangoClient`, t(lang, 'launcher.lede'), `<section class="sec page-top" id="launcher" aria-labelledby="launcher-title">
<div class="wrap">
<div class="sec-head"><p class="kicker">${icon('squares-four')}${t(lang, 'launcher.kicker')}</p><h1 id="launcher-title">${t(lang, 'launcher.title')}</h1><p>${t(lang, 'launcher.lede')}</p></div>
<div class="split">
${feats(lang, 'launcher', 5, ['stack', 'list-checks', 'file', 'package', 'hard-drives'])}
<figure class="shot">${shot(lang, 'discover', t(lang, 'launcher.shotAlt'))}<figcaption>${t(lang, 'launcher.shotCaption')} <a class="link" href="${p}/docs/content/">${t(lang, 'nav.docs')}</a></figcaption></figure>
</div>
</div>
</section>
<section class="sec" id="accounts" aria-labelledby="accounts-title">
<div class="wrap">
<div class="sec-head"><p class="kicker">${icon('users')}${t(lang, 'accounts.kicker')}</p><h2 id="accounts-title">${t(lang, 'accounts.title')}</h2><p>${t(lang, 'accounts.lede')}</p></div>
<div class="split flip">
<figure class="shot">${shot(lang, 'cosmetics', t(lang, 'accounts.shotAlt'))}<figcaption>${t(lang, 'accounts.shotCaption')}</figcaption></figure>
${feats(lang, 'accounts', 3, ['microsoft-outlook-logo', 'user', 't-shirt'])}
</div>
</div>
</section>
<section class="sec" id="performance" aria-labelledby="perf-title">
<div class="wrap">
<div class="sec-head"><p class="kicker">${icon('cpu')}${t(lang, 'perf.kicker')}</p><h2 id="perf-title">${t(lang, 'perf.title')}</h2><p>${t(lang, 'perf.lede')}</p></div>
<div class="cols">
<div><h3>${t(lang, 'perf.javaT')}</h3><p>${t(lang, 'perf.java1')}</p><p>${t(lang, 'perf.java2')}</p></div>
<div><h3>${t(lang, 'perf.ramT')}</h3><p>${t(lang, 'perf.ram1')}</p>
<div class="tbl-box"><table class="tbl"><thead><tr><th scope="col">${t(lang, 'perf.ramHead1')}</th><th scope="col" class="num">${t(lang, 'perf.ramHead2')}</th></tr></thead><tbody>${ramRows.map(([k, v]) => `<tr><td>${t(lang, k)}</td><td class="num">${v}</td></tr>`).join('')}</tbody></table></div>
</div>
</div>
</div>
</section>
<section class="sec" id="privacy" aria-labelledby="priv-title">
<div class="wrap">
<div class="sec-head"><p class="kicker">${icon('lock-key')}${t(lang, 'priv.kicker')}</p><h2 id="priv-title">${t(lang, 'priv.title')}</h2><p>${t(lang, 'priv.lede')}</p></div>
<div class="cols">
<div><h3>${t(lang, 'priv.tokT')}</h3><p>${t(lang, 'priv.tok1')}</p><p>${t(lang, 'priv.tok2')}</p></div>
<div><h3>${t(lang, 'priv.pingT')}</h3><p>${t(lang, 'priv.ping1')}</p>
<div class="code notch" style="margin-top:var(--s-4)"><pre><code>POST /v1/launcher
{ "id": "&lt;random install id&gt;", "version": "${release.version}", "os": "&lt;platform&gt;" }</code></pre></div>
<p><a class="link" href="${p}/docs/privacy/">${t(lang, 'priv.more')}</a></p></div>
</div>
</div>
</section>`);
}

function mangoconfigPage(lang) {
  const p = prefix(lang);
  const path = `${p}/mangoconfig/`;
  return shell(lang, 'mangoconfig', path, `MangoConfig · MangoClient`, t(lang, 'mc.lede'), `<section class="sec page-top mc" id="mangoconfig" aria-labelledby="mc-title">
<div class="mc-wall"><img data-mc-wall src="/assets/wallpapers/badlands.webp" srcset="/assets/wallpapers/badlands-800.webp 800w, /assets/wallpapers/badlands.webp 1920w" sizes="100vw" alt="" loading="lazy"></div>
<div class="wrap">
<div class="sec-head"><p class="kicker">${icon('game-controller')}${t(lang, 'mc.kicker')}</p><h1 id="mc-title">${t(lang, 'mc.title')}</h1><p>${t(lang, 'mc.lede')}</p></div>
<figure class="mc-shot">${shot(lang, 'ingame-hud-play', t(lang, 'mc.shotAlt'), { sizes: '(max-width: 1280px) 100vw, 1280px' })}<figcaption>${t(lang, 'mc.shotCaption')}</figcaption></figure>
<div class="board">
${moduleBoard(lang)}
<div>
${versionPicker(lang)}
<ul class="feat" style="margin-top:var(--s-6)">${[1, 2, 3, 4, 5, 6].map((i) => `<li>${icon(['cards', 'layout', 'sliders-horizontal', 'monitor', 'music-notes', 'toggle-left'][i - 1])}<h3>${t(lang, `mc.i${i}.t`)}</h3><p>${t(lang, `mc.i${i}.d`)}</p></li>`).join('')}</ul>
</div>
</div>
</div>
</section>`);
}

function impressumPage(lang) {
  const path = `/${lang}/impressum.html`;
  const body = readFileSync(join(HERE, `content/legal/impressum${lang === 'en' ? '-en' : ''}.html`), 'utf8').replace(/<!--[\s\S]*?-->\n?/, '');
  return shell(lang, 'impressum', path, `Impressum · MangoClient`, 'Impressum', `<section class="sec page-top"><div class="wrap"><div class="doc" style="padding:0">\n<h1>Impressum</h1>\n<div class="prose">${body.replace('<h2>Impressum</h2>\n', '')}</div>\n</div></div></section>`);
}

function downloadPage(lang) {
  const p = prefix(lang);
  const path = `${p}/download/`;
  return shell(lang, 'download', path, `${t(lang, 'nav.download')} · MangoClient`, t(lang, 'dl.lede', { version: release.version, date: fmtDate(release.published, lang) }), `<section class="sec page-top" id="download" aria-labelledby="dl-title">
<div class="wrap">
<div class="sec-head"><p class="kicker">${icon('download-simple')}${t(lang, 'dl.kicker')}</p><h1 id="dl-title">${t(lang, 'dl.title')}</h1><p>${t(lang, 'dl.lede', { version: `<span data-rel-version>${release.version}</span>`, date: `<span data-rel-date>${fmtDate(release.published, lang)}</span>` })}</p></div>
${downloads(lang)}
${releaseData(lang)}
</div>
</section>`);
}

// ---------------------------------------------------------------------------------------------------- docs
const NAV = json('content/docs/nav.json'); // [{ section: 'start', pages: ['install', ...] }]
const DOCS = {}; // lang -> slug -> { title, description, body(md), section }
function frontmatter(src) {
  const m = src.match(/^---\n([\s\S]*?)\n---\n/);
  if (!m) return [{}, src];
  const meta = Object.fromEntries(m[1].split('\n').filter(Boolean).map((l) => { const i = l.indexOf(':'); return [l.slice(0, i).trim(), l.slice(i + 1).trim()]; }));
  return [meta, src.slice(m[0].length)];
}
for (const lang of LANGS) {
  DOCS[lang] = {};
  for (const { section, pages } of NAV) for (const slug of pages) {
    if (slug === 'changelog') { DOCS[lang][slug] = changelogDoc(lang); DOCS[lang][slug].section = section; continue; }
    const f = join(HERE, `content/docs/${lang}/${slug}.md`);
    if (!existsSync(f)) throw new Error(`missing doc ${lang}/${slug}.md`);
    const [meta, body] = frontmatter(readFileSync(f, 'utf8'));
    DOCS[lang][slug] = { title: meta.title, description: meta.description, body, section };
  }
  const idx = join(HERE, `content/docs/${lang}/index.md`);
  const [meta, body] = frontmatter(readFileSync(idx, 'utf8'));
  DOCS[lang].index = { title: meta.title, description: meta.description, body, section: null };
}
function docTitle(lang, slug) { return DOCS[lang]?.[slug]?.title ?? slug; }

function changelogDoc(lang) {
  const src = readFileSync(join(HERE, '../CHANGELOG.md'), 'utf8');
  const title = lang === 'de' ? 'Changelog' : 'Changelog';
  const intro = lang === 'de'
    ? 'Alle Versionen von MangoClient und MangoConfig, neueste zuerst. Der Changelog wird auf Englisch geführt.\n\n'
    : 'Every MangoClient and MangoConfig version, newest first.\n\n';
  // the file's ### headings become this page's h2 sections
  return { title, description: lang === 'de' ? 'Was sich in jeder Version geändert hat.' : 'What changed in each version.', body: intro + src.replace(/^### /gm, '## '), lang: 'en' };
}

const slugify = (s) => s.toLowerCase().replace(/<[^>]+>/g, '').replace(/[`*_]/g, '').replace(/ä/g, 'ae').replace(/ö/g, 'oe').replace(/ü/g, 'ue').replace(/ß/g, 'ss').replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');

function renderDoc(lang, slug) {
  const doc = DOCS[lang][slug];
  const toc = [];
  const used = new Set();
  const marked = new Marked({ gfm: true });
  const vars = { version: release.version, mod: mango.modVersion, mcOldest: mango.versions[mango.versions.length - 1], mcNewest: mango.versions[0], webMenu: mango.webMenu.slice().reverse().join(', '), mcList: mango.versions.slice().reverse().join(', ') };
  const body = doc.body.replace(/\{\{(\w+)\}\}/g, (_, k) => { if (!(k in vars)) throw new Error(`unknown {{${k}}} in ${lang}/${slug}`); return vars[k]; });
  marked.use({
    renderer: {
      heading({ tokens, depth }) {
        const text = this.parser.parseInline(tokens);
        let id = slugify(text); let n = 2; while (used.has(id)) id = `${slugify(text)}-${n++}`; used.add(id);
        if (depth === 2 || depth === 3) toc.push({ depth, id, text: text.replace(/<[^>]+>/g, '') });
        return `<h${depth} id="${id}">${text}</h${depth}>\n`;
      },
      code({ text, lang: l }) {
        return `<div class="code notch"><pre><code${l ? ` data-lang="${esc(l)}"` : ''}>${esc(text)}</code></pre><button class="btn small copy" type="button" data-copy data-label="${esc(t(lang, 'copy'))}" data-done-label="${esc(t(lang, 'copied'))}">${icon('copy')}<span>${t(lang, 'copy')}</span></button></div>\n`;
      },
      blockquote({ tokens }) {
        const inner = this.parser.parse(tokens);
        const m = inner.match(/^<p>\[!(NOTE|TIP|WARNING|DANGER)\]\s*/);
        if (!m) return `<blockquote>${inner}</blockquote>\n`;
        const kind = m[1].toLowerCase();
        const ic = { note: 'info', tip: 'lightbulb', warning: 'warning', danger: 'warning-octagon' }[kind];
        return `<aside class="callout nb" data-kind="${kind}">${icon(ic)}<div><p><b>${t(lang, `call.${kind}`)}.</b> ${inner.slice(m[0].length)}</div></aside>\n`;
      },
      image({ href, text, title }) {
        if (href.startsWith('shot:')) return `<figure>${shot(lang, href.slice(5), text, { sizes: '(max-width: 899px) 100vw, 46rem' })}${title ? `<figcaption>${esc(title)}</figcaption>` : ''}</figure>`;
        throw new Error(`only shot: images are allowed (${href})`);
      },
      link({ href, tokens }) {
        const text = this.parser.parseInline(tokens);
        const h = href.startsWith('doc:') ? `${prefix(lang)}/docs/${href.slice(4)}` : href;
        return `<a href="${esc(h)}">${text}</a>`;
      },
      paragraph({ tokens }) {
        const inner = this.parser.parseInline(tokens);
        return /^<figure>/.test(inner) ? inner : `<p>${inner}</p>\n`;
      },
    },
  });
  const html = marked.parse(body);
  return { html, toc };
}

function docsNav(lang, current) {
  const p = prefix(lang);
  return NAV.map(({ section, pages }) => `<h2>${t(lang, `docs.s.${section}`)}</h2><ul>${pages.map((s) => `<li><a href="${p}/docs/${s}/"${s === current ? ' aria-current="page"' : ''}>${esc(docTitle(lang, s))}</a></li>`).join('')}</ul>`).join('');
}

const ORDER = NAV.flatMap((n) => n.pages);
const searchIndex = { en: [], de: [] };
function docPage(lang, slug) {
  const doc = DOCS[lang][slug];
  const p = prefix(lang);
  const path = slug === 'index' ? `${p}/docs/` : `${p}/docs/${slug}/`;
  const { html, toc } = renderDoc(lang, slug);
  const i = ORDER.indexOf(slug);
  const prev = slug === 'index' ? null : i > 0 ? ORDER[i - 1] : 'index';
  const next = slug === 'index' ? ORDER[0] : ORDER[i + 1];
  const pager = `<nav class="pager" aria-label="${esc(t(lang, 'docs.prev'))} / ${esc(t(lang, 'docs.next'))}">${prev ? `<a class="nb prev" href="${prev === 'index' ? `${p}/docs/` : `${p}/docs/${prev}/`}" rel="prev"><span>${t(lang, 'docs.prev')}</span><b>${esc(docTitle(lang, prev))}</b></a>` : ''}${next ? `<a class="nb next" href="${p}/docs/${next}/" rel="next"><span>${t(lang, 'docs.next')}</span><b>${esc(docTitle(lang, next))}</b></a>` : ''}</nav>`;
  const text = html.replace(/<(script|style)[\s\S]*?<\/\1>/g, '').replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim();
  searchIndex[lang].push({ t: doc.title, u: path, s: doc.section ? t(lang, `docs.s.${doc.section}`) : t(lang, 'docs.title'), h: toc.map((x) => [x.text, x.id]), x: text.slice(0, 6000) });
  const crumbs = doc.section ? `<p class="crumbs"><a class="link" href="${p}/docs/">${t(lang, 'docs.title')}</a> / ${t(lang, `docs.s.${doc.section}`)}</p>` : '';
  page(join(path.slice(1), 'index.html'), `${head(lang, { title: `${doc.title} · MangoClient ${t(lang, 'docs.title')}`, description: doc.description ?? '', path })}
<body>
${header(lang, slug === 'changelog' ? 'changelog' : 'docs', path)}
<div class="docs" data-nav="closed">
<aside class="docs-side" aria-label="${esc(t(lang, 'docs.nav'))}">
<div class="search" data-search data-index="/assets/search-${lang}.json" data-none="${esc(t(lang, 'docs.noResults'))}" style="margin-top:var(--s-5)">
<label class="sr-only" for="q">${t(lang, 'docs.search')}</label>
<input id="q" type="search" placeholder="${esc(t(lang, 'docs.searchPh'))}" autocomplete="off" role="combobox" aria-expanded="false" aria-controls="q-results" aria-autocomplete="list"><kbd aria-hidden="true">/</kbd>
<ul class="results" id="q-results" role="listbox" hidden></ul>
</div>
<button class="btn docs-toggle" type="button" aria-expanded="false" aria-controls="docs-nav" data-docs-toggle><span>${t(lang, 'docs.browse')}</span>${icon('caret-down')}</button>
<nav class="docs-nav" id="docs-nav">${docsNav(lang, slug)}</nav>
</aside>
<main id="main" class="doc"${doc.lang && doc.lang !== lang ? ` lang="${doc.lang}"` : ''}>
${crumbs}
<h1>${esc(doc.title)}</h1>
${doc.description ? `<p class="lede">${esc(doc.description)}</p>` : ''}
<div class="prose">${html}</div>
${pager}
<p class="edit-row">${t(lang, 'docs.edit')} <a class="link" href="${LINKS.discord}">Discord</a> / <a class="link" href="${LINKS.issues}">GitHub</a></p>
</main>
${toc.length > 1 ? `<nav class="toc" aria-label="${esc(t(lang, 'docs.onPage'))}"><h2>${t(lang, 'docs.onPage')}</h2><ul>${toc.filter((x) => slug !== 'changelog' || x.depth === 2).slice(0, 40).map((x) => `<li class="l${x.depth}"><a href="#${x.id}">${esc(x.text)}</a></li>`).join('')}</ul></nav>` : '<div></div>'}
</div>
${footer(lang, null, path)}
</body>
</html>
`);
}

// ---------------------------------------------------------------------------------------------------- write
for (const lang of LANGS) {
  page(`${lang}/index.html`, home(lang));
  page(`${lang}/launcher/index.html`, launcherPage(lang));
  page(`${lang}/mangoconfig/index.html`, mangoconfigPage(lang));
  page(`${lang}/download/index.html`, downloadPage(lang));
  page(`${lang}/impressum.html`, impressumPage(lang));
  docPage(lang, 'index');
  for (const slug of ORDER) docPage(lang, slug);
  writeFileSync(join(OUT, `assets/search-${lang}.json`), JSON.stringify(searchIndex[lang]));
}
const urls = LANGS.flatMap((l) => [`${prefix(l)}/`, `${prefix(l)}/launcher/`, `${prefix(l)}/mangoconfig/`, `${prefix(l)}/download/`, `${prefix(l)}/docs/`, ...ORDER.map((s) => `${prefix(l)}/docs/${s}/`)]);
writeFileSync(join(OUT, 'sitemap.xml'), `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n${urls.map((u) => `<url><loc>${SITE}${u}</loc></url>`).join('\n')}\n</urlset>\n`);
writeFileSync(join(OUT, 'robots.txt'), `User-agent: *\nAllow: /\nSitemap: ${SITE}/sitemap.xml\n`);
// / and the old addresses send you on: German browsers to /de/, everyone else to /en/ (script), /en/ without script
const ROOT_JS = hashed('src/root.js', 'root', 'js');
const forward = (to) => `<!doctype html><html lang="en"><head><meta charset="utf-8"><title>MangoClient</title><meta name="robots" content="noindex"><link rel="canonical" href="${SITE}/en${to}"><script src="${ROOT_JS}" data-to="${to}"></script><meta http-equiv="refresh" content="1; url=/en${to}"><link rel="stylesheet" href="${CSS}"></head><body><main class="wrap" style="padding:48px 0"><p><a href="/en${to}">MangoClient (English)</a> · <a href="/de${to}" hreflang="de" lang="de">MangoClient (Deutsch)</a></p></main></body></html>`;
writeFileSync(join(OUT, 'index.html'), forward('/'));
writeFileSync(join(OUT, 'impressum.html'), forward('/impressum.html'));
for (const sub of ['launcher', 'mangoconfig', 'download', 'docs']) { mkdirSync(join(OUT, sub), { recursive: true }); writeFileSync(join(OUT, sub, 'index.html'), forward(`/${sub}/`)); }
// a frame page for screenshots at widths a desktop browser window cannot reach (360 px); not linked anywhere
writeFileSync(join(OUT, '_frame.html'), '<!doctype html><meta charset=utf-8><link rel=stylesheet href=/_frame.css><iframe id=f></iframe><script src=/_frame.js></script>');
writeFileSync(join(OUT, '_frame.css'), 'html,body{margin:0;background:#000}iframe{border:0;display:block}');
writeFileSync(join(OUT, '_frame.js'), 'const q=new URLSearchParams(location.search);const f=document.getElementById("f");f.width=q.get("w");f.height=q.get("h")||800;f.src=q.get("u");');
console.log(`built ${urls.length} pages into dist/ (release ${release.version}, MangoConfig ${mango.modVersion})`);
