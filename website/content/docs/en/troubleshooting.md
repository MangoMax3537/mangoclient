---
title: Troubleshooting
description: The common problems and how to fix them.
---
## "MangoConfig failed to load"

The in-game menu shows this instead of opening, with one of these reasons:

| Reason | Fix |
| --- | --- |
| Chromium is not installed yet | Start the game from the MangoClient launcher. The first launch downloads it (shown as **In-game menu (Chromium)**). Check that **Settings, Game, Launcher menu in the game** is on. |
| Not available on this Minecraft version yet | The launcher-style menu exists for {{webMenu}}. Other versions have the title screen, HUD and modules, but no menu yet. |
| The menu files are missing from the mod | The jar in the profile is not the one the launcher ships. Remove other MangoConfig jars from the mods folder and press Play again. |
| Chromium did not start | Restart the game. If it keeps happening, upload the game log with **Upload to mclo.gs** and send the link on Discord. |

Since 2.4.2 the first start waits for the Chromium download instead of starting without it.

## The game does not start

1. Open the profile's **Logs** tab and choose **Analyze**, or right-click the profile and choose **What happened?**. It names likely causes such as a wrong Java version, too little memory, a mod for another Minecraft version or a missing dependency.
2. Mods for another version or loader: Discover and the Mods tab mark them; disable or update them.
3. Not enough memory: raise it in the profile's settings. See [Profiles, Memory](doc:profiles/#memory).
4. Wrong Java: set Java back to **Automatic** in the profile's settings.
5. Still stuck: **Upload to mclo.gs** and share the link on Discord or in a GitHub issue.

## Microsoft login errors

See the table in [Sign in](doc:sign-in/#sign-in-errors). If the login is gone after each restart, your system has no usable keystore: see the note there.

## macOS says the app is "damaged" or cannot be opened

The app is not signed by Apple. Move it to Applications, then open **System Settings, Privacy & Security, Open Anyway**, or run once:

```sh
xattr -cr /Applications/MangoClient.app
```

## Windows SmartScreen blocks the installer

The installer is not signed with a certificate yet. Choose **More info**, then **Run anyway**.

## Linux AppImage needs FUSE

AppImages are mounted with FUSE. If the AppImage does not start and the terminal mentions `libfuse.so.2` or FUSE, install FUSE 2:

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

Also check that the file is executable (`chmod +x`) and that your system has glibc 2.35 or later; older systems such as Ubuntu 20.04 are not supported. The `.deb` package needs no FUSE.

## Where are the logs?

| Log | Where |
| --- | --- |
| Game logs | `instances/<id>/logs/` in the [data folder](doc:data-folder/), and in the profile's **Logs** tab |
| Crash reports | `instances/<id>/crash-reports/` |
| Launcher log of a profile | `logs/` in the data folder, one file per profile |

**Export diagnostics** (right-click a profile) collects them in one zip with your user name, paths and tokens removed.
