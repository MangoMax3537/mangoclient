---
title: Mods and other content
description: Install from Modrinth, update, toggle mods, use your own jars.
---
**Discover** searches Modrinth for mods, modpacks, resource packs, shaders and data packs. Filter by loader and version; sort by relevance, downloads or date. Each result says if it runs on client, server or both.

![Discover with Install buttons](shot:discover)

Open a result for its **Description** and **Versions**. Click an author to see all their projects.

![Fabric API in Discover](shot:discover-project)

## Installing

1. Choose **Install** and pick a profile. Profiles that can't take it are dimmed with the reason (wrong loader or version, no compatible file, unsupported type).
2. Check the plan of needed mods: required ones are locked on, optional ones off unless you tick them, installed ones show their version. Conflicts show as a warning.
3. Confirm. Nothing downloads before that.

## The profile's content

Tabs: **Mods**, **Shaders**, **Resource packs**, **Data packs**. The mods table shows project, version, side and actions. Select several to update, enable, disable or delete at once.

![ZirtoCraft's Mods tab: 42 mods, one update](shot:instance-mods)

- **Enable/disable** adds or removes `.disabled` on the file. Mods others depend on switch together, after a warning.
- **Update all** lists every update first; untick to skip. Unused dependencies stay.
- Updates are checked quietly on every start.

## Your own jars

Jars you copy into the profile's `mods` folder show a **Local file** tag after **Reload**. You can toggle and delete them, but they never update. **Open folder** opens the folder.

## Shaders

Shader packs go in the **Shaders** tab and need a shader mod like Iris in the same profile (get it from Discover).

![ZirtoCraft's Shaders tab](shot:instance-shaders)
