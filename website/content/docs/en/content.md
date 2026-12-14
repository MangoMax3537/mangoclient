---
title: Mods and other content
description: Find and install from Modrinth, update, turn mods on and off, and use your own jars.
---
**Discover** searches Modrinth for mods, modpacks, resource packs, shaders and data packs. Filter by loader and game version, sort by relevance, downloads or date. Every result says whether it is needed on the client, the server or both.

![Discover: Fabric API, Sodium, Iris Shaders and more with Install buttons](shot:discover)

Click a result to open it: **Description** shows the full page, **Versions** lists every file. Click an author to see their profile and all their projects.

![A project in Discover: Fabric API with its description and versions](shot:discover-project)

## Installing

1. Choose **Install**. The instance picker lists your profiles. Profiles that cannot take the item stay visible but dimmed, with the reason: wrong loader, wrong game version, no compatible version, or a content type the profile does not support.
2. If the item needs other mods, a plan lists them. Required dependencies are ticked and locked; optional ones are not installed unless you tick them; ones you already have show their version. Conflicts appear as a warning.
3. Confirm. Nothing is downloaded before that.

## The profile's content

Each profile has the tabs **Mods**, **Shaders**, **Resource packs** and **Data packs**. Mods are a table: project, version, client or server side, and actions. Select several to update, enable, disable or delete them together.

![ZirtoCraft's Mods tab: 42 mods with versions and switches, one update available](shot:instance-mods)

- **Enable and disable** renames the file with or without `.disabled`. A mod that others need is switched together with them, and the launcher says so first.
- **Update all** shows every update first. Nothing changes until you confirm; untick an update to skip it. Dependencies no longer needed stay installed.
- The launcher checks for mod updates quietly on every start.

## Your own jars

Jars you copy into the profile's `mods` folder yourself appear with a **Local file** tag after **Reload**. You can enable, disable and delete them; they are not updated, since the launcher does not know where they came from. **Open folder** opens the right folder.

## Shaders

Shader packs go to the **Shaders** tab. They need a shader mod such as Iris to run; install it from Discover into the same profile.

![ZirtoCraft's Shaders tab: Bliss, BSL, Complementary Unbound and Photon](shot:instance-shaders)
