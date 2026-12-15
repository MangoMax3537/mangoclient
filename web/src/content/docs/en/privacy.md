---
title: Privacy and security
description: What MangoClient stores, what it sends, and where it connects.
---
MangoClient is free, has no ads, bundles no other software and sells no data. Installing it needs no account.

## Your Microsoft login

1. **Device key:** on first start the launcher makes a random 256-bit key. It lives only in your system's keystore, never as a file, under the name `dev.mangomax.mangoclient`:
   - Windows: Credential Manager
   - macOS: Keychain
   - Linux: Secret Service (GNOME Keyring or KWallet)
2. **What is saved:** only the Microsoft refresh token. It is encrypted with that key (XChaCha20-Poly1305) and stored in `accounts.json` as an envelope starting with `mc2:`. The account UUID is bound in, so an envelope can't be moved to another account.
3. **On start:** the launcher reads the key, decrypts the refresh token and gets fresh access tokens from Microsoft, Xbox and Minecraft. These stay in memory only, are overwritten after use and never appear in logs.

**What that gives you:**

- `accounts.json` (your accounts and profiles, in the [MangoClient folder](doc:data-folder/)) is useless on another computer: the key is missing there.
- It also protects against other users on the same computer, copied profiles and backups, and data recovered from the disk.

**Staying signed in:** you stay signed in, even after closing the launcher or restarting. Only if your system has no keystore or it is locked (mostly some Linux setups without GNOME Keyring or KWallet), the launcher doesn't save your login and tells you so. You then sign in after every launcher start until a keystore is there.

> [!NOTE]
> Honest limit: malware running as you, in your session, can often ask the keystore just like the launcher. The encryption protects against copied files, other users on the computer and old disks.

## The usage ping

Once a minute the launcher sends `POST /v1/launcher` with exactly three fields:

```json
{ "id": "<random install id>", "version": "{{version}}", "os": "<platform>" }
```

The id is random, made at install and not linked to your account. Turn it off in **Settings, Send anonymous usage ping**; it stops at once.

While you play, MangoConfig sends the MangoClient service your player UUID and name, your Minecraft and MangoConfig versions and your server. That is how other MangoClient players see your badge and cosmetics.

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

MangoConfig's music features also use lrclib.net and, if you connect it, Spotify. Discord loads the pictures for your Discord status itself.

## Downloads you get

- Every download is checked by SHA-512 hash and exact size; a mismatch is deleted.
- Launcher updates must also carry the MangoClient release signature.
- Archives are unpacked with limits on paths, links and size.

## This website

mangoclient.com loads nothing from other hosts: fonts, pictures and scripts come from this site. No cookies, no analytics.
