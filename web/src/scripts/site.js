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
      $('[data-rel-name]', a).textContent = b.name;
      $('[data-rel-size]', a).textContent = b.size;
    }
    const app = rel.builds['linux-appimage'];
    for (const c of $$('[data-rel-chmod]')) if (app) c.textContent = `chmod +x ${app.name}`;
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
  const wall = $('[data-hero-wall]');
  if (wall) {
    const list = JSON.parse(wall.dataset.walls);
    const last = localStorage.getItem('mango-wall');
    const at = Number(localStorage.getItem('mango-wall-at') || 0);
    // a new picture only when the last change is at least 30 s old; quick reloads keep the current one
    const keep = last && Date.now() - at < 30000 && list.some(([f]) => f === last);
    const pool = keep ? list.filter(([f]) => f === last) : list.filter(([f]) => f !== last);
    const [file, label] = pool[Math.floor(Math.random() * pool.length)];
    wall.srcset = `/assets/wallpapers/${file}-800.webp 800w, /assets/wallpapers/${file}.webp 1920w`;
    wall.src = `/assets/wallpapers/${file}.webp`;
    if (!keep) { localStorage.setItem('mango-wall', file); localStorage.setItem('mango-wall-at', String(Date.now())); }
    const nm = $('[data-wall-name]');
    if (nm) nm.textContent = nm.dataset.tpl.replace('{name}', label);
  }

  // ---- a thin dashed arrow from one element to another (the last feature of a list to the block it explains). Drawn from the
  // real positions and redrawn on every resize; hidden when the two columns stack.
  for (const box of $$('[data-connector]')) {
    const from = box.querySelector('.feat > li:last-child h3');
    const to = box.querySelector('[data-connector-to]');
    if (!from || !to) continue;
    const NS = 'http://www.w3.org/2000/svg';
    const svg = document.createElementNS(NS, 'svg');
    svg.setAttribute('class', 'connector'); svg.setAttribute('aria-hidden', 'true');
    const line = document.createElementNS(NS, 'path'); line.setAttribute('class', 'connector-line');
    const head = document.createElementNS(NS, 'path'); head.setAttribute('class', 'connector-head');
    svg.append(line, head); box.append(svg);
    const draw = () => {
      const b = box.getBoundingClientRect(); const t = to.getBoundingClientRect();
      const list = from.closest('.feat').getBoundingClientRect();
      const range = document.createRange(); range.selectNodeContents(from); const fr = range.getBoundingClientRect();
      // like a stroke drawn by hand: from the end of the heading along its line into the gap between the columns, up the gap with a
      // slight wobble, and a hook into the target's heading. It never crosses text.
      const x0 = fr.right - b.left + 10; const y0 = fr.top + fr.height / 2 - b.top;
      const gl = list.right - b.left; const gr = t.left - b.left; // the free gap
      const ex = gr - 8; const ey = t.top + t.height / 2 - b.top;
      if (gr - gl < 28 || y0 - ey < 40) { svg.style.display = 'none'; return; } // stacked or too narrow
      svg.style.display = '';
      svg.setAttribute('width', b.width); svg.setAttribute('height', b.height); svg.setAttribute('viewBox', `0 0 ${b.width} ${b.height}`);
      const gx = gl + (gr - gl) * 0.45; const w = Math.min(7, (gr - gl) / 6); const h = y0 - ey;
      line.setAttribute('d', [
        `M ${x0} ${y0 + 1}`,
        `C ${x0 + (gx - x0) * 0.5} ${y0 + 4}, ${gx - 2} ${y0 + 2}, ${gx} ${y0 - 16}`,
        `C ${gx + w} ${y0 - h * 0.3}, ${gx - w} ${y0 - h * 0.6}, ${gx + w * 0.4} ${ey + 26}`,
        `C ${gx + w} ${ey + 6}, ${ex - 22} ${ey + 1}, ${ex} ${ey}`,
      ].join(' '));
      head.setAttribute('d', `M ${ex - 10} ${ey - 7} Q ${ex - 4} ${ey - 2}, ${ex} ${ey} Q ${ex - 5} ${ey + 3}, ${ex - 9} ${ey + 8}`);
    };
    draw();
    new ResizeObserver(draw).observe(box);
    addEventListener('resize', draw);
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

  const search = $('[data-search]');
  if (search) {
    const input = $('input', search);
    const list = $('.results', search);
    let index = null; let items = []; let cur = -1;
    const load = async () => { index ??= await fetch(search.dataset.index).then((r) => r.json()); return index; };
    const norm = (s) => s.toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '');
    const close = () => { list.hidden = true; input.setAttribute('aria-expanded', 'false'); input.removeAttribute('aria-activedescendant'); cur = -1; };
    const mark = (i) => {
      cur = i;
      $$('li[role=option]', list).forEach((li, n) => li.setAttribute('aria-selected', String(n === i)));
      const li = $$('li[role=option]', list)[i];
      if (li) { input.setAttribute('aria-activedescendant', li.id); li.scrollIntoView({ block: 'nearest' }); }
    };
    const run = async () => {
      const q = norm(input.value.trim());
      if (!q) return close();
      const idx = await load();
      const words = q.split(/\s+/);
      items = [];
      for (const d of idx) {
        const tt = norm(d.t); const tx = norm(d.x);
        if (!words.every((w) => tt.includes(w) || tx.includes(w) || d.h.some(([h]) => norm(h).includes(w)))) continue;
        const head = d.h.find(([h]) => words.some((w) => norm(h).includes(w)));
        let score = words.reduce((s, w) => s + (tt.includes(w) ? 10 : 0) + (head ? 4 : 0) + (tx.includes(w) ? 1 : 0), 0);
        items.push({ score, title: head ? `${d.t}: ${head[0]}` : d.t, url: head ? `${d.u}#${head[1]}` : d.u, sec: d.s });
      }
      items.sort((a, b) => b.score - a.score);
      list.innerHTML = '';
      items.slice(0, 8).forEach((it, i) => {
        const li = document.createElement('li'); li.role = 'option'; li.id = `q-r${i}`;
        const a = document.createElement('a'); a.href = it.url; a.tabIndex = -1;
        a.textContent = it.title; const s = document.createElement('span'); s.textContent = it.sec; a.append(s); li.append(a); list.append(li);
      });
      if (!items.length) { const li = document.createElement('li'); li.className = 'none'; li.textContent = search.dataset.none; list.append(li); }
      list.hidden = false; input.setAttribute('aria-expanded', 'true'); cur = -1;
    };
    input.addEventListener('focus', load, { once: true });
    input.addEventListener('input', run);
    input.addEventListener('keydown', (e) => {
      const n = Math.min(items.length, 8);
      if (e.key === 'ArrowDown' && n) { e.preventDefault(); mark((cur + 1) % n); }
      else if (e.key === 'ArrowUp' && n) { e.preventDefault(); mark((cur - 1 + n) % n); }
      else if (e.key === 'Enter') { const a = $$('li[role=option] a', list)[cur < 0 ? 0 : cur]; if (a) { e.preventDefault(); location.href = a.href; } }
      else if (e.key === 'Escape') { if (input.value) input.value = ''; close(); }
    });
    document.addEventListener('click', (e) => { if (!search.contains(e.target)) close(); });
    document.addEventListener('keydown', (e) => {
      if (e.key === '/' && !/INPUT|TEXTAREA|SELECT/.test(document.activeElement?.tagName ?? '') && !e.ctrlKey && !e.metaKey) { e.preventDefault(); input.focus(); }
    });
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
