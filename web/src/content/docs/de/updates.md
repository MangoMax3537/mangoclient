---
title: Updates
description: Wie MangoClient sich selbst aktualisiert und wann nicht.
---
MangoClient sucht beim Start und alle drei Stunden nach einer neuen Version. Gibt es eine, zeigt die Titelleiste das an:

- **Installieren und neu starten** installiert sie sofort.
- **Später** installiert sie, wenn du den Launcher das nächste Mal schließt.

Laufende Spiele merken davon nichts.

Jedes Update muss bei Größe und SHA-256 stimmen und eine gültige Ed25519-Signatur mit dem Release-Schlüssel von MangoClient haben. Sonst wird es gelöscht.

| Build | Aktualisiert sich selbst? |
| --- | --- |
| Windows-Installer | Ja, im Hintergrund |
| macOS-App im Ordner Programme | Ja |
| macOS-App aus dem Disk-Image, als verschobene Kopie (App Translocation) oder aus einem Ordner ohne Schreibrecht | Nein. Schieb sie in den Ordner Programme |
| Linux-AppImage | Ja, in einem Schritt getauscht |
| Linux-`.deb` | Nein. Installier das nächste `.deb` aus dem [Download-Bereich](/de/download/) |

Was neu ist, siehst du per Klick auf die Versionsnummer in der Titelleiste oder im [Changelog](doc:changelog/).

MangoConfig kommt mit dem Launcher: Beim Klick auf Spielen bekommt jedes Profil das passende Jar.
