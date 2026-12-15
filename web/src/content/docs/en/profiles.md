---
title: Profiles
description: One profile per setup: version, loader, memory, Java, window and look.
---
A profile (also called an instance) is one Minecraft setup: its own game version, loader, mods, resource packs, shaders, worlds, settings and play time. Profiles never share mods, so a PvP setup and a modpack can sit side by side.

![The ZirtoCraft profile: header with Play, tabs, play time and the last log](shot:instance "A profile's Overview: play time, created, last played and the last log.")

## Loaders

Pick the loader when you create the profile, or change it later under **Settings, Game version and loader**:

- **Vanilla**: Minecraft as Mojang ships it.
- **Fabric** and **Quilt**: light mod loaders. New Fabric profiles get Fabric API. MangoConfig is added to Fabric and Quilt profiles when a build exists for that version.
- **Forge** and **NeoForge**.

## Library

**Library** lists every profile as cards or as a list. Search by name, group or tag, filter by tag, and sort by last played, name or play time. Right-click a profile for everything you can do with it: Play or Stop, Open, Rename (<kbd>F2</kbd>), Change icon, Change background, Group and tags, Duplicate, Open folder, Export as .mrpack, Delete, **What happened?** after a crash, and Export diagnostics.

![Library with the profiles MangoConfig Test, ZirtoCraft, MangoConfig Test 26, Vincent and Fabric 26.4](shot:library)

Groups hold up to 48 characters; a profile can have up to 12 tags of up to 24 characters.

## Memory

Each profile has its own memory value. New profiles start with **Default for new instances** from Settings, which depends on your computer:

| Your computer | Default |
| --- | --- |
| under 6 GB | half your RAM, at most 2 GB |
| 6 to 12 GB | 3 GB |
| 12 to 24 GB | 4 GB |
| 24 to 48 GB | 5 GB |
| more than 48 GB | 6 GB |

The slider moves in steps of 256 MB, from 1 GB up to your RAM minus 2 GB (half your RAM on computers under 6 GB). It warns above 75% of your memory. Modpacks can recommend a value; the launcher shows it.

## Java

Under the profile's **Settings, Java** choose:

- **Automatic** (default): a path you set, a runtime MangoClient installed, one on your system, or else Temurin is downloaded on the first launch.
- a detected runtime from the list,
- **Custom path...** to your own `java` binary.

If the needed Java is not installed yet, the page says so and offers **Install Java** now.

**Java arguments** of a profile are appended after the launcher-wide arguments from Settings.

## Game window

**Default** uses the launcher-wide size from Settings (1280 × 720 unless you change it). **Custom size** takes a width and height, with presets 854 × 480, 1280 × 720, 1600 × 900 and 1920 × 1080. **Fullscreen** starts in fullscreen. Minecraft has no option to start maximised.

## Icon and background

- **Icon**: a block from your own game files, an uploaded picture (PNG, JPG, WebP or GIF up to 10 MB), or the modpack's logo.
- **Background** (the picture behind the profile on Home): **Auto** (the launcher's wallpapers, changing every 30 seconds), one **Wallpaper**, the **Minecraft panorama** of that version, **Your image** (fitted into 1920 × 1080) or **None**. Dim and Blur adjust it.

## MangoConfig per profile

The **MangoConfig** row in the profile's settings is Default, On or Off. Profiles where MangoConfig cannot run show **Off (not supported)**. See [MangoConfig](doc:mangoconfig/).

![A profile's settings: General with name, group, tags, icon and background](shot:instance-settings)
