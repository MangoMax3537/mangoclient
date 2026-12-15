---
title: Troubleshooting
description: Common problems and how to fix them.
---
## "MangoConfig failed to load"

The in-game menu shows this with one of these reasons:

| Reason | Fix |
| --- | --- |
| Chromium is not installed yet | Start the game from the MangoClient launcher; the first launch downloads it (**In-game menu (Chromium)**). Check that **Settings, Game, Launcher menu in the game** is on. |
| Not available on this Minecraft version yet | The menu exists for {{webMenu}} only. Other versions have title screen, HUD and modules. |
| The menu files are missing from the mod | The profile has a jar the launcher didn't ship. Remove other MangoConfig jars from the mods folder and press Play. |
| Chromium did not start | Restart the game. If it keeps happening, **Upload to mclo.gs** and send the link on Discord. |

Since 2.4.2 the first start waits for the Chromium download.

## The game does not start

1. Open the profile's **Logs** tab and choose **Analyze**, or right-click the profile and choose **What happened?**. It names likely causes: wrong Java, too little memory, a mod for another version, a missing dependency.
2. Mods for another version or loader are marked in Discover and the Mods tab. Disable or update them.
3. Too little memory: raise it in the profile's settings, see [Profiles, Memory](doc:profiles/#memory).
4. Wrong Java: set Java to **Automatic** in the profile's settings.
5. Still stuck: **Upload to mclo.gs** and share the link on Discord or in a GitHub issue.

## Microsoft login errors

See [Sign in](doc:sign-in/#sign-in-errors). Login gone after every restart? Your system has no usable keystore; see the note there.

## macOS says the app is "damaged" or cannot be opened

The app is not signed by Apple. Move it to Applications, then choose **System Settings, Privacy & Security, Open Anyway**. Or run once:

```sh
xattr -cr /Applications/MangoClient.app
```

## Windows SmartScreen blocks the installer

The installer is not signed yet. Choose **More info**, then **Run anyway**.

## Linux AppImage needs FUSE

If the AppImage won't start and the terminal mentions `libfuse.so.2` or FUSE, install FUSE 2:

```sh
# Ubuntu 22.04, Debian 12
sudo apt install libfuse2
# Ubuntu 24.04 and newer
sudo apt install libfuse2t64
```

Or run it without FUSE:

```sh
./MangoClient_{{version}}_amd64.AppImage --appimage-extract-and-run
```

Also check:

- The file is executable (`chmod +x`).
- Your system has glibc 2.35 or later. Older systems such as Ubuntu 20.04 are not supported.

The `.deb` package needs no FUSE.

## Where are the logs?

| Log | Where |
| --- | --- |
| Game logs | `instances/<id>/logs/` in the [data folder](doc:data-folder/), and the profile's **Logs** tab |
| Crash reports | `instances/<id>/crash-reports/` |
| Launcher log of a profile | `logs/` in the data folder, one file per profile |

**Export diagnostics** (right-click a profile) zips them all, with your user name, paths and tokens removed.
