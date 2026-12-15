---
title: Modpacks
description: Install, import and export modpacks.
---
## From Modrinth

In **Discover, Modpacks**, choose **Install**. A modpack becomes a new profile with its own name, icon and recommended memory. The files are checked against the hashes in the pack.

## Import a file

**Library, Import** (or drag the file onto the window) takes:

- a Modrinth `.mrpack`,
- a Prism Launcher or MultiMC `.zip`,
- instances installed with the CurseForge app (their files are copied; nothing is downloaded).

Files up to 2 GB. A CurseForge pack `.zip` is refused with an explanation, because its files have to come from CurseForge. Only `.mrpack` and `.zip` can be dropped; dropping single mod jars is not supported (copy them into the mods folder and choose **Reload**).

## Export

Right-click a profile and choose **Export as .mrpack**. Files that come from Modrinth are listed as downloads; other local files are packed in. Config files are optional. Server lists, worlds, screenshots, logs and account data are never included.
