---
title: Sign in
description: Microsoft and offline accounts, what is saved, and what the sign-in errors mean.
---
## Microsoft

Choose **Sign in with Microsoft** in onboarding or under your account in the side bar. A separate window titled **Microsoft sign-in** opens. It is private (no cookies kept), and it only goes to Microsoft, Xbox and Live pages. Sign in there; the window closes by itself. Closing it yourself cancels.

You need a Microsoft account that owns Minecraft: Java Edition and has an Xbox profile.

## Offline accounts

Type a name and choose add. Names are 3 to 16 letters, digits or underscores. Offline accounts play singleplayer and servers in offline mode. Their skin cannot be changed: they show the default skin, as the game does.

## Switching

Your accounts sit side by side under the account button at the bottom of the side bar. Pick one to make it the account you play with. The game uses the account that is selected when you press Play. MangoConfig can also switch accounts in game, from the title screen's account chip.

## What is saved

Only the Microsoft refresh token is saved, encrypted with a key that lives in your system's keystore. Access tokens are never written to disk. Details: [Privacy and security](doc:privacy/).

> [!NOTE]
> If your system has no keystore, or it is locked, MangoClient shows **Sign-in lasts only for this session**: the login stays in memory and is gone when you close the launcher. On Linux, install and unlock GNOME Keyring or KWallet; on a Mac, unlock the login keychain; on Windows, the Credential Manager is always there. A **Locked** keystore can be unlocked and refreshed.

## Sign-in errors

| What you see | What to do |
| --- | --- |
| No Xbox profile yet | Create one at xbox.com, then sign in again. |
| Xbox services are not available in the account's country | Microsoft does not offer Xbox Live there; nothing the launcher can change. |
| Needs adult verification | Complete the verification with Microsoft. |
| Child account | An adult has to add it to a Microsoft family group before it can play online. |
| Does not own Minecraft: Java Edition | Buy the game on that account, or sign in with the account that owns it. |
| Owns the game but has no profile | Create your Minecraft profile (name) on minecraft.net. |
| Could not reach Microsoft | Check your connection, then try again. |

When a session has expired, the launcher asks you to sign in again. After signing in, the game starts by itself.
