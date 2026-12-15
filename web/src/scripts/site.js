// mangoclient.com: the few behaviours the pages need. No dependencies, no tracking, nothing loaded from another host.
// Every feature here is an enhancement: without script the page still shows every download and every doc.
(() => {
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => [...r.querySelectorAll(s)];

  // ---- header menu (phones) ----
  const head = $('.site-head');
  const menuBtn = $('[data-menu]');
  menuBtn?.addEventListener('click', () => {
    const open = head.dataset.open !== 'true';
    head.dataset.open = String(open);
    menuBtn.setAttribute('aria-expanded', String(open));
  });
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && head?.dataset.open === 'true') { head.dataset.open = 'false'; menuBtn.setAttribute('aria-expanded', 'false'); menuBtn.focus(); }
  });

  // ---- which computer is this? (only to pick the primary button; every build stays listed) ----
  function detectOs() {
    const ua = navigator.userAgent;
    const plat = navigator.userAgentData?.platform || navigator.platform || '';
    const mobile = navigator.userAgentData?.mobile || /Android|iPhone|iPad|iPod|Mobile/i.test(ua) || (/Mac/.test(plat) && navigator.maxTouchPoints > 1);
    if (mobile) return 'phone';
    if (/Win/i.test(plat) || /Windows/i.test(ua)) return 'windows';
    if (/Mac/i.test(plat) || /Mac OS X/i.test(ua)) return 'mac';
    if (/Linux|X11|CrOS/i.test(plat) || /Linux/i.test(ua)) return 'linux';
    return 'unknown';
  }
  const os = new URLSearchParams(location.search).get('os') || detectOs(); // ?os= only for screenshots of each case
  document.documentElement.dataset.os = os;
  const heroData = $('[data-hero-data]');
  const hero = heroData ? JSON.parse(heroData.textContent) : null;
  // the primary button and the facts under it, from a release ({ version, builds: { id: { url, name, size } } })
  function fillHero(rel) {
    if (!hero) return;
    const btn = $('[data-primary]');
    const facts = $('[data-primary-facts]');
    const note = $('[data-primary-note]');
    if (!btn) return; // pages without the hero button (download page)
    const build = { windows: rel.builds.windows, mac: rel.builds['mac-arm'], linux: rel.builds['linux-appimage'] }[os];
    if (!build) { note.textContent = os === 'phone' ? hero.phone : hero.unknown; note.hidden = false; return; }
    btn.href = build.url;
    // "Download for <logo> Linux": the system's logo sits right before its name (icon markup comes from the build)
    const label = $('[data-primary-label]');
    // "Download for <logo>": the system shows as its logo only, big enough to read; screen readers get the full name
    const [before, after] = hero.os[os].split(hero.osName[os]);
    label.replaceChildren(document.createTextNode(before.trimEnd()));
    label.insertAdjacentHTML('beforeend', `<span class="os-in os-${os}" title="${hero.osName[os]}">${hero.icons[{ windows: 'windows-logo', mac: 'apple-logo', linux: 'linux-logo' }[os]]}</span>`);
    if (after?.trim()) label.append(document.createTextNode(after));
    btn.setAttribute('aria-label', hero.os[os]);
    const rows = {
      windows: [['tag', rel.version], ['windows-logo', 'Windows 10, 11'], ['cpu', '64-bit'], ['hard-drive', build.size]],
      mac: [['tag', rel.version], ['apple-logo', 'Apple Silicon'], ['app-window', 'macOS 11+'], ['hard-drive', build.size]],
      linux: [['tag', rel.version], ['package', 'AppImage'], ['cpu', 'x86_64'], ['hard-drive', build.size]],
    }[os];
    facts.replaceChildren(...rows.map(([ic, text]) => {
      const li = document.createElement('li');
      li.innerHTML = hero.icons[ic]; // icon markup comes from the build, not from the network
      const span = document.createElement('span'); span.textContent = text; li.append(span);
      return li;
    }));
  }
  // the latest release, live from GitHub (the page's own build data is the fallback). Cached for the session.
  const fmtSize = (b) => `${Math.round(b / 1e6).toLocaleString(hero?.lang === 'de' ? 'de-DE' : 'en-US')} MB`;
  const fmtDate = (iso) => new Date(iso).toLocaleDateString(hero?.lang === 'de' ? 'de-DE' : 'en-GB', { day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC' });
  const PICK = { windows: /_x64-setup\.exe$/, 'mac-arm': /_aarch64\.dmg$/, 'mac-intel': /_x64\.dmg$/, 'linux-appimage': /_amd64\.AppImage$/, 'linux-deb': /_amd64\.deb$/ };
  function fromGithub(r) {
    const builds = {};
    for (const [id, re] of Object.entries(PICK)) {
      const a = r.assets.find((x) => re.test(x.name));
      if (a) builds[id] = { url: a.browser_download_url, name: a.name, size: fmtSize(a.size) };
    }
    const sums = r.assets.find((x) => /SHA256SUMS/.test(x.name));
    return { version: r.tag_name.replace(/^v/, ''), date: r.published_at, builds, sums: sums?.browser_download_url };
  }
  function applyRelease(rel) {
    fillHero(rel);
    for (const el of $$('[data-rel-version]')) el.textContent = rel.version;
    if (rel.date) for (const el of $$('[data-rel-date]')) el.textContent = fmtDate(rel.date);
    if (rel.sums) for (const el of $$('[data-rel-sums]')) el.href = rel.sums;
    for (const a of $$('a[data-build]')) {
      const b = rel.builds[a.dataset.build];
      if (!b) continue;
      a.href = b.url;
      const n = $('[data-rel-name]', a) ?? $(`[data-build-name="${a.dataset.build}"]`); if (n) n.textContent = b.name;
      const z = $('[data-rel-size]', a) ?? $(`[data-build-size="${a.dataset.build}"]`); if (z) z.textContent = b.size;
    }
    const app = rel.builds['linux-appimage'];
    for (const c of $$('[data-rel-chmod]')) if (app) {
      // keep the highlighting: command, option, file
      c.replaceChildren(...[['tk-m', 'chmod'], [null, ' '], ['tk-k', '+x'], [null, ' '], ['tk-s', app.name]].map(([cls, txt]) => {
        if (!cls) return document.createTextNode(txt);
        const sp = document.createElement('span'); sp.className = cls; sp.textContent = txt; return sp;
      }));
    }
  }
  if (hero) {
    fillHero({ version: hero.builds.windows?.name.match(/_(\d+\.\d+\.\d+)_/)?.[1] ?? '', builds: hero.builds });
    const KEY = 'mango-release';
    let cached = null;
    try { const c = JSON.parse(sessionStorage.getItem(KEY) || 'null'); if (c && Date.now() - c.at < 10 * 60 * 1000) cached = c.rel; } catch { /* ignore */ }
    if (cached) applyRelease(cached);
    else fetch(`https://api.github.com/repos/${hero.repo}/releases/latest`, { headers: { Accept: 'application/vnd.github+json' } })
      .then((r) => (r.ok ? r.json() : Promise.reject(r.status)))
      .then((r) => { const rel = fromGithub(r); sessionStorage.setItem(KEY, JSON.stringify({ at: Date.now(), rel })); applyRelease(rel); })
      .catch(() => { /* offline or rate-limited: the build's data stays */ });
  }
  for (const card of $$('.dl-os')) {
    if (card.dataset.os === os) { card.dataset.mine = 'true'; $('.mine-tag', card).hidden = false; }
  }

  // ---- language hint: offered (never forced) when the browser speaks the other language ----
  const langHint = $('[data-lang-hint]');
  if (langHint) {
    const prefs = (navigator.languages?.length ? navigator.languages : [navigator.language || 'en']).map((l) => l.toLowerCase());
    const wantsDe = prefs[0].startsWith('de');
    const page = document.documentElement.lang;
    const off = localStorage.getItem('mango-lang-hint') === 'off';
    if (!off && ((page === 'en' && wantsDe) || (page === 'de' && !wantsDe))) langHint.hidden = false;
    $('[data-lang-close]', langHint).addEventListener('click', () => { langHint.hidden = true; localStorage.setItem('mango-lang-hint', 'off'); });
  }

  // ---- a different wallpaper from the launcher's set on every visit (never the same one twice in a row) ----
  const wallImgs = $$('[data-hero-wall]');
  const wall = wallImgs[0];
  if (wall) {
    const list = JSON.parse(wall.dataset.walls);
    const last = localStorage.getItem('mango-wall');
    const at = Number(localStorage.getItem('mango-wall-at') || 0);
    // a new picture only when the last change is at least 30 s old; quick reloads keep the current one
    const keep = last && Date.now() - at < 30000 && list.some(([f]) => f === last);
    const pool = keep ? list.filter(([f]) => f === last) : list.filter(([f]) => f !== last);
    const [file, label] = pool[Math.floor(Math.random() * pool.length)];
    for (const img of wallImgs) {
      img.srcset = `/assets/wallpapers/${file}-800.webp 800w, /assets/wallpapers/${file}.webp 1920w`;
      img.src = `/assets/wallpapers/${file}.webp`;
    }
    if (!keep) { localStorage.setItem('mango-wall', file); localStorage.setItem('mango-wall-at', String(Date.now())); }
    const nm = $('[data-wall-name]');
    if (nm) nm.textContent = nm.dataset.tpl.replace('{name}', label);
  }

  // ---- download page: a tab per system (preset to the visitor's, or #windows / #mac / #linux), one window shown ----
  const dlTabs = $('[data-dl-tabs]');
  if (dlTabs) {
    const tabs = $$('[role=tab]', dlTabs);
    const show = (sys, focus) => {
      for (const tb of tabs) { const on = tb.dataset.os === sys; tb.setAttribute('aria-selected', String(on)); tb.tabIndex = on ? 0 : -1; if (on && focus) tb.focus(); }
      for (const w of $$('.dl-win')) w.hidden = w.dataset.os !== sys;
    };
    const valid = (x) => ['windows', 'mac', 'linux'].includes(x);
    const h = location.hash.slice(1);
    show(valid(h) ? h : valid(os) ? os : 'windows');
    dlTabs.addEventListener('click', (e) => { const tb = e.target.closest('[role=tab]'); if (tb) { show(tb.dataset.os); history.replaceState(null, '', `#${tb.dataset.os}`); } });
    dlTabs.addEventListener('keydown', (e) => {
      const i = tabs.indexOf(document.activeElement);
      const to = { ArrowRight: i + 1, ArrowLeft: i - 1, Home: 0, End: tabs.length - 1 }[e.key];
      if (to == null) return;
      e.preventDefault();
      const tb = tabs[(to + tabs.length) % tabs.length];
      show(tb.dataset.os, true); history.replaceState(null, '', `#${tb.dataset.os}`);
    });
  }

  // ---- copy buttons ----
  document.addEventListener('click', async (e) => {
    const b = e.target.closest('[data-copy]');
    if (!b) return;
    const code = b.parentElement.querySelector('code');
    try {
      await navigator.clipboard.writeText(code.textContent.trim());
      b.dataset.done = 'true';
      b.querySelector('span').textContent = b.dataset.doneLabel;
      setTimeout(() => { b.dataset.done = 'false'; b.querySelector('span').textContent = b.dataset.label; }, 1600);
    } catch { const r = document.createRange(); r.selectNodeContents(code); getSelection().removeAllRanges(); getSelection().addRange(r); }
  });

  // ---- MangoConfig module board: tabs with arrow keys, cards that switch ----
  const tablist = $('.menu-tabs[role=tablist]');
  if (tablist) {
    const tabs = $$('[role=tab]', tablist);
    const select = (tab, focus) => {
      for (const t of tabs) {
        const on = t === tab;
        t.setAttribute('aria-selected', String(on));
        t.tabIndex = on ? 0 : -1;
        document.getElementById(t.getAttribute('aria-controls')).hidden = !on;
      }
      if (focus) tab.focus();
    };
    tablist.addEventListener('click', (e) => { const t = e.target.closest('[role=tab]'); if (t) select(t); });
    tablist.addEventListener('keydown', (e) => {
      const i = tabs.indexOf(document.activeElement);
      const to = { ArrowRight: i + 1, ArrowLeft: i - 1, Home: 0, End: tabs.length - 1 }[e.key];
      if (to == null) return;
      e.preventDefault();
      select(tabs[(to + tabs.length) % tabs.length], true);
    });
  }
  document.addEventListener('click', (e) => {
    const b = e.target.closest('.toggle[aria-pressed]');
    if (!b) return;
    const on = b.getAttribute('aria-pressed') !== 'true';
    b.setAttribute('aria-pressed', String(on));
    b.textContent = on ? b.dataset.on : b.dataset.off;
  });

  // ---- "Does MangoConfig run on my version?": the launcher's own rules, and the background it would show ----
  const picker = $('[data-picker]');
  if (picker) {
    const d = JSON.parse($('[data-picker-data]', picker).textContent);
    const wallImg = $('[data-mc-wall]');
    // the same rules as the launcher (ui/src/lib/wallpapers.ts versionMatches): exact id, prefix wildcard ("1.20.*" = the 1.20 line,
    // "26.3*" = starts with) or an inclusive, numeric-aware range ("1.21.6-1.21.8")
    const parse = (v) => (/^\d+(\.\d+)*$/.test(v) ? v.split('.').map(Number) : null);
    const cmp = (a, b) => { for (let i = 0; i < Math.max(a.length, b.length); i++) { const x = (a[i] ?? 0) - (b[i] ?? 0); if (x) return x < 0 ? -1 : 1; } return 0; };
    const matches = (p, mc) => {
      if (p.endsWith('*')) { const base = p.slice(0, -1); if (base.endsWith('.')) { const b = base.slice(0, -1); return mc === b || mc.startsWith(`${b}.`); } return mc.startsWith(base); }
      const m = parse(mc);
      if (p.includes('-')) { const [lo, hi] = p.split('-').map((x) => parse(x.trim())); return !!(m && lo && hi && cmp(m, lo) >= 0 && cmp(m, hi) <= 0); }
      const e = parse(p);
      return m && e ? cmp(m, e) === 0 : p === mc;
    };
    const hash = (s) => { let h = 0; for (const c of s) h = (h * 31 + c.charCodeAt(0)) >>> 0; return h; };
    const wallFor = (v) => {
      const hit = d.walls.filter((w) => w.versions?.some((r) => matches(r, v)));
      const pool = hit.length ? hit : d.walls.filter((w) => w.generic);
      return pool[hash(v) % pool.length];
    };
    const fill = (s, vars) => s.replace(/\{(\w+)\}/g, (_, k) => vars[k] ?? '');
    const update = () => {
      const v = picker.mcv.value;
      const l = picker.mcl.value;
      const sq = $('[data-verdict] .sq', picker);
      let title; let text; let cls;
      if (l !== 'fabric' && l !== 'quilt') { title = d.s['mc.v.loader']; text = fill(d.s['mc.v.loaderD'], { loader: d.loaders[l] }); cls = 'bad'; }
      else if (d.web.includes(v)) { title = d.s['mc.v.web']; text = fill(d.s['mc.v.webD'], { mod: d.mod, mc: v }); cls = 'ok'; }
      else { title = d.s['mc.v.noweb']; text = fill(d.s['mc.v.nowebD'], { mod: d.mod, mc: v }); cls = 'warn'; }
      sq.className = `sq ${cls}`;
      $('[data-v-title]', picker).textContent = title;
      $('[data-v-text]', picker).textContent = text;
      const w = wallFor(v);
      $('[data-v-wall]', picker).textContent = fill(d.s['mc.v.wall'], { mc: v, name: w.label });
      if (wallImg && !wallImg.src.includes(`/${w.file}.webp`)) {
        wallImg.style.opacity = '0';
        setTimeout(() => {
          wallImg.srcset = `/assets/wallpapers/${w.file}-800.webp 800w, /assets/wallpapers/${w.file}.webp 1920w`;
          wallImg.src = `/assets/wallpapers/${w.file}.webp`;
          wallImg.onload = () => { wallImg.style.opacity = '1'; };
        }, 120);
        document.querySelector('.mc')?.style.setProperty('--scrim', String(Math.min(0.86, Math.max(0.7, (w.scrim ?? 0.6) + 0.18))));
      }
    };
    picker.addEventListener('change', update);
    picker.addEventListener('submit', (e) => e.preventDefault());
    update();
  }

  // ---- docs: mobile nav, search, "on this page" ----
  const docs = $('.docs');
  const dt = $('[data-docs-toggle]');
  dt?.addEventListener('click', () => {
    const open = docs.dataset.nav !== 'open';
    docs.dataset.nav = open ? 'open' : 'closed';
    dt.setAttribute('aria-expanded', String(open));
  });

  // docs search: every word must appear in a section's title, heading or text; best hits first; a snippet shows the word
  const norm = (x) => x.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
  const indexCache = {};
  const loadIndex = async (url) => (indexCache[url] ??= fetch(url).then((r) => r.json()));
  function find(idx, query) {
    const words = norm(query.trim()).split(/\s+/).filter(Boolean);
    if (!words.length) return [];
    const hits = [];
    for (const d of idx) {
      const tt = norm(d.t); const hh = norm(d.h); const tx = norm(d.x);
      if (!words.every((w) => tt.includes(w) || hh.includes(w) || tx.includes(w))) continue;
      const score = words.reduce((n, w) => n + (tt.includes(w) ? 8 : 0) + (hh.includes(w) ? 6 : 0) + (tx.includes(w) ? 1 : 0), 0) + (d.h ? 0 : 0.5);
      hits.push({ ...d, score });
    }
    return hits.sort((x, y) => y.score - x.score);
  }
  function snippet(text, query, len = 140) {
    const words = norm(query).split(/\s+/).filter(Boolean);
    const nt = norm(text);
    let at = Math.min(...words.map((w) => { const i = nt.indexOf(w); return i < 0 ? Infinity : i; }));
    if (!isFinite(at)) at = 0;
    const start = Math.max(0, at - 40);
    const part = (start ? '… ' : '') + text.slice(start, start + len) + (start + len < text.length ? ' …' : '');
    const frag = document.createDocumentFragment();
    const re = new RegExp(`(${words.map((w) => w.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')).join('|')})`, 'gi');
    // highlight on the normalised text, cut from the original so accents stay
    let last = 0; const np = norm(part);
    for (const m of np.matchAll(re)) {
      frag.append(part.slice(last, m.index));
      const mark = document.createElement('mark'); mark.textContent = part.slice(m.index, m.index + m[0].length); frag.append(mark);
      last = m.index + m[0].length;
    }
    frag.append(part.slice(last));
    return frag;
  }
  const label = (d) => (d.h ? `${d.t}: ${d.h}` : d.t);

  for (const search of $$('[data-search]')) {
    const input = $('input', search);
    const list = $('.results', search);
    let items = []; let cur = -1;
    const close = () => { list.hidden = true; input.setAttribute('aria-expanded', 'false'); input.removeAttribute('aria-activedescendant'); cur = -1; };
    const mark = (i) => {
      cur = i;
      $$('li[role=option]', list).forEach((li, n) => li.setAttribute('aria-selected', String(n === i)));
      const li = $$('li[role=option]', list)[i];
      if (li) { input.setAttribute('aria-activedescendant', li.id); li.scrollIntoView({ block: 'nearest' }); }
    };
    const run = async () => {
      const q = input.value.trim();
      if (!q) return close();
      items = find(await loadIndex(search.dataset.index), q).slice(0, 8);
      list.innerHTML = '';
      items.forEach((it, i) => {
        const li = document.createElement('li'); li.role = 'option'; li.id = `q-r${i}`;
        const a = document.createElement('a'); a.href = it.u; a.tabIndex = -1;
        const b = document.createElement('b'); b.textContent = label(it);
        const sn = document.createElement('span'); sn.className = 'snip'; sn.append(snippet(it.x, q, 90));
        const sec = document.createElement('span'); sec.textContent = it.s;
        a.append(b, sn, sec); li.append(a); list.append(li);
      });
      if (!items.length) { const li = document.createElement('li'); li.className = 'none'; li.textContent = search.dataset.none; list.append(li); }
      list.hidden = false; input.setAttribute('aria-expanded', 'true'); cur = -1;
    };
    // our own clear button (the browser's own is hidden so it never runs into the "/" hint)
    const clear = document.createElement('button');
    clear.type = 'button'; clear.className = 'search-clear'; clear.hidden = true;
    clear.setAttribute('aria-label', search.dataset.clear || 'Clear');
    clear.innerHTML = '<svg viewBox="0 0 256 256" aria-hidden="true"><path d="M208.49,191.51a12,12,0,0,1-17,17L128,145,64.49,208.49a12,12,0,0,1-17-17L111,128,47.51,64.49a12,12,0,0,1,17-17L128,111l63.51-63.52a12,12,0,0,1,17,17L145,128Z"/></svg>';
    input.after(clear);
    const sync = () => { clear.hidden = !input.value; };
    clear.addEventListener('click', () => { input.value = ''; sync(); close(); input.focus(); });
    input.addEventListener('input', sync);
    sync();
    input.addEventListener('focus', () => loadIndex(search.dataset.index), { once: true });
    input.addEventListener('input', run);
    input.addEventListener('keydown', (e) => {
      const n = Math.min(items.length, 8);
      if (e.key === 'ArrowDown' && n) { e.preventDefault(); mark((cur + 1) % n); }
      else if (e.key === 'ArrowUp' && n) { e.preventDefault(); mark((cur - 1 + n) % n); }
      else if (e.key === 'Enter' && cur >= 0) { const a = $$('li[role=option] a', list)[cur]; if (a) { e.preventDefault(); location.href = a.href; } }
      // Enter with nothing picked submits the form: the results page lists every hit
      else if (e.key === 'Escape') { if (input.value) input.value = ''; close(); }
    });
    document.addEventListener('click', (e) => { if (!search.contains(e.target)) close(); });
  }
  document.addEventListener('keydown', (e) => {
    const input = $('[data-search] input');
    if (input && e.key === '/' && !/INPUT|TEXTAREA|SELECT/.test(document.activeElement?.tagName ?? '') && !e.ctrlKey && !e.metaKey) { e.preventDefault(); input.focus(); }
  });

  // the results page: every hit, with its section and a snippet
  const sp = $('[data-search-page]');
  if (sp) {
    const q = new URLSearchParams(location.search).get('q') || '';
    const input = $('input', sp); input.value = q;
    const out = $('[data-sr-list]', sp); const count = $('[data-sr-count]', sp);
    if (q.trim()) loadIndex(sp.dataset.index).then((idx) => {
      const hits = find(idx, q);
      count.textContent = hits.length ? (hits.length === 1 ? sp.dataset.countOne : sp.dataset.countOther).replace('{n}', hits.length).replace('{q}', q) : sp.dataset.none;
      for (const it of hits) {
        const li = document.createElement('li');
        const a = document.createElement('a'); a.href = it.u; a.className = 'sr-hit';
        const sec = document.createElement('span'); sec.className = 'sr-sec'; sec.textContent = it.s;
        const b = document.createElement('b'); b.textContent = label(it);
        const sn = document.createElement('p'); sn.append(snippet(it.x, q, 220));
        a.append(sec, b, sn); li.append(a); out.append(li);
      }
    });
    else input.focus();
  }

  const toc = $$('.toc a');
  if (toc.length && 'IntersectionObserver' in window) {
    const map = new Map(toc.map((a) => [decodeURIComponent(a.hash.slice(1)), a]));
    const seen = new Set();
    const io = new IntersectionObserver((entries) => {
      for (const e of entries) (e.isIntersecting ? seen.add(e.target.id) : seen.delete(e.target.id));
      const first = [...map.keys()].find((id) => seen.has(id));
      if (!first) return;
      for (const a of toc) a.removeAttribute('aria-current');
      map.get(first)?.setAttribute('aria-current', 'true');
    }, { rootMargin: '-72px 0px -60% 0px' });
    for (const id of map.keys()) { const h = document.getElementById(id); if (h) io.observe(h); }
  }
})();

