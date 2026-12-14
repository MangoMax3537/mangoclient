---
title: First launch
description: What happens the first time you open MangoClient and the first time you play.
---
## The welcome steps

The first start walks you through four short steps:

1. **Welcome.**
2. **Language**: English or Deutsch. You can switch later in Settings.
3. **Account**: sign in with Microsoft, or type a name for an offline account. See [Sign in](doc:sign-in/).
4. **Done**: on Linux with the AppImage you can tick **Show in your applications** here.

**Open launcher** finishes the setup and starts a short tour. It points at New instance, Home, Library, Discover, Servers, Cosmetics, your account and Settings, and ends with **Create my first instance**.

## Your first profile

Choose **New instance** (the plus in the side bar). On one page you set:

- the **icon**: upload one, roll a random block from your own game files, or customise it with a colour,
- the **name**,
- the **loader**: Vanilla, Fabric, Quilt, Forge or NeoForge,
- the **game version** and the **loader version**.

New Fabric profiles come with Fabric API. Fabric and Quilt profiles also get MangoConfig, if it exists for that Minecraft version. See [Profiles](doc:profiles/).

![New instance: icon, name, loader, game version and loader version on one page](shot:new-instance "New instance, with the real loader logos.")

## The first Play

The first launch of a version downloads what Minecraft needs. The progress shows each step: preparing, Java, loader, downloading, account, launching.

- **Java**: if the right Java is missing, MangoClient downloads Eclipse Temurin for that Minecraft version. You can also install it ahead of time from the profile's settings.
- **In-game menu**: the first launch of a profile with MangoConfig waits for the in-game menu's Chromium (about 120 MB, downloaded once, checked by SHA-512). The step is shown as **In-game menu (Chromium)**. If the download fails, the game starts anyway and the next launch tries again.

Next: [Sign in](doc:sign-in/).
