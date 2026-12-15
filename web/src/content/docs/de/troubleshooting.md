---
title: Fehlerbehebung
description: Häufige Probleme und wie du sie löst.
---
## „MangoConfig konnte nicht geladen werden“

Das Spielmenü zeigt diese Meldung mit einem dieser Gründe:

| Grund | Lösung |
| --- | --- |
| Chromium ist noch nicht installiert | Starte das Spiel über den MangoClient-Launcher; der erste Start lädt es herunter (**Spielmenü (Chromium)**). Prüf, ob **Einstellungen, Spiel, Launcher-Menü im Spiel** an ist. |
| Auf dieser Minecraft-Version noch nicht verfügbar | Das Menü gibt es nur für {{webMenu}}. Andere Versionen haben Titelbildschirm, HUD und Module. |
| Die Menüdateien fehlen in der Mod | Im Profil liegt ein Jar, das nicht vom Launcher kommt. Lösch andere MangoConfig-Jars aus dem mods-Ordner und klick auf Spielen. |
| Chromium ist nicht gestartet | Starte das Spiel neu. Passiert es wieder: **Zu mclo.gs hochladen** und den Link auf Discord schicken. |

Seit 2.4.2 wartet der erste Start auf den Chromium-Download.

## Das Spiel startet nicht

1. Öffne im Profil den Tab **Logs** und wähl **Analysieren**, oder Rechtsklick auf das Profil und **Was ist passiert?**. Das nennt die wahrscheinliche Ursache: falsches Java, zu wenig RAM, eine Mod für eine andere Version, eine fehlende Abhängigkeit.
2. Mods für eine andere Version oder einen anderen Loader sind in Entdecken und im Tab Mods markiert. Deaktivier oder update sie.
3. Zu wenig RAM: Dreh ihn in den Profil-Einstellungen hoch, siehe [Profile, RAM](doc:profiles/#ram).
4. Falsches Java: Stell Java in den Profil-Einstellungen auf **Automatisch**.
5. Hilft alles nicht: **Zu mclo.gs hochladen** und den Link auf Discord oder in einem GitHub-Issue teilen.

## Fehler bei der Microsoft-Anmeldung

Siehe [Anmelden](doc:sign-in/#anmeldefehler). Nach jedem Neustart abgemeldet? Dann hat dein System keinen nutzbaren Keystore; siehe den Hinweis dort.

## macOS meldet, die App sei „beschädigt“ oder lasse sich nicht öffnen

Die App ist nicht von Apple signiert. Schieb sie in den Ordner Programme und wähl dann **Systemeinstellungen, Datenschutz & Sicherheit, Dennoch öffnen**. Oder führ einmal aus:

```sh
xattr -cr /Applications/MangoClient.app
```

## Windows SmartScreen blockiert den Installer

Der Installer ist noch nicht signiert. Wähl **Weitere Informationen** und dann **Trotzdem ausführen**.

## Linux-AppImage braucht FUSE

Startet das AppImage nicht und das Terminal meckert über `libfuse.so.2` oder FUSE, installier FUSE 2:

```sh
# Ubuntu 22.04, Debian 12
sudo apt install libfuse2
# Ubuntu 24.04 und neuer
sudo apt install libfuse2t64
```

Oder starte es ohne FUSE:

```sh
./MangoClient_{{version}}_amd64.AppImage --appimage-extract-and-run
```

Prüf außerdem:

- Die Datei ist ausführbar (`chmod +x`).
- Dein System hat glibc 2.35 oder neuer. Ältere Systeme wie Ubuntu 20.04 werden nicht unterstützt.

Das `.deb`-Paket braucht kein FUSE.

## Wo sind die Logs?

| Log | Wo |
| --- | --- |
| Spiel-Logs | `instances/<id>/logs/` im [Datenordner](doc:data-folder/) und im Tab **Logs** des Profils |
| Crash-Reports | `instances/<id>/crash-reports/` |
| Launcher-Log eines Profils | `logs/` im Datenordner, eine Datei pro Profil |

**Diagnose exportieren** (Rechtsklick auf ein Profil) packt alles in ein Zip, ohne Benutzername, Pfade und Tokens.
