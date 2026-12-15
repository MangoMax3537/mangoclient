# Audit: mangoclient.com today and four other launchers

Read on 14 December 2026 from the live pages.

## mangoclient.com (current)

**Structure.** Pixel "MANGO" banner on Minecraft terrain; "Mods, profiles and accounts. One launcher."; three CTA buttons, one per OS; "Three jobs, done properly" with "Everything below is in the client today. Nothing here is a roadmap item."; Discover mods / Profiles / Account switching sections with UI replicas; "No ads. No spam. No catch."; "Pick your build"; footer with Discord, GitHub, Impressum and the Mojang disclaimer.

**Keep.**
- The headline. It is specific and true; the new hero keeps it word for word.
- Honest, dry copy and the "nothing here is a roadmap item" stance. The new page only names shipped features and pulls numbers (sizes, versions, module counts) from the release and the mod source at build time.
- The macOS note with `xattr -cr`, the Intel Mac note, the Impressum and the disclaimer.

**Fix.**
- The hero does not show the product. The banner is a logo, not the launcher; a visitor sees no real screen until the first section.
- The replicas are drawn, not real. They drift from the app (2.4 looks different from 2.0) and read as mock-ups.
- MangoConfig, the thing no other launcher has, is not on the page at all.
- Download buttons all link to `/releases/latest`; no sizes, no file names, no checksum link, nothing for phones. "CurseForge · soon" contradicts "nothing here is a roadmap item" (CurseForge was removed on 2026-11-20).
- No docs. Help lives in Discord.

## Lunar Client

Dark cinematic hero, "A modpack for all modern versions of Minecraft!", Download and Store, four icon tiles ("65+ Modifications", "More than 2x Boosted Frames"), a hosting partner banner, news carousel, big social footer. Support and FAQ on separate hosts.

- **Does well:** confident brand, clear single download, news shows the project is alive.
- **Generic:** the four icon tiles with numbers, store and partner banners dominate; marketing claims without proof.
- **Beat it with:** real screens, no store, every claim checkable in the docs.

## Dawn (ex-Feather)

"Free Minecraft Client", desktop screenshot under the headline, feature tabs, "100+ modules", partner cards (Aternos, Medal, Donut SMP), five download options, an "About this download" disclosure (ads, cosmetics sold, autostart). No public knowledge base; support is a ticket form with "Ask AI".

- **Does well:** the honest download disclosure; screenshot right under the headline.
- **Generic:** SEO headline ("Free Minecraft Client" everywhere), partner logo walls.
- **Beat it with:** the same honesty without the ads to disclose, and real docs instead of tickets.

## Modrinth App

"Download Modrinth App" (Beta), large app screenshot, a long run of feature sections (mod management, modpacks, performance, included mods carousel, instance import, open source, sync, skins), honest note that the Linux packages may be rough and pointing to Prism.

- **Does well:** product-first hero, dry humour, honest about its own limits.
- **Generic:** after the hero it becomes a standard feature-section stack; the mod carousel repeats.
- **Beat it with:** fewer, denser sections, an interactive piece that teaches something real (which version gets MangoConfig).

## Prism Launcher

"Prism Launcher", one Download (Windows by default, no OS detection), light and dark screenshots per OS, features, "Get involved", sponsors, and a real wiki with search.

- **Does well:** a proper wiki with getting-started pages and search; principled, no hype.
- **Generic:** stock four-feature layout; download defaults to Windows.
- **Beat it with:** docs as good as Prism's, but with screenshots of the real current UI in both languages and the home page's OS detection.

## What the new site does with this

1. The product in the first screen: the real launcher window (2.4.2, your profiles) over the launcher's own wallpaper.
2. MangoConfig gets its own section with a working copy of the module cards and a version picker that uses the launcher's real rules.
3. Downloads show every build with its real file name and size from the GitHub release, highlight the visitor's system, and say what to do on a phone.
4. A docs section (22 pages, EN and DE) with search, left nav, on-this-page and prev/next.
5. At most four app screenshots on the home page (Home, Discover, Cosmetics, plus the live MangoConfig board); every other screen lives in the docs.
