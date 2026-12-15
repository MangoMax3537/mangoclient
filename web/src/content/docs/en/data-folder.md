---
title: Where your data lives
description: The data folder on each system and what is in it.
---
| System | Data folder |
| --- | --- |
| Windows | `%APPDATA%\.mangoclient` |
| macOS | `~/Library/Application Support/mangoclient` |
| Linux | `~/.mangoclient` |

- The path is also shown at the bottom of **Settings**.
- To use another folder, set the environment variable `MANGOCLIENT_HOME`.
- To open a profile's folder, right-click the profile and choose **Open folder**.

## What is inside

| Path | What |
| --- | --- |
| `instances/<id>/` | One folder per profile: mods, config, saves, screenshots, logs, resource and shader packs |
| `backups/<id>/` | World backups and snapshots of that profile |
| `accounts.json` | Accounts and profiles; Microsoft tokens encrypted, see [Privacy](doc:privacy/) |
| `config.json` | Launcher settings |
| `stats.json` | Play time and sessions |
| `versions/`, `libraries/`, `assets/`, `natives/` | Minecraft's own files, shared by all profiles |
| `runtimes/` | Downloaded Java runtimes |
| `chromium/` | Chromium for MangoConfig's in-game menu |
| `logs/` | Launcher logs, one per profile |
| `cache/`, `covers/`, `updates/` | Downloads in progress, profile pictures, staged updates |

> [!WARNING]
> Copying `accounts.json` to another computer does not move your Microsoft login. The key stays in this computer's keystore, so sign in again there.
