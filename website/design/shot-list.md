# Shot list: real screenshots still needed

Everything on the site today is real: launcher screens of MangoClient 2.4.2 taken from your own data with WebDriver (EN and DE), your wallpapers and your icon. These are the shots that could not be taken automatically. Each one has a place waiting in the docs or on the home page; until it exists, that place shows text or the live replica, never a placeholder.

How to take them:

- **Launcher**: window at **1440 x 900** (inner size), English UI, then the same in German. PNG. Your real profiles are fine.
- **In game**: Minecraft **1.21.11** Fabric with MangoConfig 1.14.2, window **1920 x 1080**, GUI scale Auto, press **F2** (lands in `instances/<id>/screenshots`). Game language English, then German for the `de` copy. A daytime world with some terrain behind the menu reads best.
- Name each file as in the first column, then `node scripts/import-shots.mjs en <files>` (and `de`); it writes the WebP sizes into `assets/shots/<lang>/`.

## In game (MangoConfig)

Taken on 15 December 2026 together with the owner (English game language, 1280 x 720 window, cropped to the game): `ingame-menu-mods`, `-hud`, `-overlays`, `-pvp`, `-visuals`, `-music`, `-settings`, `ingame-cosmetics`, `ingame-options`, `ingame-keybinds`, `ingame-hud-edit`, `ingame-hud-play` (26.3), `ingame-pause`, `ingame-title` (1.21.11). Still open: the same in German, and the rows below marked open.

### Original list

| File | Screen | State |
| --- | --- | --- |
| `ingame-menu-mods` | MangoConfig menu, **Mods** page | Zoom, Freelook and Mango Badge on, Crosshair off; menu open over a world (Right Shift) |
| `ingame-menu-hud` | Menu, **HUD** page | FPS, Armour, Keys, Coordinates on |
| `ingame-hud-edit` | **Edit HUD** | FPS top left, Keys bottom left, Armour bottom right, one module hovered so its gear shows |
| `ingame-hud-play` | Plain gameplay | the same HUD modules visible, custom crosshair on (Cross + dot) |
| `ingame-cosmetics` | Menu, **Cosmetics** page | your skin in 3D with a cape, wings and a hat picked |
| `ingame-options` | **Options** overview (from the pause menu) | the area cards |
| `ingame-keybinds` | Options, **Key binds** page | one bind waiting for a key ("Press a key"), one clash in red |
| `ingame-title` | **Title screen** | account chip visible |
| `ingame-pause` | **Pause menu** | in a world |
| `ingame-loading` | **Loading screen** | MangoClient icon and the mango progress line (catch it while a world loads) |
| `ingame-lyrics` | Gameplay with **Sky Lyrics** on | a song playing, a lyric line in the sky, Now Playing in the HUD |
| `ingame-failed` | the **"MangoConfig failed to load"** notice | e.g. on 1.21.4 (no menu there): press Right Shift |

## Launcher: states that need a person (sign-in, a real install, a real crash)

| File | Screen | State |
| --- | --- | --- |
| `cosmetics` (retake) | **Cosmetics** | signed in with Microsoft so your real skin shows. In the automatic run the skin rendered black: either the skin is dark, or the skin did not load (please check) |
| `launch-progress` | **Home** while launching | staged progress at the download step, first launch of a profile so **In-game menu (Chromium)** is in the list |
| `install-plan` | **Discover**, Install on Iris | instance picker with one profile dimmed and its reason, then the dependency plan dialog |
| `update-all` | a profile's **Mods**, Update all | the update plan with one update unticked |
| `crash-analysis` | **What happened?** after a crash | likely causes with confidence |
| `signin-window` | **Microsoft sign-in** window | the Microsoft page, before typing anything (no e-mail visible) |
| `update-available` | title bar and the **Install and restart / Later** dialog | from an older build when 2.4.2 is published |
| `onboarding-account` | first start, **Account** step | with a fresh data folder (`MANGOCLIENT_HOME=/tmp/x`) |

## Operating system dialogs (install docs)

| File | Screen |
| --- | --- |
| `os-smartscreen` | Windows SmartScreen "Windows protected your PC" with More info opened (Windows 11) |
| `os-gatekeeper` | macOS "MangoClient can't be opened" and System Settings, Privacy & Security, **Open Anyway** |
| `os-linux-menu` | the Linux application menu with MangoClient in it after **Show in your applications** |

## Also useful

- A **1200 x 630** social preview (`og.png`) made from the Home screenshot over a wallpaper. Today the pages point to the Home screenshot itself.
- The **Impressum**: the footer links to `/impressum.html` as on the current site. Put the existing file into `website/static/` (copied to the site root as is), or send me its text and I add it as a page in both languages.
