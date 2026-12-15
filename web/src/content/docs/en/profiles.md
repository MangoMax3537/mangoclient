---
title: Profiles
description: One profile per setup: version, loader, memory, Java, window, look.
---
A profile (or instance) is one Minecraft setup with its own version, loader, mods, packs, worlds, settings and play time. Profiles never share mods.

![The ZirtoCraft profile: Play, tabs, play time and the last log](shot:instance "A profile's Overview.")

## Loaders

Pick one when creating the profile, or later in **Settings, Game version and loader**:

- **Vanilla**: plain Minecraft.
- **Fabric** and **Quilt**: light mod loaders. Fabric gets Fabric API; both get MangoConfig where a build exists.
- **Forge** and **NeoForge**.

## Library

**Library** shows all profiles as cards or a list. Search by name, group or tag; filter by tag; sort by last played, name or play time. Groups hold up to 48 characters; a profile takes up to 12 tags of up to 24.

Right-click a profile for: Play or Stop, Open, Rename (<kbd>F2</kbd>), Change icon, Change background, Group and tags, Duplicate, Open folder, Export as .mrpack, Delete, **What happened?** (after a crash), Export diagnostics.

![Library with five profiles](shot:library)

## Memory

Each profile has its own value. New ones start with **Default for new instances** from Settings:

| Your RAM | Default |
| --- | --- |
| under 6 GB | half, at most 2 GB |
| 6 to 12 GB | 3 GB |
| 12 to 24 GB | 4 GB |
| 24 to 48 GB | 5 GB |
| over 48 GB | 6 GB |

The slider goes from 1 GB to your RAM minus 2 GB (half your RAM under 6 GB) in 256 MB steps and warns above 75%. Modpacks can show a recommended value.

## Java

In the profile's **Settings, Java**:

- **Automatic** (default): your set path, a runtime MangoClient installed, a system one, or Temurin downloaded on first launch.
- A detected runtime from the list.
- **Custom path...** to your own `java`.

If the needed Java is missing, the page offers **Install Java**. A profile's **Java arguments** come after the ones from Settings.

## Game window

- **Default**: the size from Settings (1280 × 720 unless changed).
- **Custom size**: width and height, or a preset (854 × 480, 1280 × 720, 1600 × 900, 1920 × 1080).
- **Fullscreen**. (Minecraft can't start maximised.)

## Icon and background

- **Icon**: a block from your game files, a picture (PNG, JPG, WebP or GIF, max 10 MB) or the modpack logo.
- **Background** behind the profile on Home: **Auto** (launcher wallpapers, new one every 30 s), one **Wallpaper**, the version's **Minecraft panorama**, **Your image** (fitted to 1920 × 1080) or **None**. Adjust with Dim and Blur.

## MangoConfig per profile

Set the **MangoConfig** row to Default, On or Off. Unsupported profiles show **Off (not supported)**. See [MangoConfig](doc:mangoconfig/).

![A profile's settings: name, group, tags, icon and background](shot:instance-settings)
