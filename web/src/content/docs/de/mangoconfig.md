---
title: MangoConfig
description: Die Mod im Spiel, die mit MangoClient kommt: wo sie läuft, wie du sie öffnest und wie du sie ausschaltest.
---
MangoConfig ist eine Fabric-Mod, gemacht für MangoClient. Der Launcher liefert sie mit ({{mod}}) und legt beim Klick auf Spielen das passende Jar in deine Fabric- und Quilt-Profile. In der Mod-Liste des Profils ist sie ausgeblendet, und du installierst oder aktualisierst sie nie selbst.

## Menü öffnen

![Das MangoConfig-Menü über dem Spiel: Seite Mods mit Zoom, Freelook, Fadenkreuz, Fullbright und Mango-Abzeichen](shot:ingame-menu-mods "Das Menü im Spiel, hier auf Minecraft 26.3 (englische Spielsprache).")

Drück die <kbd>rechte Umschalttaste</kbd> in einer Welt, auf dem Titelbildschirm oder im Pausenmenü. Nochmal drücken oder <kbd>Esc</kbd> schließt es. Die Taste änderst du auf der Seite **Einstellungen** des Menüs (**MangoConfig öffnen**).

Auf Minecraft {{webMenu}} ist das Menü die Seite des Launchers selbst, von Chromium im Spiel gezeichnet: dieselben Karten, Schriften und Hintergründe wie im Launcher, dein Skin in 3D, Cosmetics und Account-Wechsel. Ist das Spiel weder auf Englisch noch auf Deutsch eingestellt, folgt es der Sprache des Launchers.

Die Seiten des Menüs: **Mods**, **Cosmetics**, **HUD**, **Grafik**, **PvP**, **Overlays**, **Musik**, **Video**, **Steuerung** und **Einstellungen**. Siehe [Module](doc:modules/).

## Welche Versionen

MangoConfig {{mod}} liegt jeder Minecraft-Version von {{mcOldest}} bis {{mcNewest}} bei:

{{mcList}}

| Minecraft | Was du bekommst |
| --- | --- |
| {{webMenu}} | Alles, auch das Menü im Launcher-Stil |
| alle anderen mitgelieferten Versionen | Titelbildschirm, Pausenmenü, Ladebildschirm, HUD und Module; das Menü im Launcher-Stil gibt es dort noch nicht |

> [!NOTE]
> MangoConfig kommt nur in **Fabric**- und **Quilt**-Profile, für deren Minecraft-Version ein Jar mitgeliefert wird, genau passend. Vanilla-, Forge- und NeoForge-Profile laufen ohne. Ein Vanilla-Profil wird nur auf Fabric umgestellt, wenn du MangoConfig dort selbst auf **An** stellst.

## Titel-, Pausen- und Ladebildschirm

![Der MangoClient-Titelbildschirm auf 1.21.11 mit Account-Chip, MangoConfig-Knopf und Phosphor-Icons](shot:ingame-title "Der Titelbildschirm; der Account-Chip sitzt oben rechts.")

MangoConfig ersetzt den Ladebildschirm von Mojang durch das MangoClient-Symbol und eine dünne Fortschrittslinie in Mango, und gibt Titelbildschirm und Pausenmenü den Look von MangoClient mit Phosphor-Symbolen. Text bleibt in der Schrift von Minecraft. Der Account-Chip auf dem Titelbildschirm wechselt zwischen deinen Launcher-Accounts, ohne zurück in den Launcher zu müssen. **MangoClient-Titelbildschirm** in den Einstellungen des Menüs schaltet den Titelbildschirm ab.

## Discord-Status

Während du spielst, zeigt Discord „Minecraft <version>“ und In the Menu, In a World oder den Server, auf dem du bist, mit deinem Kopf oder dem Symbol des Servers. Das funktioniert unter Windows, macOS und Linux, auch mit Discord aus Flatpak oder Snap und mit Vesktop.

## MangoConfig ausschalten

Für ein Profil: Öffne das Profil, **Einstellungen, Spiel, MangoConfig**, und wähle **Aus**. **Standard** folgt der launcherweiten Einstellung; **An** schaltet es überall ein, wo es laufen kann.

In den Einstellungen gibt es noch keinen launcherweiten Schalter für MangoConfig selbst: Stell jedes Profil auf Aus.

Nur das Menü im Launcher-Stil lässt sich unter **Einstellungen, Spiel, Launcher-Menü im Spiel** ausschalten; Chromium wird dann nicht heruntergeladen.

## Wo die Einstellungen liegen

MangoConfig speichert seine Einstellungen pro Profil in `config/mangoconfig.json` im Ordner des Profils, mit einer Sicherungskopie daneben.
