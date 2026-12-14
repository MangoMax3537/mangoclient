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
  if (heroData) {
    const d = JSON.parse(heroData.textContent);
    const btn = $('[data-primary]');
    const label = $('[data-primary-label]');
    const facts = $('[data-primary-facts]');
    const note = $('[data-primary-note]');
    const build = { windows: d.builds.windows, mac: d.builds['mac-arm'], linux: d.builds['linux-appimage'] }[os];
    if (build) {
      btn.href = build.url;
      label.textContent = d.os[os];
      const kind = { windows: ['Windows 10, 11', '64-bit'], mac: ['Apple Silicon', 'macOS 11+'], linux: ['AppImage', 'x86_64'] }[os];
      facts.innerHTML = '';
      for (const f of [build.name.match(/_(\d+\.\d+\.\d+)_/)?.[1], ...kind, build.size]) { const li = document.createElement('li'); li.textContent = f; facts.append(li); }
    } else {
      note.textContent = os === 'phone' ? d.phone : d.unknown;
      note.hidden = false;
    }
  }
  for (const card of $$('.dl-os')) {
    if (card.dataset.os === os) { card.dataset.mine = 'true'; $('.mine-tag', card).hidden = false; }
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