// ---- a custom role's mango, drawn like the mod draws it: the body tinted with the role colour (shading kept), the green leaf on top ----
const mangoParts = Promise.all(['body', 'leaf'].map((p) => new Promise((ok, no) => { const i = new Image(); i.onload = () => ok(i); i.onerror = no; i.src = `/assets/ranks/mango-${p}.png`; })));
const tinted = new Map();
async function tintMango(img, colour) {
  if (!tinted.has(colour)) {
    tinted.set(colour, mangoParts.then(([body, leaf]) => {
      const c = document.createElement('canvas'); c.width = 16; c.height = 16;
      const g = c.getContext('2d');
      g.drawImage(body, 0, 0);
      g.globalCompositeOperation = 'multiply'; g.fillStyle = colour; g.fillRect(0, 0, 16, 16);
      g.globalCompositeOperation = 'destination-in'; g.drawImage(body, 0, 0);
      g.globalCompositeOperation = 'source-over'; g.drawImage(leaf, 0, 0);
      return c.toDataURL();
    }));
  }
  try { img.src = await tinted.get(colour); } catch { /* keep the plain mango */ }
}
for (const img of document.querySelectorAll('img[data-tint]')) tintMango(img, img.dataset.tint);

// ---- stats page: poll the presence service every ten seconds; on failure keep the last numbers and grey the dot ----
{
  const root = document.querySelector('[data-stats]');
  if (root) {
    const api = root.dataset.api;
    const nf = new Intl.NumberFormat(root.dataset.lang === 'de' ? 'de-DE' : 'en-GB');
    const OSK = ['win32', 'darwin', 'linux'];
    const tick = async () => {
      try {
        const s = await fetch(`${api}/v1/stats`, { cache: 'no-store' }).then((r) => { if (!r.ok) throw 0; return r.json(); });
        for (const el of root.querySelectorAll('[data-st]')) {
          const v = s[el.dataset.st];
          if (typeof v !== 'number') continue;
          const txt = nf.format(v);
          if (el.textContent !== txt) { el.textContent = txt; el.classList.remove('bump'); void el.offsetWidth; el.classList.add('bump'); }
        }
        const total = OSK.reduce((n, k) => n + (s.byOS?.[k] ?? 0), 0) || 1;
        const bars = root.querySelectorAll('[data-st-osbar] span');
        OSK.forEach((k, i) => {
          const pct = ((s.byOS?.[k] ?? 0) / total) * 100;
          if (bars[i]) bars[i].style.width = `${pct}%`;
          const key = root.querySelector(`[data-st-os="${k}"]`);
          if (key) key.textContent = `${Math.round(pct)} %`;
        });
        const vers = Object.entries(s.byVersion ?? {}).sort((a, b) => b[1] - a[1]);
        const max = vers[0]?.[1] || 1;
        const ul = root.querySelector('[data-st-vers]');
        if (ul) ul.replaceChildren(...vers.map(([v, n]) => {
          const li = document.createElement('li');
          const a = document.createElement('span'); a.textContent = v;
          const bar = document.createElement('i'); bar.style.width = `${(n / max) * 100}%`;
          const b = document.createElement('b'); b.textContent = nf.format(n);
          li.append(a, bar, b); return li;
        }));
      } catch { /* keep the last numbers */ }
    };
    // the team: every role that has members, strongest first, in its colour; redrawn from the live list
    const BUILTIN = { owner: '#ffc83d', engineer: '#b48cff', support: '#4ea3ff', mangoplus: '#ffad32' };
    const teamRoot = root.querySelector('[data-st-ranks]');
    const painted = JSON.parse(teamRoot?.dataset.painted || '[]');
    const team = async () => {
      try {
        const d = await fetch(`${api}/v1/ranks`, { cache: 'no-store' }).then((r) => { if (!r.ok) throw 0; return r.json(); });
        const colour = (id) => d.roles?.find((x) => x.id === id)?.color ?? BUILTIN[id] ?? '#8a8f98';
        const order = (d.order ?? []).filter((id) => (d.ranks?.[id] ?? []).length > 0);
        teamRoot.replaceChildren(...order.map((id) => {
          const sec = document.createElement('section'); sec.className = 'st-rank'; sec.style.setProperty('--rank', colour(id));
          const h = document.createElement('h3');
          const mango = d.roles?.find((x) => x.id === id)?.mango ?? id;
          if (painted.includes(mango)) { const img = document.createElement('img'); img.className = 'st-mango'; img.src = `/assets/ranks/mango-${mango}.png`; img.alt = ''; img.width = 20; img.height = 20; h.append(img); }
          else { const m = document.createElement('img'); m.className = 'st-mango'; m.alt = ''; m.width = 20; m.height = 20; tintMango(m, colour(id)); h.append(m); }
          const n = document.createElement('span'); n.textContent = String(d.ranks[id].length);
          h.append(d.labels?.[id] ?? id, ' ', n);
          const ul = document.createElement('ul');
          for (const p of d.ranks[id]) {
            const li = document.createElement('li');
            const img = document.createElement('img'); img.alt = ''; img.width = 32; img.height = 32; img.loading = 'lazy'; img.src = `/assets/heads/${p.uuid}.png`;
            img.onerror = () => { const i = document.createElement('b'); i.className = 'st-initial'; i.textContent = (p.name || '?')[0].toUpperCase(); img.replaceWith(i); };
            const nm = document.createElement('span'); nm.textContent = p.name;
            li.append(img, nm); ul.append(li);
          }
          sec.append(h, ul); return sec;
        }));
      } catch { /* keep what the build drew */ }
    };
    tick(); team();
    setInterval(() => { if (!document.hidden) tick(); }, 10_000);
    setInterval(() => { if (!document.hidden) team(); }, 60_000);
  }
}
