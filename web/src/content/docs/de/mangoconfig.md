---
title: MangoConfig
description: Die Mod im Spiel, die mit MangoClient kommt: wo sie läuft, wie du sie öffnest und wie du sie ausschaltest.
---
MangoConfig ({{mod}}) ist die eigene Fabric-Mod von MangoClient. Beim Klick auf Spielen legt der Launcher das passende Jar in deine Fabric- und Quilt-Profile. In der Mod-Liste ist sie ausgeblendet; installieren oder updaten musst du sie nie.

## Menü öffnen

![Das MangoConfig-Menü über dem Spiel: Seite Mods mit Zoom, Freelook, Fadenkreuz, Fullbright und Mango-Abzeichen](shot:ingame-menu-mods "Das Menü auf Minecraft 26.3 (Spielsprache Englisch).")

- Drück die <kbd>rechte Umschalttaste</kbd> in einer Welt, auf dem Titelbildschirm oder im Pausenmenü.
- Zu geht es mit derselben Taste oder <kbd>Esc</kbd>.
- Die Taste änderst du im Menü auf der Seite **Einstellungen** (**MangoConfig öffnen**).

Auf Minecraft {{webMenu}} ist das Menü die Seite des Launchers selbst, von Chromium im Spiel gezeichnet: gleicher Look wie der Launcher, dein Skin in 3D, Cosmetics und Account-Wechsel. Steht das Spiel weder auf Englisch noch auf Deutsch, nimmt es die Sprache des Launchers.

Seiten: **Mods**, **Cosmetics**, **HUD**, **Grafik**, **PvP**, **Overlays**, **Musik**, **Video**, **Steuerung** und **Einstellungen**. Siehe [Module](doc:modules/).

## Welche Versionen

MangoConfig {{mod}} gibt es für jede Minecraft-Version von {{mcOldest}} bis {{mcNewest}}:

{{mcList}}

| Minecraft | Was du bekommst |
| --- | --- |
| {{webMenu}} | Alles, auch das Menü im Launcher-Stil |
| alle anderen mitgelieferten Versionen | Titelbildschirm, Pausenmenü, Ladebildschirm, HUD und Module; das Menü im Launcher-Stil noch nicht |

> [!NOTE]
> MangoConfig kommt nur in **Fabric**- und **Quilt**-Profile, für deren Minecraft-Version es ein mitgeliefertes Jar gibt (genau passend). Vanilla, Forge und NeoForge laufen ohne. Ein Vanilla-Profil wird nur auf Fabric umgestellt, wenn du MangoConfig dort auf **An** stellst.

## Titel-, Pausen- und Ladebildschirm

![Der MangoClient-Titelbildschirm auf 1.21.11 mit Account-Chip, MangoConfig-Knopf und Phosphor-Icons](shot:ingame-title "Der Account-Chip sitzt oben rechts.")

- Der Ladebildschirm zeigt das MangoClient-Icon und eine dünne Fortschrittslinie in Mango.
- Titelbildschirm und Pausenmenü bekommen den MangoClient-Look mit Phosphor-Icons; Text bleibt in der Minecraft-Schrift.
- Der Account-Chip auf dem Titelbildschirm wechselt deine Launcher-Accounts, ohne dass du das Spiel verlässt.
- **MangoClient-Titelbildschirm** in den Einstellungen des Menüs schaltet den Titelbildschirm ab.

## Discord-Status

Beim Spielen zeigt Discord „Minecraft <version>“ und In the Menu, In a World oder deinen Server, mit deinem Kopf oder dem Server-Icon. Läuft unter Windows, macOS und Linux, auch mit Discord aus Flatpak oder Snap und mit Vesktop.

## MangoConfig ausschalten

Öffne im Profil **Einstellungen, Spiel, MangoConfig**:

- **Aus** schaltet es für dieses Profil ab.
- **Standard** folgt der launcherweiten Einstellung.
- **An** schaltet es überall ein, wo es laufen kann.

Einen launcherweiten Schalter für MangoConfig gibt es noch nicht, also stell jedes Profil auf Aus.

Nur das Menü im Launcher-Stil schaltest du unter **Einstellungen, Spiel, Launcher-Menü im Spiel** ab. Chromium wird dann nicht heruntergeladen.

## Wo die Einstellungen liegen

Pro Profil in `config/mangoconfig.json` im Profilordner, mit einer Sicherungskopie daneben.
