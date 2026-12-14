# Attributions

## Loader logos (`loaders/`)

Shown only to identify which mod loader an instance or filter uses. The logos and names are the trademarks of their projects.

| File | Source | Licence |
| --- | --- | --- |
| `fabric.png` | FabricMC/fabric-loader, `src/main/resources/ui/icon/fabric_x128.png` | Apache-2.0 |
| `quilt.png` | QuiltMC/art, `brand/128png/quilt_logo_transparent.png` | CC0 1.0 |
| `neoforge.png` | neoforged/NeoForge, `src/main/resources/neoforge_icon.png` | LGPL-2.1 (repository) |
| `forge.svg` | MinecraftForge/MinecraftForge, `docs/assets/Forge_logo.svg`: the anvil mark only (the wordmark cut away), filled in the logo's own orange `#DFA86A` so it reads on the dark UI | LGPL-2.1 (repository) |

## MangoConfig (mod/)

| File | Source | Licence |
| --- | --- | --- |
| `mod/tools/brand/discord.svg` (rendered into `textures/icons/discord_*.png`) | Simple Icons 16.41.0, `icons/discord.svg` (Discord's mark) | CC0 1.0 |
| `textures/ui/*`, `textures/icons/*` (all other icons) | Phosphor Icons, bold weight, from `phosphor-svelte` 3.1.1 | MIT |
| `web/inter.woff2` | Inter Variable (latin), from `@fontsource-variable/inter` (the launcher's font) | OFL-1.1 |
| `web/icons/*` | Phosphor Icons, bold, rendered at each drawn size by `mod/tools/generate-icons.js --web` | MIT |
| `web/menu/*` (built by `npm run build:ingame`) | The launcher's own UI (`ui/src/ingame`), with its fonts (Inter, Bricolage Grotesque, OFL-1.1) and Phosphor icons (MIT) | as listed above |
| `src/jcef/java/org/cef/**` | CinemaMod's java-cef fork, commit `eaeb3d4370aa3526ee237ad1981ad59af3de4dd1` (the Java side of Chromium Embedded Framework); licence text in `src/jcef/resources/META-INF/JCEF-LICENSE.txt` | BSD-3-Clause |
| Chromium/CEF natives (not in the jar; passed in with `-Dmangoconfig.cef=<dir>`) | CinemaMod java-cef builds, same commit | BSD-3-Clause (CEF), Chromium's licences |
