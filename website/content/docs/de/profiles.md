---
title: Profile
description: Ein Profil pro Setup: Version, Loader, Arbeitsspeicher, Java, Fenster und Aussehen.
---
Ein Profil (auch Instanz genannt) ist ein Minecraft-Setup mit eigener Spielversion, eigenem Loader, eigenen Mods, Ressourcenpaketen, Shadern, Welten, Einstellungen und eigener Spielzeit. Profile teilen sich nie Mods, deshalb können ein PvP-Setup und ein Modpack nebeneinander existieren.

![Das Profil ZirtoCraft: Kopfzeile mit Spielen, Tabs, Spielzeit und dem letzten Log](shot:instance "Die Übersicht eines Profils: Spielzeit, erstellt, zuletzt gespielt und das letzte Log.")

## Loader

Den Loader wählst du beim Erstellen des Profils, oder später unter **Einstellungen, Spielversion und Loader**:

- **Vanilla**: Minecraft, wie Mojang es ausliefert.
- **Fabric** und **Quilt**: schlanke Mod-Loader. Neue Fabric-Profile bekommen Fabric API. MangoConfig kommt zu Fabric- und Quilt-Profilen, wenn es einen Build für diese Version gibt.
- **Forge** und **NeoForge**.

## Bibliothek

**Bibliothek** zeigt alle Profile als Karten oder als Liste. Such nach Name, Gruppe oder Tag, filtere nach Tag und sortiere nach zuletzt gespielt, Name oder Spielzeit. Ein Rechtsklick auf ein Profil zeigt alles, was du damit tun kannst: Spielen oder Beenden, Öffnen, Umbenennen (<kbd>F2</kbd>), Symbol ändern, Hintergrund ändern, Gruppe und Tags, Duplizieren, Ordner öffnen, Als .mrpack exportieren, Löschen, **Was ist passiert?** nach einem Absturz und Diagnose exportieren.

![Bibliothek mit den Profilen MangoConfig Test, ZirtoCraft, MangoConfig Test 26, Vincent und Fabric 26.4](shot:library)

Gruppen haben bis zu 48 Zeichen; ein Profil kann bis zu 12 Tags mit je bis zu 24 Zeichen haben.

## Arbeitsspeicher

Jedes Profil hat seinen eigenen Wert für den Arbeitsspeicher. Neue Profile starten mit **Standard für neue Instanzen** aus den Einstellungen. Der hängt von deinem Computer ab:

| Dein Computer | Standard |
| --- | --- |
| unter 6 GB | die Hälfte deines RAMs, höchstens 2 GB |
| 6 bis 12 GB | 3 GB |
| 12 bis 24 GB | 4 GB |
| 24 bis 48 GB | 5 GB |
| mehr als 48 GB | 6 GB |

Der Regler geht in Schritten von 256 MB, von 1 GB bis zu deinem RAM minus 2 GB (auf Computern unter 6 GB die Hälfte deines RAMs). Über 75 % deines Speichers warnt er. Modpacks können einen Wert empfehlen; der Launcher zeigt ihn an.

## Java

Unter **Einstellungen, Java** des Profils wählst du:

- **Automatisch** (Standard): ein Pfad, den du gesetzt hast, eine von MangoClient installierte Laufzeit, eine auf deinem System, oder sonst wird Temurin beim ersten Start heruntergeladen.
- eine erkannte Laufzeit aus der Liste,
- **Eigener Pfad...** zu deiner eigenen `java`-Datei.

Ist das nötige Java noch nicht installiert, sagt die Seite das und bietet an, es gleich zu installieren.

Die **Java-Argumente** eines Profils kommen nach den launcherweiten Argumenten aus den Einstellungen.

## Spielfenster

**Standard** nutzt die launcherweite Größe aus den Einstellungen (1280 × 720, wenn du sie nicht änderst). **Eigene Größe** nimmt Breite und Höhe, mit den Vorgaben 854 × 480, 1280 × 720, 1600 × 900 und 1920 × 1080. **Vollbild** startet im Vollbild. Minecraft hat keine Option, maximiert zu starten.

## Symbol und Hintergrund

- **Symbol**: ein Block aus deinen eigenen Spieldateien, ein hochgeladenes Bild (PNG, JPG, WebP oder GIF bis 10 MB) oder das Logo des Modpacks.
- **Hintergrund** (das Bild hinter dem Profil auf Start): **Auto** (die Hintergrundbilder des Launchers, wechselt alle 30 Sekunden), ein einzelnes **Bild**, das **Minecraft-Panorama** dieser Version, **Dein Bild** (eingepasst in 1920 × 1080) oder **Keiner**. Abdunkeln und Unschärfe passen ihn an.

## MangoConfig pro Profil

Die Zeile **MangoConfig** in den Einstellungen des Profils steht auf Standard, An oder Aus. Profile, in denen MangoConfig nicht laufen kann, zeigen **Aus (nicht unterstützt)**. Siehe [MangoConfig](doc:mangoconfig/).

![Die Einstellungen eines Profils: Allgemein mit Name, Gruppe, Tags, Symbol und Hintergrund](shot:instance-settings)
