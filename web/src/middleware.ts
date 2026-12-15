// Runs over every page as it is built: loader and Modrinth names in running text get their logo in front (like in the launcher),
// and links to other sites open in a new tab. Only text inside <main> is touched, never attributes, code or scripts.
import { defineMiddleware } from 'astro:middleware';
import { icon, brand } from './lib/site';

const MARKS: Record<string, string> = {
  NeoForge: '<img class="mark" src="/assets/loaders/neoforge.png" width="16" height="16" alt="">',
  Forge: '<img class="mark" src="/assets/loaders/forge.svg" width="16" height="16" alt="">',
  Fabric: '<img class="mark" src="/assets/loaders/fabric.png" width="16" height="16" alt="">',
  Quilt: '<img class="mark" src="/assets/loaders/quilt.png" width="16" height="16" alt="">',
  Vanilla: icon('cube', 'icon mark'),
  Modrinth: brand('modrinth', 'icon brand mark modrinth'),
};
const SKIP = /^<\/?(code|pre|script|kbd|title|figcaption|h1)\b/;
function markNames(html: string) {
  const a = html.indexOf('<main'); const b = html.lastIndexOf('</main>');
  if (a < 0 || b < 0) return html;
  const parts = html.slice(a, b).split(/(<[^>]+>)/);
  let skip = 0;
  for (let i = 0; i < parts.length; i++) {
    const p = parts[i];
    if (p.startsWith('<')) { const m = p.match(SKIP); if (m) skip += p[1] === '/' ? -1 : 1; continue; }
    if (skip > 0 || !p.trim()) continue;
    parts[i] = p.replace(/\b(NeoForge|Forge|Fabric|Quilt|Vanilla|Modrinth)\b(?! API)/g, (m) => `<span class="named">${MARKS[m]}${m}</span>`);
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
