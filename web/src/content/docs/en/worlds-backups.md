---
title: Worlds, screenshots and backups
description: See worlds and screenshots, back them up, restore safely.
---
## Worlds and screenshots

A profile's **Worlds & Screenshots** tab shows each world (mode, hardcore, size, last played, version) and every screenshot (<kbd>F2</kbd> in game). Copy, show in folder or delete screenshots.

![ZirtoCraft's Worlds & Screenshots tab](shot:instance-worlds)

- **Back up** zips a world into the profile's backups.
- **Delete** offers **Back up first**, and is blocked while the game runs.

## Backups

The **Backups** tab lists world backups and snapshots, stored in the data folder under `backups/<profile id>/`. Each shows why it was made: Manual, Before update, Before delete or Automatic.

- A **snapshot** saves mods, config, resource packs, shader packs and the mod list, not worlds.
- **Restoring a world** never overwrites: it comes back under a new name or as a copy.
- **Restoring a snapshot** replaces those folders after taking a safety snapshot.

![The Backups tab with Create snapshot](shot:instance-backups)

In **Settings, Backups**:

- **Snapshot before changes** (off by default): snapshot before updates and deletes.
- **Automatic backups to keep**: 1 to 50, default 5. Manual backups are never removed.
