---
title: MangoConfig
description: The in-game mod that comes with MangoClient: where it runs, how to open it, how to turn it off.
---
MangoConfig ({{mod}}) is MangoClient's own Fabric mod. The launcher adds the right jar to your Fabric and Quilt profiles when you press Play. It is hidden from the mod list; you never install or update it yourself.

## Open the menu

![The MangoConfig menu over the game: Mods page with Zoom, Freelook, Crosshair, Fullbright and Mango Badge](shot:ingame-menu-mods "The menu on Minecraft 26.3.")

- Press <kbd>Right Shift</kbd> in a world, on the title screen or in the pause menu.
- Close it with the same key or <kbd>Esc</kbd>.
- Change the key in the menu's **Settings** page (**Open MangoConfig**).

On Minecraft {{webMenu}} the menu is the launcher's own page, drawn by Chromium in game: same look as the launcher, your 3D skin, cosmetics and account switching. If the game is in neither English nor German, it uses the launcher's language.

Pages: **Mods**, **Cosmetics**, **HUD**, **Visuals**, **PvP**, **Overlays**, **Music**, **Video**, **Controls** and **Settings**. See [Modules](doc:modules/).

## Which versions

MangoConfig {{mod}} ships for every Minecraft version from {{mcOldest}} to {{mcNewest}}:

{{mcList}}

| Minecraft | What you get |
| --- | --- |
| {{webMenu}} | Everything, including the launcher-style menu |
| all other bundled versions | Title screen, pause menu, loading screen, HUD and modules; no launcher-style menu yet |

> [!NOTE]
> MangoConfig only goes into **Fabric** and **Quilt** profiles whose Minecraft version has a bundled jar (exact match). Vanilla, Forge and NeoForge run without it. A vanilla profile switches to Fabric only if you set its MangoConfig to **On**.

## Title, pause and loading screens

![The MangoClient title screen on 1.21.11 with the account chip, MangoConfig button and Phosphor icons](shot:ingame-title "The account chip is top right.")

- The loading screen shows the MangoClient icon and a thin mango progress line.
- Title screen and pause menu get MangoClient's look with Phosphor icons; text keeps Minecraft's font.
- The account chip on the title screen switches launcher accounts without leaving the game.
- **MangoClient title screen** in the menu's Settings turns the title screen off.

## Discord status

While you play, Discord shows "Minecraft <version>" plus In the Menu, In a World or your server, with your head or the server icon. Works on Windows, macOS and Linux, including Flatpak or Snap Discord and Vesktop.

## Turn MangoConfig off

In the profile, open **Settings, Game, MangoConfig**:

- **Off** turns it off for this profile.
- **Default** follows the launcher-wide setting.
- **On** turns it on wherever it can run.

There is no launcher-wide switch for MangoConfig yet, so set each profile to Off.

To turn off only the launcher-style menu, use **Settings, Game, Launcher menu in the game**. Chromium is then not downloaded.

## Where its settings are

Per profile in `config/mangoconfig.json` in the profile's folder, with a backup copy next to it.
