---
title: Settings
description: Every launcher setting and what it does.
---
Open **Settings** at the bottom of the side bar. The search at the top finds any setting, also by words like "ram" or "backup". **On this page** on the right jumps to a section.

![Settings: Appearance, Launcher, Accounts and Game](shot:settings)

## Appearance

- **Change the Home background**: with the automatic background, Home fades to a new wallpaper, panorama or the MangoClient surface every 30 seconds. Off when your system prefers reduced motion.

## Launcher

- **Language**: English or Deutsch.
- **Keep launcher open while playing** (on by default). When off, the launcher gets out of the way while the game runs.
- **Show in your applications** (Linux AppImage only): adds MangoClient with its icon to the application menu, and moves along when the AppImage updates.
- **Send anonymous usage ping** (on by default): a random install id, the version and your platform, once a minute. Nothing else. See [Privacy](doc:privacy/).

## Accounts

- **Manage accounts** opens the accounts panel.

## Game

- **Default for new instances**: the memory new profiles start with. See [Profiles, Memory](doc:profiles/#memory).
- **Java arguments**: added to every launch. A profile's own arguments come after these.
- **Launcher menu in the game**: lets MangoConfig show the launcher's menu in game. Downloads Chromium once (about 120 MB).
- **Start in fullscreen** and **Window size** (1280 × 720 by default).

## Backups

- **Snapshot before changes** and **Automatic backups to keep**. See [Backups](doc:worlds-backups/#backups).

## Keyboard shortcuts

The list of shortcuts, with **Show as overlay**. Press <kbd>?</kbd> anywhere in the launcher to see it.

## Storage

How much each part of the data folder uses, with **Clear** where it is safe: game versions, libraries, assets, Java runtimes, natives, cache and logs. Instances cannot be cleared here (delete a profile instead). Clearing is not possible while a game runs; anything cleared is downloaded again when needed.

![Storage: usage per category with Clear buttons](shot:settings-storage)

## Updates

**Check for updates** looks for a new version now. See [Updates](doc:updates/).

The bottom of the page shows the version and the path of your data folder.
