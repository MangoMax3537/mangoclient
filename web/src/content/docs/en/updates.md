---
title: Updates
description: How MangoClient updates itself, and when it can't.
---
MangoClient checks for a new version at start and every three hours. When one is out, the title bar says so:

- **Install and restart** installs it now.
- **Later** installs it the next time you close the launcher.

Running games are not affected.

Each update must match its size and SHA-256 and carry a valid Ed25519 signature from the MangoClient release key. Anything else is deleted.

| Build | Updates itself? |
| --- | --- |
| Windows installer | Yes, silently |
| macOS app in Applications | Yes |
| macOS app run from the disk image, a translocated copy or a read-only folder | No. Move it into Applications |
| Linux AppImage | Yes, swapped in one step |
| Linux `.deb` | No. Install the next `.deb` from the [download section](/en/download/) |

To see what changed, click the version number in the title bar or read the [changelog](doc:changelog/).

MangoConfig updates with the launcher: each profile gets the matching jar when you press Play.
