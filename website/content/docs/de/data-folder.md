---
title: Wo deine Daten liegen
description: Der Datenordner auf jedem System und was darin liegt.
---
| System | Datenordner |
| --- | --- |
| Windows | `%APPDATA%\.mangoclient` |
| macOS | `~/Library/Application Support/mangoclient` |
| Linux | `~/.mangoclient` |

Der Pfad steht auch unten in den **Einstellungen**. Mit der Umgebungsvariable `MANGOCLIENT_HOME` nutzt der Launcher einen anderen Ordner.

## Was darin liegt

| Pfad | Inhalt |
| --- | --- |
| `instances/<id>/` | Ein Ordner pro Profil: Mods, Konfiguration, Spielstände, Screenshots, Logs, Ressourcenpakete, Shaderpakete |
| `backups/<id>/` | Welt-Backups und Snapshots dieses Profils |
| `accounts.json` | Konten und Profile. Microsoft-Tokens sind verschlüsselt, siehe [Datenschutz](doc:privacy/) |
| `config.json` | Einstellungen des Launchers |
| `stats.json` | Spielzeit und Sitzungen |
| `versions/`, `libraries/`, `assets/`, `natives/` | Die Dateien von Minecraft selbst, von allen Profilen gemeinsam genutzt |
| `runtimes/` | Java-Laufzeiten, die der Launcher heruntergeladen hat |
| `chromium/` | Chromium für das Spielmenü von MangoConfig |
| `logs/` | Launcher-Logs, eins pro Profil |
| `cache/`, `covers/`, `updates/` | Laufende Downloads, Profilbilder, vorbereitete Updates |

> [!WARNING]
> Kopierst du `accounts.json` auf einen anderen Computer, kopierst du damit nicht deine Microsoft-Anmeldung: Ihr Schlüssel bleibt im Schlüsselbund dieses Computers. Melde dich dort neu an.

Um den Ordner eines Profils zu öffnen, mach einen Rechtsklick darauf und wähle **Ordner öffnen**.
