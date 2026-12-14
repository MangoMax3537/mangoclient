---
title: Worlds, screenshots and backups
description: See your worlds and screenshots, back them up, restore safely.
---
## Worlds and screenshots

The **Worlds & Screenshots** tab of a profile shows each world with game mode, hardcore, size, last played and version, and every screenshot. Press <kbd>F2</kbd> in game to take one. Screenshots can be copied, shown in their folder or deleted.

![ZirtoCraft's Worlds & Screenshots tab](shot:instance-worlds)

- **Back up** zips a world into the profile's backups.
- **Delete** offers **Back up first**. Deleting is blocked while the game runs.

## Backups

The **Backups** tab lists world backups and snapshots. Backups live outside the profile, in the data folder under `backups/<profile id>/`.

- A **snapshot** saves mods, config, resource packs, shader packs and the mod list. It does not include worlds.
- **Restoring a world** never overwrites an existing one: it comes back under a new name, or as a new copy.
- **Restoring a snapshot** replaces those folders, and takes a safety snapshot first.

Each backup says why it was made: Manual, Before update, Before delete or Automatic.

![The Backups tab with Create snapshot](shot:instance-backups)

In **Settings, Backups**: **Snapshot before changes** (off by default) takes a snapshot before updates and deletes; **Automatic backups to keep** is 1 to 50, default 5. Manual backups are never removed.
