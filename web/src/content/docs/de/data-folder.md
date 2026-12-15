---
title: Wo deine Daten liegen
description: Der Datenordner auf jedem System und was darin liegt.
---
| System | Datenordner |
| --- | --- |
| Windows | `%APPDATA%\.mangoclient` |
| macOS | `~/Library/Application Support/mangoclient` |
| Linux | `~/.mangoclient` |

- Den Pfad siehst du auch unten in den **Einstellungen**.
- Für einen anderen Ordner setzt du die Umgebungsvariable `MANGOCLIENT_HOME`.
- Den Ordner eines Profils öffnest du per Rechtsklick auf das Profil und **Ordner öffnen**.

## Was darin liegt

| Pfad | Inhalt |
| --- | --- |
| `instances/<id>/` | Ein Ordner pro Profil: Mods, Configs, Welten, Screenshots, Logs, Resource Packs und Shader |
| `backups/<id>/` | Welt-Backups und Snapshots des Profils |
| `accounts.json` | Accounts und Profile; Microsoft-Tokens verschlüsselt, siehe [Datenschutz](doc:privacy/) |
| `config.json` | Launcher-Einstellungen |
| `stats.json` | Spielzeit und Sessions |
| `versions/`, `libraries/`, `assets/`, `natives/` | Die Dateien von Minecraft selbst, für alle Profile gemeinsam |
| `runtimes/` | Heruntergeladene Java-Runtimes |
| `chromium/` | Chromium für das Spielmenü von MangoConfig |
| `logs/` | Launcher-Logs, eins pro Profil |
| `cache/`, `covers/`, `updates/` | Laufende Downloads, Profilbilder, vorbereitete Updates |

> [!WARNING]
> Kopierst du `accounts.json` auf einen anderen PC, nimmst du deinen Microsoft-Login nicht mit. Der Schlüssel bleibt im Keystore dieses PCs, also meld dich dort neu an.
