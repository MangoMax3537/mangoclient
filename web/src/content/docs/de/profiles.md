---
title: Profile
description: Ein Profil pro Setup: Version, Loader, RAM, Java, Fenster, Aussehen.
---
Ein Profil (oder Instanz) ist ein eigenes Minecraft-Setup mit Version, Loader, Mods, Packs, Welten, Einstellungen und Spielzeit. Profile teilen sich nie Mods.

![Das Profil ZirtoCraft: Spielen, Tabs, Spielzeit und das letzte Log](shot:instance "Die Übersicht eines Profils.")

## Loader

Wählst du beim Erstellen oder später unter **Einstellungen, Spielversion und Loader**:

- **Vanilla**: Minecraft pur.
- **Fabric** und **Quilt**: schlanke Mod-Loader. Fabric bekommt Fabric API, beide bekommen MangoConfig, wenn es einen Build gibt.
- **Forge** und **NeoForge**.

## Bibliothek

**Bibliothek** zeigt alle Profile als Karten oder Liste. Such nach Name, Gruppe oder Tag, filtere nach Tag, sortier nach zuletzt gespielt, Name oder Spielzeit. Gruppen haben bis zu 48 Zeichen, ein Profil bis zu 12 Tags mit je bis zu 24.

Rechtsklick auf ein Profil: Spielen oder Beenden, Öffnen, Umbenennen (<kbd>F2</kbd>), Symbol ändern, Hintergrund ändern, Gruppe und Tags, Duplizieren, Ordner öffnen, Als .mrpack exportieren, Löschen, **Was ist passiert?** (nach einem Absturz), Diagnose exportieren.

![Bibliothek mit fünf Profilen](shot:library)

## RAM

Jedes Profil hat seinen eigenen Wert. Neue starten mit **Standard für neue Instanzen** aus den Einstellungen:

| Dein RAM | Standard |
| --- | --- |
| unter 6 GB | die Hälfte, max. 2 GB |
| 6 bis 12 GB | 3 GB |
| 12 bis 24 GB | 4 GB |
| 24 bis 48 GB | 5 GB |
| über 48 GB | 6 GB |

Der Regler geht in 256-MB-Schritten von 1 GB bis zu deinem RAM minus 2 GB (unter 6 GB: die Hälfte) und warnt ab 75 %. Modpacks können einen empfohlenen Wert anzeigen.

## Java

In den Profil-Einstellungen unter **Einstellungen, Java**:

- **Automatisch** (Standard): dein gesetzter Pfad, eine von MangoClient installierte Runtime, eine vom System, sonst wird Temurin beim ersten Start geladen.
- Eine erkannte Runtime aus der Liste.
- **Eigener Pfad...** zu deinem eigenen `java`.

Fehlt das nötige Java, bietet die Seite an, es gleich zu installieren. Die **Java-Argumente** des Profils kommen nach denen aus den Einstellungen.

## Spielfenster

- **Standard**: die Größe aus den Einstellungen (1280 × 720, wenn nicht geändert).
- **Eigene Größe**: Breite und Höhe oder eine Vorgabe (854 × 480, 1280 × 720, 1600 × 900, 1920 × 1080).
- **Vollbild**. (Maximiert starten kann Minecraft nicht.)

## Symbol und Hintergrund

- **Symbol**: ein Block aus deinen Spieldateien, ein Bild (PNG, JPG, WebP oder GIF, max. 10 MB) oder das Modpack-Logo.
- **Hintergrund** hinter dem Profil auf Start: **Auto** (Launcher-Hintergründe, alle 30 Sekunden ein neuer), ein einzelnes **Bild**, das **Minecraft-Panorama** der Version, **Dein Bild** (eingepasst in 1920 × 1080) oder **Keiner**. Mit Abdunkeln und Unschärfe anpassen.

## MangoConfig pro Profil

Die Zeile **MangoConfig** steht auf Standard, An oder Aus. Wo MangoConfig nicht läuft, steht **Aus (nicht unterstützt)**. Siehe [MangoConfig](doc:mangoconfig/).

![Die Einstellungen eines Profils: Name, Gruppe, Tags, Symbol und Hintergrund](shot:instance-settings)
