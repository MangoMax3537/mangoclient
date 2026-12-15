---
title: Sign in
description: Microsoft and offline accounts, what is saved, sign-in errors.
---
## Microsoft

1. Choose **Sign in with Microsoft** (in onboarding or under your account in the side bar).
2. Sign in in the **Microsoft sign-in** window. It keeps no cookies and only opens Microsoft, Xbox and Live pages.
3. It closes by itself. Closing it yourself cancels.

You need a Microsoft account that owns Minecraft: Java Edition and has an Xbox profile.

## Offline accounts

Type a name (3 to 16 letters, digits or underscores) and add it. Offline accounts play singleplayer and offline-mode servers, always with the default skin.

## Switching

Pick an account under the account button at the bottom of the side bar. Play uses the selected one. MangoConfig can also switch from the title screen's account chip.

## What is saved

Only the Microsoft refresh token, encrypted with a key from your system's keystore. Access tokens never touch the disk. Details: [Privacy and security](doc:privacy/).

> [!NOTE]
> No keystore or a locked one shows **Sign-in lasts only for this session**: the login stays in RAM until you close the launcher. Fix: on Linux install and unlock GNOME Keyring or KWallet; on a Mac unlock the login keychain (Windows always has Credential Manager). A **Locked** keystore can be unlocked and refreshed.

## Sign-in errors

| You see | Do this |
| --- | --- |
| No Xbox profile yet | Create one at xbox.com, sign in again. |
| Xbox not available in the account's country | Nothing to fix; Microsoft has no Xbox Live there. |
| Needs adult verification | Verify with Microsoft. |
| Child account | An adult adds it to a Microsoft family group to play online. |
| Does not own Minecraft: Java Edition | Buy it on that account or use the one that owns it. |
| Owns the game but has no profile | Create your Minecraft name on minecraft.net. |
| Could not reach Microsoft | Check your connection, try again. |

If a session expires, sign in again and the game starts by itself.
