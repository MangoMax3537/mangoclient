# Design spec: mangoclient.com

The site is the launcher, at web scale. Every token below is the launcher's own (`ui/src/app.css`); where the site needs something the app does not have (fluid type, page grid), it is derived from those tokens. Source of truth for the site: `src/site.css`.

## Direction

Two hero directions were drawn (Claude Design canvas "mangoclient.com hero directions"):

- **A, Stage** (built): the launcher's Home hero at site scale. A real wallpaper full bleed, the headline where the launcher puts the profile name, the real launcher window bleeding off the right edge, the stepped pixel edge closing the stage.
- **B, Window**: plain ink ground, a narrow text column, the real Discover screen cropped hard off the right with Cosmetics as a second plane.

A was chosen: it is the one thing a visitor recognises again when they open the app (same wallpaper set, same notched Play button, same stepped edge), and it keeps game imagery where B reads like any desktop tool.

## Colour

| Token | Value | Use |
| --- | --- | --- |
| `--ink-0` | `#0b0c0e` | page |
| `--ink-1` | `#111316` | footer, code, download cards |
| `--ink-2` | `#16181c` | raised rows, doc nav hover |
| `--ink-3` | `#1c1f24` | buttons |
| `--ink-4` | `#262a31` | button hover |
| `--line` | `#2f333b` | borders; `--line-soft` `#1f2328` between rows; `--line-stage` `#3a3f48` on images |
| `--paper` | `#f4f1ea` | text |
| `--paper-dim` | `#c4c0b5` | secondary text (10.8:1 on ink-0) |
| `--paper-mute` | `#a19e95` | tertiary text, captions (7.3:1 on ink-0) |
| `--mango` | `#ffad32` | primary fill, focus ring, active nav, kickers; hover `#ffbd57`; text on it `#1a1100` (10.0:1) |
| `--leaf` / `--sky` / `--tomato` | `#86b86b` / `#7fa9c4` / `#ed665c` | ok / note / error only |

Mango is spent on: the primary download button, the focus ring, the active nav underline, section kickers, ENABLED module buttons, feature icons. Nowhere as a background wash.

## Type

| Role | Face | Size |
| --- | --- | --- |
| Hero | Bricolage Grotesque Variable 800, -0.03em, 0.95 | `clamp(2.5rem, 1.1rem + 3.9vw, 4.75rem)` |
| Section title | Bricolage 750, -0.025em | `clamp(1.75rem, 1.2rem + 2.2vw, 2.75rem)` |
| Doc title | Bricolage 800 | `clamp(2rem, 1.5rem + 2vw, 2.9rem)` |
| H3 | Bricolage 700 / Inter 600 in lists | 1.5625rem / 1.0625rem |
| Body | Inter Variable 400, line-height 1.6 | 1.0625rem (17px) |
| Lede | Inter 400, 1.5 | 1.25rem |
| Small, captions | Inter | 0.875rem / 0.8125rem |
| Code, versions, sizes, paths | JetBrains Mono 400/500, tabular figures | 0.875rem |

All fonts are self-hosted woff2 subsets (latin, latin-ext) from Fontsource; two are preloaded. Text sizes are in rem, so browser zoom and text scaling work.

## Spacing and layout

- 4px grid: 4, 8, 12, 16, 24, 32, 48, 64, 96, 128.
- Page: max 1280px content, gutter `clamp(20px, 5vw, 64px)`; sections `clamp(64px, 9vw, 128px)` top and bottom, one hairline between sections.
- Screenshots bleed off the outer edge (`margin-right: -(gutter + 6vw)`), never sit in a centred card.
- Docs: 260px nav, content max 46rem (about 75 characters), 220px "On this page".
- Left aligned everywhere; nothing centred but icons in squares.

## Shape

