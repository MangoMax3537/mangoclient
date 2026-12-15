// Runs over every page as it is built: loader and Modrinth names in running text get their logo in front (like in the launcher),
// and links to other sites open in a new tab. Only text inside <main> is touched, never attributes, code or scripts.
import { defineMiddleware } from 'astro:middleware';
import { icon, brand, osIcon } from './lib/site';

const MARKS: Record<string, string> = {
  NeoForge: '<img class="mark" src="/assets/loaders/neoforge.png" width="16" height="16" alt="">',
  Forge: '<img class="mark" src="/assets/loaders/forge.svg" width="16" height="16" alt="">',
  Fabric: '<img class="mark" src="/assets/loaders/fabric.png" width="16" height="16" alt="">',
  Quilt: '<img class="mark" src="/assets/loaders/quilt.png" width="16" height="16" alt="">',
  Vanilla: icon('cube', 'icon mark'),
  Modrinth: brand('modrinth', 'icon brand mark modrinth'),
  Windows: osIcon('windows', 'icon mark'),
  macOS: osIcon('mac', 'icon mark'),
  Linux: osIcon('linux', 'icon mark'),
  GitHub: brand('github', 'icon brand mark'),
  Discord: brand('discord', 'icon brand mark discord'),
};
const SKIP = /^<\/?(code|pre|script|kbd|title|figcaption|h1|button)\b/;
function markNames(html: string) {
  const a = html.indexOf('<main'); const b = html.lastIndexOf('</main>');
  if (a < 0 || b < 0) return html;
  const parts = html.slice(a, b).split(/(<[^>]+>)/);
  let skip = 0; let inBtn = 0; let afterIcon = false; let prevTag = '';
  for (let i = 0; i < parts.length; i++) {
    const p = parts[i];
    if (p.startsWith('<')) {
      const m = p.match(SKIP); if (m) skip += p[1] === '/' ? -1 : 1;
      // buttons-as-links and icon rows carry their own icon already
      if (/^<a [^>]*class="[^"]*\bbtn\b/.test(p)) inBtn++; else if (p === '</a>' && inBtn) inBtn--;
      // an icon right before the text, also across inline tags (a link, a span, bold), means: this line has its icon already
      if (p === '</svg>' || p.startsWith('<img')) afterIcon = true;
      else if (/^<\/?(li|p|div|h[1-6]|dd|dt|ul|ol|section|figure|header|footer|tr|td|th|table|main|nav|aside|article)\b/.test(p)) afterIcon = false;
      prevTag = p;
      continue;
    }
    // text that carries data-nomark on its element (e.g. the requirements line under a download card's title)
    if (/\bdata-nomark\b/.test(prevTag)) continue;
    if (skip > 0 || inBtn > 0 || !p.trim()) { if (p.trim()) afterIcon = false; continue; }
    if (afterIcon) continue; // the rest of this line already starts with an icon
    parts[i] = p.replace(/\b(NeoForge|Forge|Fabric|Quilt|Vanilla|Modrinth|Windows|macOS|Linux|GitHub|Discord)\b/g, (m) => `<span class="named">${MARKS[m]}${m}</span>`);
  }
  return html.slice(0, a) + parts.join('') + html.slice(b);
}
// file downloads from the release stay in the same tab, so no empty tab is left behind
const newTab = (html: string) => html.replace(/<a ([^>]*?)href="(https?:\/\/[^"]+)"([^>]*)>/g, (m, a, href, b) =>
  /\/releases\/download\//.test(href) || /target=/.test(a + b) ? m : `<a ${a}href="${href}"${b} target="_blank" rel="noopener">`);

export const onRequest = defineMiddleware(async (_ctx, next) => {
  const res = await next();
  if (!res.headers.get('content-type')?.includes('text/html')) return res;
  return new Response(newTab(markNames(await res.text())), { status: res.status, headers: res.headers });
});
