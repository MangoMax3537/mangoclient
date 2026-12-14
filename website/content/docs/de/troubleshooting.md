---
title: Fehlerbehebung
description: Die häufigen Probleme und wie du sie behebst.
---
## „MangoConfig konnte nicht geladen werden“

Das Spielmenü zeigt diese Meldung, statt sich zu öffnen, mit einem dieser Gründe:

| Grund | Lösung |
| --- | --- |
| Chromium ist noch nicht installiert | Starte das Spiel über den MangoClient-Launcher. Der erste Start lädt es herunter (angezeigt als **Spielmenü (Chromium)**). Prüf, ob **Einstellungen, Spiel, Launcher-Menü im Spiel** an ist. |
| Auf dieser Minecraft-Version noch nicht verfügbar | Das Menü im Launcher-Stil gibt es für {{webMenu}}. Andere Versionen haben Titelbildschirm, HUD und Module, aber noch kein Menü. |
| Die Menüdateien fehlen in der Mod | Das Jar im Profil ist nicht das, das der Launcher mitliefert. Entferne andere MangoConfig-Jars aus dem mods-Ordner und klick erneut auf Spielen. |
| Chromium ist nicht gestartet | Starte das Spiel neu. Passiert es weiter, lade das Spiel-Log mit **Zu mclo.gs hochladen** hoch und schick den Link auf Discord. |

Seit 2.4.2 wartet der erste Start auf den Chromium-Download, statt ohne ihn zu starten.

## Das Spiel startet nicht

1. Öffne den Tab **Logs** des Profils und wähle **Analysieren**, oder mach einen Rechtsklick auf das Profil und wähle **Was ist passiert?**. Das nennt wahrscheinliche Ursachen wie eine falsche Java-Version, zu wenig Arbeitsspeicher, eine Mod für eine andere Minecraft-Version oder eine fehlende Abhängigkeit.
2. Mods für eine andere Version oder einen anderen Loader: Entdecken und der Tab Mods markieren sie; deaktiviere oder aktualisiere sie.
3. Zu wenig Arbeitsspeicher: Erhöhe ihn in den Einstellungen des Profils. Siehe [Profile, Arbeitsspeicher](doc:profiles/#arbeitsspeicher).
4. Falsches Java: Stell Java in den Einstellungen des Profils zurück auf **Automatisch**.
5. Immer noch nichts: **Zu mclo.gs hochladen** und den Link auf Discord oder in einem GitHub-Issue teilen.

## Fehler bei der Microsoft-Anmeldung

Siehe die Tabelle unter [Anmelden](doc:sign-in/#anmeldefehler). Ist die Anmeldung nach jedem Neustart weg, hat dein System keinen nutzbaren Schlüsselbund: Siehe den Hinweis dort.

## macOS meldet, die App sei „beschädigt“ oder lasse sich nicht öffnen

Die App ist nicht von Apple signiert. Verschieb sie in den Ordner Programme und öffne dann **Systemeinstellungen, Datenschutz & Sicherheit, Dennoch öffnen**, oder führ einmal aus:

```sh
xattr -cr /Applications/MangoClient.app
```

## Windows SmartScreen blockiert den Installer

Der Installer ist noch nicht mit einem Zertifikat signiert. Wähle **Weitere Informationen** und dann **Trotzdem ausführen**.

## Linux-AppImage braucht FUSE

AppImages werden mit FUSE eingehängt. Startet das AppImage nicht und das Terminal erwähnt `libfuse.so.2` oder FUSE, installiere FUSE 2:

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

Prüf außerdem, ob die Datei ausführbar ist (`chmod +x`) und dein System glibc 2.35 oder neuer hat; ältere Systeme wie Ubuntu 20.04 werden nicht unterstützt. Das `.deb`-Paket braucht kein FUSE.

## Wo sind die Logs?

| Log | Wo |
| --- | --- |
| Spiel-Logs | `instances/<id>/logs/` im [Datenordner](doc:data-folder/) und im Tab **Logs** des Profils |
| Absturzberichte | `instances/<id>/crash-reports/` |
| Launcher-Log eines Profils | `logs/` im Datenordner, eine Datei pro Profil |

**Diagnose exportieren** (Rechtsklick auf ein Profil) sammelt sie in einem Zip, ohne Benutzername, Pfade und Tokens.
