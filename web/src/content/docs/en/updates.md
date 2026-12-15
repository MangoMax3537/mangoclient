---
title: Updates
description: How MangoClient updates itself, and when it cannot.
---
MangoClient checks for a new version when it starts and every three hours. When one is out, the title bar shows it and you can choose **Install and restart** or **Later**. With Later the update installs the next time you close the launcher. Running games are not affected.

Every update is checked before it is used: the size and SHA-256 must match, and the file must carry a valid Ed25519 signature from the MangoClient release key. An unsigned or changed file is deleted.

| Build | Updates itself? |
| --- | --- |
| Windows installer | Yes, the new installer runs silently. |
| macOS app in Applications | Yes, the app is replaced. |
| macOS app started from the disk image, a translocated copy or a folder you cannot write to | No. Move MangoClient into Applications. |
| Linux AppImage | Yes. The new file goes next to the old one and is swapped in one step. |
| Linux `.deb` | No. Install the next `.deb` from the [download section](/en/download/). |

Click the version number in the title bar to read what changed, or see the [changelog](doc:changelog/).

MangoConfig needs no separate update: the launcher ships the matching jars and puts the right one into each profile when you press Play.
