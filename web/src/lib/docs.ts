// The docs: Markdown pages in src/content/docs/<lang>/<slug>.md, their order in nav.json, the changelog from ../CHANGELOG.md.
// Markdown extras: ![alt](shot:name "caption") for real screenshots, [text](doc:slug/#id) links, > [!NOTE|TIP|WARNING|DANGER]
// callouts, {{version}}-style facts from src/data, copy buttons on code.
import { readFileSync, existsSync } from 'node:fs';
import { join } from 'node:path';
import { Marked, type Tokens } from 'marked';
import { t, esc, icon, shot, shellHtml, release, mango, LANGS, type Lang } from './site';

const ROOT = process.cwd();
export const NAV = JSON.parse(readFileSync(join(ROOT, 'src/content/docs/nav.json'), 'utf8')) as { section: string; pages: string[] }[];
export const ORDER = NAV.flatMap((n) => n.pages);

interface Doc { title: string; description: string; body: string; section: string | null; lang?: Lang }
function frontmatter(src: string): [Record<string, string>, string] {
  const m = src.match(/^---\n([\s\S]*?)\n---\n/);
  if (!m) return [{}, src];
  const meta = Object.fromEntries(m[1].split('\n').filter(Boolean).map((l) => { const i = l.indexOf(':'); return [l.slice(0, i).trim(), l.slice(i + 1).trim()]; }));
  return [meta, src.slice(m[0].length)];
}
function changelog(lang: Lang): Doc {
  const src = readFileSync(join(ROOT, '../CHANGELOG.md'), 'utf8');
  const intro = lang === 'de'
    ? 'Alle Versionen von MangoClient und MangoConfig, neueste zuerst. Der Changelog wird auf Englisch geführt.\n\n'
    : 'Every MangoClient and MangoConfig version, newest first.\n\n';
  return { title: 'Changelog', description: lang === 'de' ? 'Was sich in jeder Version geändert hat.' : 'What changed in each version.', body: intro + src.replace(/^### /gm, '## '), section: 'help', lang: 'en' };
}
const DOCS = Object.fromEntries(LANGS.map((lang) => {
  const docs: Record<string, Doc> = {};
  for (const { section, pages } of NAV) for (const slug of pages) {
    if (slug === 'changelog') { docs[slug] = changelog(lang); continue; }
    const f = join(ROOT, `src/content/docs/${lang}/${slug}.md`);
    if (!existsSync(f)) throw new Error(`missing doc ${lang}/${slug}.md`);
    const [meta, body] = frontmatter(readFileSync(f, 'utf8'));
    docs[slug] = { title: meta.title, description: meta.description, body, section };
  }
  const [meta, body] = frontmatter(readFileSync(join(ROOT, `src/content/docs/${lang}/index.md`), 'utf8'));
  docs.index = { title: meta.title, description: meta.description, body, section: null };
  return [lang, docs];
})) as Record<Lang, Record<string, Doc>>;

export const getDoc = (lang: Lang, slug: string) => DOCS[lang][slug];
export const docTitle = (lang: Lang, slug: string) => DOCS[lang][slug]?.title ?? slug;

const slugify = (s: string) => s.toLowerCase().replace(/<[^>]+>/g, '').replace(/[`*_]/g, '').replace(/ä/g, 'ae').replace(/ö/g, 'oe').replace(/ü/g, 'ue').replace(/ß/g, 'ss').replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');

export interface TocEntry { depth: number; id: string; text: string }
export function renderDoc(lang: Lang, slug: string): { html: string; toc: TocEntry[] } {
  const doc = DOCS[lang][slug];
  const toc: TocEntry[] = [];
  const used = new Set<string>();
  const vars: Record<string, string> = {
    version: release.version, mod: mango.modVersion, mcOldest: mango.versions[mango.versions.length - 1], mcNewest: mango.versions[0],
    webMenu: mango.webMenu.slice().reverse().join(', '), mcList: mango.versions.slice().reverse().join(', '),
  };
  const body = doc.body.replace(/\{\{(\w+)\}\}/g, (_, k) => { if (!(k in vars)) throw new Error(`unknown {{${k}}} in ${lang}/${slug}`); return vars[k]; });
  const marked = new Marked({ gfm: true });
  marked.use({
    renderer: {
      heading(this: any, { tokens, depth }: Tokens.Heading) {
        const text = this.parser.parseInline(tokens);
        let id = slugify(text); let n = 2; while (used.has(id)) id = `${slugify(text)}-${n++}`; used.add(id);
        if (depth === 2 || depth === 3) toc.push({ depth, id, text: text.replace(/<[^>]+>/g, '') });
        return `<h${depth} id="${id}">${text}</h${depth}>\n`;
      },
      code({ text, lang: l }: Tokens.Code) {
        const body = l === 'sh' ? shellHtml(text) : esc(text);
        return `<div class="code notch"><pre><code${l ? ` data-lang="${esc(l)}"` : ''}>${body}</code></pre><button class="btn small copy" type="button" data-copy data-label="${esc(t(lang, 'copy'))}" data-done-label="${esc(t(lang, 'copied'))}">${icon('copy')}<span>${t(lang, 'copy')}</span></button></div>\n`;
      },
      blockquote(this: any, { tokens }: Tokens.Blockquote) {
        const inner = this.parser.parse(tokens);
        const m = inner.match(/^<p>\[!(NOTE|TIP|WARNING|DANGER)\]\s*/);
        if (!m) return `<blockquote>${inner}</blockquote>\n`;
        const kind = m[1].toLowerCase();
        const ic = ({ note: 'info', tip: 'lightbulb', warning: 'warning', danger: 'warning-octagon' } as Record<string, string>)[kind];
        return `<aside class="callout nb" data-kind="${kind}">${icon(ic)}<div><p><b>${t(lang, `call.${kind}`)}.</b> ${inner.slice(m[0].length)}</div></aside>\n`;
      },
      image({ href, text, title }: Tokens.Image) {
        if (href.startsWith('shot:')) return `<figure>${shot(lang, href.slice(5), text, { sizes: '(max-width: 899px) 100vw, 46rem' })}${title ? `<figcaption>${esc(title)}</figcaption>` : ''}</figure>`;
        throw new Error(`only shot: images are allowed (${href})`);
      },
      link(this: any, { href, tokens }: Tokens.Link) {
        const text = this.parser.parseInline(tokens);
        return `<a href="${esc(href.startsWith('doc:') ? `/${lang}/docs/${href.slice(4)}` : href)}">${text}</a>`;
      },
      paragraph(this: any, { tokens }: Tokens.Paragraph) {
        const inner = this.parser.parseInline(tokens);
        return /^<figure>/.test(inner) ? inner : `<p>${inner}</p>\n`;
      },
    },
  });
  return { html: marked.parse(body) as string, toc };
}

/** The search index of one language: one entry per section (page intro, every h2 / h3) with the page title, the section's
 *  heading and url (#id) and its plain text, so a word found in the text leads straight to the section it is in. */
export function searchIndex(lang: Lang) {
  const out: { t: string; h: string; u: string; s: string; x: string }[] = [];
  for (const slug of ['index', ...ORDER]) {
    const doc = DOCS[lang][slug];
    const { html } = renderDoc(lang, slug);
    const base = slug === 'index' ? `/${lang}/docs/` : `/${lang}/docs/${slug}/`;
    const section = doc.section ? t(lang, `docs.s.${doc.section}`) : t(lang, 'docs.title');
    const plain = (h: string) => h.replace(/<(script|style)[\s\S]*?<\/\1>/g, '').replace(/<[^>]+>/g, ' ').replace(/&amp;/g, '&').replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"').replace(/&#39;/g, "'").replace(/\s+/g, ' ').trim();
    const parts = html.split(/(?=<h[23] id=")/);
    for (const part of parts) {
      const m = part.match(/^<h[23] id="([^"]+)">([\s\S]*?)<\/h[23]>/);
      const heading = m ? plain(m[2]) : '';
      const text = plain(m ? part.slice(m[0].length) : part);
      out.push({ t: doc.title, h: heading, u: m ? `${base}#${m[1]}` : base, s: section, x: (m ? '' : (doc.description ? doc.description + ' ' : '')) + text.slice(0, 3000) });
    }
  }
  return out;
}
