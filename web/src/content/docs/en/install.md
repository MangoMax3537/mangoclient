---
title: Install
description: Get the right build and past the first-start warnings.
---
MangoClient {{version}} is free and needs no account to install. Get it from the [download section](/en/download/) or GitHub releases.

| System | Build | Needs |
| --- | --- | --- |
| Windows | `.exe` installer | Windows 10 or 11, 64-bit |
| macOS | `.dmg` (Apple Silicon or Intel) | macOS 11 or later |
| Linux | AppImage or `.deb` | x86_64, glibc 2.35+ (Ubuntu 22.04+) |

## Windows

1. Run `MangoClient_{{version}}_x64-setup.exe`.
2. The installer is not signed yet. If SmartScreen blocks it, choose **More info**, then **Run anyway**.
3. MangoClient starts and shows up in the Start menu.

## macOS

1. Get the `.dmg` for your Mac: `aarch64` for Apple Silicon (M1 and later), `x64` for Intel.
2. Drag MangoClient into **Applications** and start it from there. From the disk image it cannot update itself.
3. The app is not signed by Apple, so Gatekeeper blocks the first start. Choose **Open Anyway** in **System Settings**, **Privacy & Security**, or run once in Terminal:

```sh
xattr -cr /Applications/MangoClient.app
```

> [!NOTE]
> Builds up to 2.0.2 showed as "damaged". The same command fixes them.

## Linux

The **AppImage** runs on most distributions and updates itself:

```sh
chmod +x MangoClient_{{version}}_amd64.AppImage
./MangoClient_{{version}}_amd64.AppImage
```

On first start, **Show in your applications** adds it to your app menu (changeable in Settings).

The **.deb** installs system-wide on Debian, Ubuntu and relatives. It does not update itself; install each new `.deb`.

```sh
sudo apt install ./MangoClient_{{version}}_amd64.deb
```

> [!WARNING]
> AppImage won't start and the terminal mentions FUSE? See [Linux AppImage needs FUSE](doc:troubleshooting/#linux-appimage-needs-fuse).

## Check the download

Compare against `SHA256SUMS.txt` from the release (Linux or macOS):

```sh
sha256sum MangoClient_{{version}}_amd64.AppImage
```

Next: [First launch](doc:first-launch/).
