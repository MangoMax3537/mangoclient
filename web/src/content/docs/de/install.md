---
title: Installieren
description: Den richtigen Build holen und an den Warnungen beim ersten Start vorbeikommen.
---
MangoClient {{version}} ist kostenlos, zum Installieren brauchst du keinen Account. Du bekommst ihn im [Download-Bereich](/de/download/) oder in den GitHub-Releases.

| System | Build | Voraussetzung |
| --- | --- | --- |
| Windows | `.exe`-Installer | Windows 10 oder 11, 64 Bit |
| macOS | `.dmg` (Apple Silicon oder Intel) | macOS 11 oder neuer |
| Linux | AppImage oder `.deb` | x86_64, glibc 2.35+ (Ubuntu 22.04+) |

## Windows

1. Starte `MangoClient_{{version}}_x64-setup.exe`.
2. Der Installer ist noch nicht signiert. Blockt SmartScreen ihn, klick **Weitere Informationen** und dann **Trotzdem ausführen**.
3. MangoClient startet und steht danach im Startmenü.

## macOS

1. Hol dir die `.dmg` für deinen Mac: `aarch64` für Apple Silicon (M1 und neuer), `x64` für Intel.
2. Zieh MangoClient in **Programme** und starte ihn von dort. Aus dem Disk-Image kann er sich nicht selbst updaten.
3. Die App ist nicht von Apple signiert, deshalb blockt Gatekeeper den ersten Start. Klick in **Systemeinstellungen**, **Datenschutz & Sicherheit** auf **Dennoch öffnen**, oder führ einmal im Terminal aus:

```sh
xattr -cr /Applications/MangoClient.app
```

> [!NOTE]
> Builds bis 2.0.2 wurden als „beschädigt“ gemeldet. Derselbe Befehl hilft auch da.

## Linux

Das **AppImage** läuft auf den meisten Distros und updatet sich selbst:

```sh
chmod +x MangoClient_{{version}}_amd64.AppImage
./MangoClient_{{version}}_amd64.AppImage
```

Beim ersten Start packt **In deinen Apps anzeigen** MangoClient ins Anwendungsmenü (später in den Einstellungen änderbar).

Das **.deb** installiert systemweit auf Debian, Ubuntu und Verwandten. Es updatet sich nicht selbst; installier jede neue `.deb` von Hand.

```sh
sudo apt install ./MangoClient_{{version}}_amd64.deb
```

> [!WARNING]
> Das AppImage startet nicht und im Terminal steht was von FUSE? Siehe [Linux-AppImage braucht FUSE](doc:troubleshooting/#linux-appimage-braucht-fuse).

## Download prüfen

Vergleich mit `SHA256SUMS.txt` aus dem Release (Linux oder macOS):

```sh
sha256sum MangoClient_{{version}}_amd64.AppImage
```

Weiter: [Erster Start](doc:first-launch/).