- **No radius anywhere.** Corners are square or notched.
- **Notch**: top-right and bottom-left cut, 6px (buttons), 10px (cards, callouts, code), 16px (screenshots, the module menu).
- **`.nb`**: a notched box whose 1px border follows the cut (the launcher's technique: straight edges and diagonals as background layers).
- **Stepped pixel edge** closes the hero stage, as on the launcher's Home.
- **Status square** (8px, never a circle) for ok / warn / bad.
- **Facts line** with slanted separators: `2.4.1 / AppImage / x86_64 / 512 MB`.

## Components

| Component | Spec |
| --- | --- |
| Primary button (`.btn.accent`) | mango fill, `#1a1100` text, 700, notch 6px; `.big` is 60px tall, notch 10px. Hover `#ffbd57`; active moves 1px down; focus: 2px inner outline in ink. |
| Secondary button (`.btn`) | ink-3 fill, 1px line border, 44px min height; hover ink-4. `.ghost` transparent; `.small` 32px. |
| Text link (`.link`) | paper-dim, underline appears in mango on hover (2px, 4px offset). |
| Header | sticky, 64px, ink-0 at 92%; nav links get a 2px mango underline when current. Below 900px: Menu button (aria-expanded) opens the nav as a list. Language switch is a mono `DE` / `EN` button with `hreflang`. |
| Download card | `.nb` on ink-1; becomes ink-2 with a mango border and a "your system" tag for the detected OS. Each file row: download icon, label, real file name (mono), real size. |
| Feature list | icon + term + one sentence, hairlines between rows. Not cards. |
| Module card | a copy of the in-game card: 40px icon square (mango when on, slashed for "hide" modules), name, description, full-width ENABLED / DISABLED button (`aria-pressed`). |
| Tabs | `role=tablist`; selected tab is paper on ink; arrow keys, Home, End. |
| Segmented choice | radio inputs styled as mono pills; checked = paper fill. |
| Verdict | `.nb` with status square, title, sentence, wallpaper name; `aria-live=polite`. |
| Code block | ink-1, 1px line, mono 14px, horizontal scroll, Copy button (shows "Copied" in leaf for 1.6s; falls back to selecting the text). |
| Doc callout | `.nb` on ink-1 with a Phosphor icon: note (sky, info), tip (leaf, lightbulb), warning (mango border, warning), important (tomato border, warning-octagon). |
| Doc nav | section headings in mono, links with a 2px mango left bar when current. |
| Search | 40px field, `/` focuses it; results are a listbox (arrow keys, Enter opens, Escape clears). Index is a static JSON per language, loaded on first focus. |
| On this page | sticky; the heading in view is marked with a mango left bar. |
| Prev / next | two `.nb` boxes, label in mute, title in 600. |

## States

| State | Look |
| --- | --- |
| Hover | one step up the ink scale, or paper text for links; mango underline on text links |
| Focus | 2px mango outline, 3px offset (inside on notched fills); visible on every control |
| Active | 1px down (buttons, toggles) |
| Selected / current | paper fill (tabs, segments), mango bar (nav, toc) |
| Disabled | 45% opacity, `not-allowed` cursor |
| Your system | mango border and tag on the download card |

## Breakpoints

| Width | Change |
| --- | --- |
| < 600 | hero kicker hidden, lede at body size; on phones "Other systems" and the facts line hide (the button already lists every build) |
| < 900 | header nav in the Menu; hero, splits and columns stack; screenshots bleed 25 to 30vw off the right; docs nav folds behind "Browse the docs"; footer in two columns |
| < 1000 | module board and picker stack; download cards stack |
| < 1200 | docs lose the right "On this page" column |
| 1280 to 1600+ | content stays 1280 wide; the hero screenshot bleeds further |

## Motion

All transitions use the launcher's `--ease: cubic-bezier(0.2, 0.7, 0.2, 1)` and are 100 to 240ms. Only `transform`, `opacity` and colours animate. `prefers-reduced-motion: reduce` cuts every duration to ~0 and turns off smooth scrolling.

| What | Duration |
| --- | --- |
| Button and link colour | 160ms |
| Button press (1px down) | 100ms |
| Module toggle (fill and icon colour) | 160ms |
| Tab and segment selection | 160ms |
| MangoConfig section wallpaper swap (fade out, swap, fade in) | 240ms + 120ms |
| Copy button "Copied" | instant, resets after 1.6s |

There is no load animation, no scroll-triggered reveal and no auto-advancing carousel.

## Images

- Launcher screenshots: real MangoClient 2.4.2 on the owner's data, 1440 x 900, captured by WebDriver; WebP at 1440 and 960 wide, per language (`assets/shots/en`, `assets/shots/de`).
- Wallpapers: the owner's set from `assets/backgrounds`, WebP at 1920 and 800. The MangoConfig section picks the wallpaper the launcher would pick for the chosen version (`backgrounds.json` rules).
- Icons: Phosphor bold, inlined from `@phosphor-icons/core`. No other icon source.
- Every image has alt text; decorative wallpapers have empty alt.

## Accessibility

Skip link, landmarks, one h1 per page, labelled navs, `aria-current`, real buttons for every action, tabs and listbox with keyboard support, `aria-live` for the verdict, 4.5:1 text contrast or better, 44px touch targets on primary controls, `lang` on the page and on the English changelog inside German docs, `hreflang` alternates.

## Privacy

No third-party host at runtime: fonts, images, scripts and the search index are served from the site. No cookies, no analytics. `serve.mjs` sends a strict CSP (`default-src 'self'`) to prove it.
