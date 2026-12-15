---
title: Install
description: Download the right build for your computer and get past the first-start warnings.
---
MangoClient {{version}} is free and needs no account to install. Every build is on the [download section](/en/download/) and on GitHub releases.

| System | Build | Requirements |
| --- | --- | --- |
| Windows | `.exe` installer | Windows 10 or 11, 64-bit |
| macOS | `.dmg`, one for Apple Silicon and one for Intel | macOS 11 or later |
| Linux | AppImage or `.deb` | x86_64, glibc 2.35 or later (Ubuntu 22.04 and newer) |

## Windows

1. Download `MangoClient_{{version}}_x64-setup.exe` and run it.
2. The installer is not signed with a certificate yet. If SmartScreen says it protected your PC, choose **More info**, then **Run anyway**.
3. MangoClient starts after the installation and appears in the Start menu.

## macOS

1. Download the `.dmg` for your Mac: `aarch64` for Apple Silicon (M1 and later), `x64` for Intel.
2. Open it and drag MangoClient into **Applications**. Start it from there, not from the disk image: from the disk image it cannot update itself.
3. The app is not signed by Apple, so Gatekeeper blocks the first start. Open **System Settings**, **Privacy & Security** and choose **Open Anyway**. Or run this once in Terminal:

```sh
xattr -cr /Applications/MangoClient.app
```

> [!NOTE]
> Builds up to 2.0.2 were reported as "damaged". The same command fixes them.

## Linux

The **AppImage** runs on most distributions and updates itself. Make it executable and start it:

```sh
chmod +x MangoClient_{{version}}_amd64.AppImage
./MangoClient_{{version}}_amd64.AppImage
```

The first start offers **Show in your applications**, which adds MangoClient with its icon to your application menu. You can change that later in Settings.

The **.deb** package installs MangoClient system-wide on Debian, Ubuntu and their relatives. It does not update itself; install the next `.deb` when a new version is out.

```sh
sudo apt install ./MangoClient_{{version}}_amd64.deb
```

> [!WARNING]
> If the AppImage does not start and the terminal mentions FUSE, see [Linux AppImage needs FUSE](doc:troubleshooting/#linux-appimage-needs-fuse).

## Check the download

Each release lists `SHA256SUMS.txt`. To compare on Linux or macOS:

```sh
sha256sum MangoClient_{{version}}_amd64.AppImage
```

Next: [First launch](doc:first-launch/).
