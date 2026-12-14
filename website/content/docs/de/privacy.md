---
title: Datenschutz und Sicherheit
description: Was MangoClient speichert, was es sendet und wohin es sich verbindet.
---
MangoClient ist kostenlos, zeigt keine Werbung, bündelt keine andere Software und verkauft keine Daten. Zur Installation brauchst du kein Konto.

## Deine Microsoft-Anmeldung

- Gespeichert wird nur das Microsoft-**Refresh-Token**. Access-Tokens bleiben im Arbeitsspeicher und werden nie auf die Festplatte oder in Logs geschrieben.
- Das Refresh-Token ist mit **XChaCha20-Poly1305** verschlüsselt. Der Schlüssel besteht aus 256 Zufallsbits, die beim ersten Mal auf deinem Gerät erzeugt werden. Er liegt nur im Schlüsselbund des Betriebssystems (Windows-Anmeldeinformationsverwaltung, macOS-Schlüsselbund, Secret Service unter Linux) und wird nie in eine Datei geschrieben.
- Eine kopierte `accounts.json` lässt sich deshalb auf einem anderen Computer oder von einem anderen Benutzer nicht lesen.
- Ist kein Schlüsselbund verfügbar oder ist er gesperrt, wird nichts gespeichert: Die Anmeldung hält, bis du den Launcher schließt.

> [!NOTE]
> Ehrliche Grenze: Schadsoftware, die als du in deiner Sitzung läuft, kann den Schlüsselbund oft genauso fragen wie der Launcher. Die Verschlüsselung schützt vor kopierten Dateien, anderen Benutzern am Computer und alten Festplatten.

## Der Nutzungs-Ping

Einmal pro Minute sendet der Launcher `POST /v1/launcher` mit genau drei Feldern:

```json
{ "id": "<random install id>", "version": "{{version}}", "os": "<platform>" }
```

Die ID ist zufällig und wird bei der Installation erzeugt; sie ist nicht mit deinem Konto verknüpft. Schalte den Ping unter **Einstellungen, Anonymen Nutzungs-Ping senden** aus; er stoppt sofort, ohne Neustart.

MangoConfig teilt dem MangoClient-Dienst während des Spielens deine Spieler-UUID und deinen Namen mit, die Versionen von Minecraft und MangoConfig und den Server, auf dem du bist. So sehen andere MangoClient-Spieler dein Abzeichen und deine Cosmetics.

## Wohin sich der Launcher verbindet

| Wofür | Hosts |
| --- | --- |
| Minecraft-Dateien und dein Profil | Mojang: launchermeta.mojang.com, resources.download.minecraft.net, libraries.minecraft.net, sessionserver.mojang.com, api.minecraftservices.com, textures.minecraft.net |
| Anmeldung | Microsoft und Xbox: login.live.com und die Xbox-Live-Dienste |
| Loader | meta.fabricmc.net, meta.quiltmc.org, maven.neoforged.net, maven.minecraftforge.net |
| Java | api.adoptium.net |
| Mods und Logs | api.modrinth.com und sein Datei-Host, api.mclo.gs (nur beim Hochladen) |
| Updates und Chromium | Release-Downloads auf github.com |
| Nutzungs-Ping und Cosmetics | der MangoClient-Dienst |

Die Musikfunktionen von MangoConfig nutzen außerdem lrclib.net und, wenn du es verbindest, Spotify. Die Bilder für deinen Discord-Status holt Discord selbst.

## Deine Downloads

Jede Datei, die der Launcher herunterlädt, wird über ihren SHA-512-Hash und ihre genaue Größe geprüft; eine Datei, die nicht passt, wird gelöscht. Launcher-Updates müssen zusätzlich die Release-Signatur von MangoClient tragen. Archive werden mit Grenzen für Pfade, Links und Größe entpackt.

## Diese Website

mangoclient.com lädt nichts von anderen Hosts: Schriften, Bilder und Skripte kommen von dieser Seite. Sie setzt keine Cookies und hat keine Analyse-Tools.
