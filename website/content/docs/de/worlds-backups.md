---
title: Welten, Screenshots und Backups
description: Welten und Screenshots ansehen, sichern und sicher wiederherstellen.
---
## Welten und Screenshots

Der Tab **Welten & Screenshots** eines Profils zeigt jede Welt mit Spielmodus, Hardcore, Größe, zuletzt gespielt und Version, dazu jeden Screenshot. Drück im Spiel <kbd>F2</kbd>, um einen aufzunehmen. Screenshots lassen sich kopieren, im Ordner zeigen oder löschen.

![Der Tab Welten & Screenshots von ZirtoCraft](shot:instance-worlds)

- **Sichern** packt eine Welt als Zip in die Backups des Profils.
- **Löschen** bietet **Vorher sichern** an. Solange das Spiel läuft, ist Löschen gesperrt.

## Backups

Der Tab **Backups** listet Welt-Backups und Snapshots. Backups liegen außerhalb des Profils, im Datenordner unter `backups/<profile id>/`.

- Ein **Snapshot** sichert Mods, Konfiguration, Ressourcenpakete, Shaderpakete und die Mod-Liste. Welten sind nicht enthalten.
- **Eine Welt wiederherstellen** überschreibt nie eine vorhandene: Sie kommt unter neuem Namen zurück oder als neue Kopie.
- **Einen Snapshot wiederherstellen** ersetzt diese Ordner und legt vorher einen Sicherheits-Snapshot an.

Bei jedem Backup steht, warum es angelegt wurde: Manuell, Vor Update, Vor dem Löschen oder Automatisch.

![Der Tab Backups mit Snapshot erstellen](shot:instance-backups)

In **Einstellungen, Backups**: **Snapshot vor Änderungen** (standardmäßig aus) legt vor Updates und Löschvorgängen einen Snapshot an; **Automatische Backups behalten** geht von 1 bis 50, Standard ist 5. Manuelle Backups werden nie entfernt.
