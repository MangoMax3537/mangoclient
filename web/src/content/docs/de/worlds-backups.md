---
title: Welten, Screenshots und Backups
description: Welten und Screenshots ansehen, sichern, sicher wiederherstellen.
---
## Welten und Screenshots

Der Tab **Welten & Screenshots** zeigt jede Welt (Modus, Hardcore, Größe, zuletzt gespielt, Version) und jeden Screenshot (<kbd>F2</kbd> im Spiel). Screenshots kannst du kopieren, im Ordner zeigen oder löschen.

![Der Tab Welten & Screenshots von ZirtoCraft](shot:instance-worlds)

- **Sichern** packt eine Welt als Zip in die Backups des Profils.
- **Löschen** bietet **Vorher sichern** an und geht nicht, solange das Spiel läuft.

## Backups

Der Tab **Backups** listet Welt-Backups und Snapshots. Sie liegen im Datenordner unter `backups/<profile id>/`. Bei jedem steht der Grund: Manuell, Vor Update, Vor dem Löschen oder Automatisch.

- Ein **Snapshot** sichert Mods, Configs, Ressourcenpakete, Shaderpacks und die Mod-Liste, aber keine Welten.
- **Eine Welt wiederherstellen** überschreibt nie etwas: Sie kommt unter neuem Namen oder als Kopie zurück.
- **Einen Snapshot wiederherstellen** ersetzt diese Ordner, nach einem Sicherheits-Snapshot.

![Der Tab Backups mit Snapshot erstellen](shot:instance-backups)

In **Einstellungen, Backups**:

- **Snapshot vor Änderungen** (standardmäßig aus): Snapshot vor Updates und Löschen.
- **Automatische Backups behalten**: 1 bis 50, Standard 5. Manuelle Backups werden nie gelöscht.
