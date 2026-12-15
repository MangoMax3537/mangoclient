---
title: MangoConfig
description: The in-game mod that comes with MangoClient: where it runs, how to open it, how to turn it off.
---
MangoConfig is a Fabric mod made for MangoClient. The launcher ships it ({{mod}}) and adds the right jar to your Fabric and Quilt profiles when you press Play. It is hidden from the profile's mod list, and you never install or update it yourself.

## Open the menu

![The MangoConfig menu over the game: Mods page with Zoom, Freelook, Crosshair, Fullbright and Mango Badge](shot:ingame-menu-mods "The menu in game, here on Minecraft 26.3.")

Press <kbd>Right Shift</kbd> in a world, on the title screen or on the pause menu. Press it again or <kbd>Esc</kbd> to close. You can change the key in the menu's **Settings** page (**Open MangoConfig**).

On Minecraft {{webMenu}} the menu is the launcher's own page, drawn by Chromium inside the game: the same cards, fonts and background as the launcher, your 3D skin, cosmetics and account switching. It follows the launcher's language when the game is in neither English nor German.

The menu's pages: **Mods**, **Cosmetics**, **HUD**, **Visuals**, **PvP**, **Overlays**, **Music**, **Video**, **Controls** and **Settings**. See [Modules](doc:modules/).

## Which versions

MangoConfig {{mod}} is bundled for every Minecraft version from {{mcOldest}} to {{mcNewest}}:

{{mcList}}

| Minecraft | What you get |
| --- | --- |
| {{webMenu}} | Everything, including the launcher-style menu |
| all other bundled versions | Title screen, pause menu, loading screen, HUD and modules; the launcher-style menu is not available yet |

> [!NOTE]
> MangoConfig is added only to **Fabric** and **Quilt** profiles whose Minecraft version has a bundled jar, matched exactly. Vanilla, Forge and NeoForge profiles run without it. A vanilla profile is switched to Fabric only if you set its MangoConfig to **On** yourself.

## Title, pause and loading screens

![The MangoClient title screen on 1.21.11 with the account chip, MangoConfig button and Phosphor icons](shot:ingame-title "The title screen; the account chip is top right.")

MangoConfig replaces Mojang's loading screen with the MangoClient icon and a thin mango progress line, and gives the title screen and pause menu MangoClient's look with Phosphor icons. Text stays in Minecraft's own font. The title screen's account chip switches between your launcher accounts without going back to the launcher. **MangoClient title screen** in the menu's Settings turns the title screen off.

## Discord status

While you play, Discord shows "Minecraft <version>" and In the Menu, In a World or the server you are on, with your head or the server's icon. It works on Windows, macOS and Linux, including Discord from Flatpak or Snap and Vesktop.

## Turn MangoConfig off

For one profile: open the profile, **Settings, Game, MangoConfig**, and choose **Off**. **Default** follows the launcher-wide setting; **On** turns it on where it can run.

Settings has no launcher-wide switch for MangoConfig itself yet: set each profile to Off.

The launcher-style menu alone can be turned off in **Settings, Game, Launcher menu in the game**; Chromium is then not downloaded.

## Where its settings are

MangoConfig keeps its settings per profile in `config/mangoconfig.json` inside the profile's folder, with a backup copy next to it.
