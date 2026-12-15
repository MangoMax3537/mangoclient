---
title: Privacy and security
description: What MangoClient stores, what it sends, and where it connects.
---
MangoClient is free, shows no ads, bundles no other software and sells no data. You need no account to install it.

## Your Microsoft login

How MangoClient protects your login:

1. **Device key:** On first start the launcher creates a random 256-bit key. It is kept only in your system's keystore, never as a file on disk, under the name `dev.mangomax.mangoclient`:
   - on Windows in the Credential Manager,
   - on macOS in the Keychain,
   - on Linux in the Secret Service (GNOME Keyring or KWallet).
2. **What is saved:** After the Microsoft sign-in, only the refresh token is kept. It is encrypted with that key (XChaCha20-Poly1305) and written to `accounts.json` as an envelope starting with `mc2:`. The account UUID is bound into the encryption, so an envelope cannot be swapped onto another account.
3. **On start:** The launcher takes the key from the keystore, decrypts the refresh token and gets fresh access tokens from Microsoft, Xbox and Minecraft with it. Those stay in memory only, are overwritten after use and never show up in logs.

**What that gives you:**

- `accounts.json` is the file in the [MangoClient folder](doc:data-folder/) that holds your accounts and profiles. If someone copies it to another computer, they cannot read your login in it, because the key is missing there.
- It also protects against other users on the same computer, copied profiles and backups, and data recovery from the disk.

**Staying signed in:** Normally you stay signed in, also after closing the launcher or restarting your computer. Only if your system has no keystore at all, or it is locked (this mostly happens on some Linux setups without GNOME Keyring or KWallet), the launcher does not save your login and tells you so. Then you sign in again after each launcher start until a keystore is there.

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
