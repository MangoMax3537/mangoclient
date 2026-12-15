---
title: Privacy and security
description: What MangoClient stores, what it sends, and where it connects.
---
MangoClient is free, shows no ads, bundles no other software and sells no data. You need no account to install it.

## Your Microsoft login

- Only the Microsoft **refresh token** is saved. Access tokens stay in memory and are never written to disk or logs.
- The refresh token is encrypted with **XChaCha20-Poly1305**. The key is 256 random bits made on your device the first time, kept only in the OS keystore (Windows Credential Manager, macOS Keychain, Secret Service on Linux) and never written to a file.
- A copied `accounts.json` therefore cannot be read on another computer or by another user.
- If no keystore is available or it is locked, nothing is saved: the login lasts until you close the launcher.

> [!NOTE]
> Honest limit: malware that runs as you, in your session, can often ask the keystore the same way the launcher does. The encryption protects against copied files, other users on the computer and old disks.

## The usage ping

Once a minute the launcher sends `POST /v1/launcher` with exactly three fields:

```json
{ "id": "<random install id>", "version": "{{version}}", "os": "<platform>" }
```

The id is random and made at install time; it is not linked to your account. Turn the ping off in **Settings, Send anonymous usage ping**; it stops at once, no restart needed.

MangoConfig, while you play, tells the MangoClient service your player UUID and name, the Minecraft and MangoConfig versions and the server you are on. That is how other MangoClient players see your badge and cosmetics.

## Where the launcher connects

| For | Hosts |
| --- | --- |
| Minecraft files and your profile | Mojang: launchermeta.mojang.com, resources.download.minecraft.net, libraries.minecraft.net, sessionserver.mojang.com, api.minecraftservices.com, textures.minecraft.net |
| Sign-in | Microsoft and Xbox: login.live.com and the Xbox Live services |
| Loaders | meta.fabricmc.net, meta.quiltmc.org, maven.neoforged.net, maven.minecraftforge.net |
| Java | api.adoptium.net |
| Mods and logs | api.modrinth.com and its file host, api.mclo.gs (only when you upload) |
| Updates and Chromium | github.com release downloads |
| Usage ping and cosmetics | the MangoClient service |

MangoConfig's music features also use lrclib.net and, if you connect it, Spotify. Discord fetches the pictures for your Discord status itself.

## Downloads you get

Every file the launcher downloads is checked by its SHA-512 hash and exact size; a file that does not match is deleted. Launcher updates must also carry the MangoClient release signature. Archives are unpacked with limits on paths, links and size.

## This website

mangoclient.com loads nothing from other hosts: fonts, pictures and scripts are served from this site. It sets no cookies and has no analytics.
