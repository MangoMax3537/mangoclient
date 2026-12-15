---
title: First launch
description: Your first start of MangoClient and your first game.
---
## The welcome steps

1. **Welcome.**
2. **Language**: English or Deutsch (changeable in Settings).
3. **Account**: Microsoft or an offline name. See [Sign in](doc:sign-in/).
4. **Done**: with the Linux AppImage, tick **Show in your applications** here.

**Open launcher** starts a short tour of the side bar that ends with **Create my first instance**.

## Your first profile

Choose **New instance** (the plus in the side bar) and set:

- **Icon**: upload one, roll a random block from your game files, or pick a colour.
- **Name**.
- **Loader**: Vanilla, Fabric, Quilt, Forge or NeoForge.
- **Game version** and **loader version**.

Fabric profiles get Fabric API; Fabric and Quilt get MangoConfig where it exists for that version. More in [Profiles](doc:profiles/).

![New instance: icon, name, loader and versions on one page](shot:new-instance "New instance, with the real loader logos.")

## The first Play

The first launch of a version downloads what it needs and shows each step: preparing, Java, loader, downloading, account, launching.

- **Java**: if missing, MangoClient downloads Eclipse Temurin for that version. You can also install it early in the profile's settings.
- **In-game menu (Chromium)**: profiles with MangoConfig download it once (about 120 MB, SHA-512 checked). If it fails, the game starts anyway and retries next time.

Next: [Sign in](doc:sign-in/).
