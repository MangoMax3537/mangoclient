---
title: Updates
description: Wie MangoClient sich selbst aktualisiert und wann nicht.
---
MangoClient sucht beim Start und alle drei Stunden nach einer neuen Version. Gibt es eine, zeigt die Titelleiste das an und du kannst **Installieren und neu starten** oder **Später** wählen. Mit Später wird das Update installiert, wenn du den Launcher das nächste Mal schließt. Laufende Spiele sind nicht betroffen.

Jedes Update wird vor der Nutzung geprüft: Größe und SHA-256 müssen stimmen, und die Datei muss eine gültige Ed25519-Signatur mit dem Release-Schlüssel von MangoClient tragen. Eine unsignierte oder veränderte Datei wird gelöscht.

| Build | Aktualisiert sich selbst? |
| --- | --- |
| Windows-Installer | Ja, der neue Installer läuft im Hintergrund. |
| macOS-App im Ordner Programme | Ja, die App wird ersetzt. |
| macOS-App, gestartet aus dem Disk-Image, als verschobene Kopie (App Translocation) oder aus einem Ordner ohne Schreibrecht | Nein. Verschieb MangoClient in den Ordner Programme. |
| Linux-AppImage | Ja. Die neue Datei kommt neben die alte und wird in einem Schritt getauscht. |
| Linux-`.deb` | Nein. Installier das nächste `.deb` aus dem [Download-Bereich](/de/download/). |

Klick auf die Versionsnummer in der Titelleiste, um zu lesen, was sich geändert hat, oder sieh ins [Changelog](doc:changelog/).

MangoConfig braucht kein eigenes Update: Der Launcher liefert die passenden Jars mit und legt beim Klick auf Spielen das richtige in jedes Profil.
