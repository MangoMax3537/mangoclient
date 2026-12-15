# mangoclient.com

The website of MangoClient: home page, Launcher, MangoConfig, Download, Impressum and the docs, in English (`/en/`) and German (`/de/`). Built with [Astro](https://astro.build) into static files; `/` forwards by browser language.

```sh
cd web
npm install
npm run dev        # http://localhost:5182, reloads on every change
npm run build      # static site in dist/ (upload anywhere)
```

Data the site shows comes from the project, never typed by hand:

```sh
npm run release       # src/data/release.json: latest GitHub release, file names, sizes (the page also refreshes it live)
npm run mangoconfig   # src/data/mangoconfig.json: modules, defaults, versions (reads ../mod and ../bundle)
npm run contributors  # src/data/contributors.json + avatars in public/assets/contributors
node scripts/make-og.mjs           # link preview images in public/assets/og
node scripts/import-shots.mjs en <file.png>...   # add real screenshots (WebP 1440/1280 and 960 wide)
```

## Structure

| Path | What |
| --- | --- |
| `src/layouts/Base.astro` | page frame: head, SEO, header, footer, page script |
| `src/components/` | `Seo`, `Header`, `Footer`, `Hero`, `KeyPoints`, `WhoBehind`, `SectionHead`, `FeatureList`, `Downloads`, `ModuleBoard`, `VersionPicker`, `DocsLayout`, `Forward` |
| `src/pages/[lang]/` | `index`, `launcher`, `mangoconfig`, `download`, `impressum`, `docs/index`, `docs/[slug]`, `search.json` |
| `src/pages/*.astro` | forwards from `/`, `/launcher/`, ... to the visitor's language |
| `src/lib/site.ts` | strings (`t`), links, icons (Phosphor, Simple Icons), screenshots, release data |
| `src/lib/docs.ts` | docs: Markdown rendering, table of contents, search index, changelog from `../CHANGELOG.md` |
| `src/middleware.ts` | loader / Modrinth logos in front of their names, external links in a new tab |
| `src/i18n/en.json`, `de.json` | every string; the build fails if a key is missing in one language |
| `src/content/docs/<lang>/*.md` | the docs pages, order in `src/content/docs/nav.json` |
| `src/content/legal/` | Impressum (German original, English version) |
| `src/styles/site.css`, `src/scripts/site.js` | styles (the launcher's tokens) and the small page script |
| `public/assets/` | fonts, screenshots, wallpapers, logos, contributor avatars, link previews |
| `design/` | audit, design spec, shot list, screenshots of the site |

## SEO

Each page has its own title and description, a canonical URL, `hreflang` links between `/en/` and `/de/` (plus `x-default`), Open Graph and Twitter cards with a 1200 x 630 preview, and JSON-LD: `SoftwareApplication` and `WebSite` on the home page, `SoftwareApplication` on Download, `BreadcrumbList` and `TechArticle` on docs pages. `sitemap-index.xml` (with language alternates) and `robots.txt` are generated.

## Writing docs

Front matter: `title`, `description`. Besides Markdown: `![alt](shot:name "caption")` for real screenshots, `[text](doc:slug/#id)` for links between docs, `> [!NOTE]` / `[!TIP]` / `[!WARNING]` / `[!DANGER]` callouts, and `{{version}}`, `{{mod}}`, `{{mcOldest}}`, `{{mcNewest}}`, `{{webMenu}}`, `{{mcList}}` from `src/data`.

## Rules

Real images only, Phosphor icons (brand marks from Simple Icons), the launcher's tokens and motion, every string in both languages, external links in a new tab, nothing loaded from other sites except the latest release info from GitHub's API. Everything here is MIT licensed, like the launcher.
