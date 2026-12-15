---
title: Installieren
description: Den passenden Build für deinen Computer laden und an den Warnungen beim ersten Start vorbeikommen.
---
MangoClient {{version}} ist kostenlos und braucht zur Installation keinen Account. Alle Builds findest du im [Download-Bereich](/de/download/) und in den GitHub-Releases.

| System | Build | Voraussetzungen |
| --- | --- | --- |
| Windows | `.exe`-Installer | Windows 10 oder 11, 64 Bit |
| macOS | `.dmg`, einer für Apple Silicon und einer für Intel | macOS 11 oder neuer |
| Linux | AppImage oder `.deb` | x86_64, glibc 2.35 oder neuer (Ubuntu 22.04 und neuer) |

## Windows

1. Lade `MangoClient_{{version}}_x64-setup.exe` herunter und starte die Datei.
2. Der Installer ist noch nicht mit einem Zertifikat signiert. Meldet SmartScreen, dass dein PC geschützt wurde, wähle **Weitere Informationen** und dann **Trotzdem ausführen**.
3. MangoClient startet nach der Installation und steht im Startmenü.

## macOS

1. Lade die `.dmg` für deinen Mac: `aarch64` für Apple Silicon (M1 und neuer), `x64` für Intel.
2. Öffne sie und zieh MangoClient in **Programme**. Starte die App von dort, nicht aus dem Disk-Image: Aus dem Disk-Image heraus kann sie sich nicht selbst aktualisieren.
3. Die App ist nicht von Apple signiert, deshalb blockiert Gatekeeper den ersten Start. Öffne **Systemeinstellungen**, **Datenschutz & Sicherheit** und wähle **Dennoch öffnen**. Oder führ einmal diesen Befehl im Terminal aus:

```sh
xattr -cr /Applications/MangoClient.app
```

> [!NOTE]
> Builds bis 2.0.2 wurden als „beschädigt“ gemeldet. Derselbe Befehl behebt das.

## Linux

Das **AppImage** läuft auf den meisten Distributionen und aktualisiert sich selbst. Mach es ausführbar und starte es:

```sh
chmod +x MangoClient_{{version}}_amd64.AppImage
./MangoClient_{{version}}_amd64.AppImage
```

Beim ersten Start gibt es **In deinen Apps anzeigen**. Damit landet MangoClient mit Symbol in deinem Anwendungsmenü. Das lässt sich später in den Einstellungen ändern.

Das **.deb**-Paket installiert MangoClient systemweit unter Debian, Ubuntu und verwandten Distributionen. Es aktualisiert sich nicht selbst; installiere das nächste `.deb`, wenn eine neue Version erscheint.

```sh
sudo apt install ./MangoClient_{{version}}_amd64.deb
```

> [!WARNING]
> Startet das AppImage nicht und das Terminal erwähnt FUSE, sieh unter [Linux-AppImage braucht FUSE](doc:troubleshooting/#linux-appimage-braucht-fuse) nach.

## Download prüfen

Jedes Release enthält `SHA256SUMS.txt`. So vergleichst du unter Linux oder macOS:

```sh
sha256sum MangoClient_{{version}}_amd64.AppImage
```

Weiter: [Erster Start](doc:first-launch/).
