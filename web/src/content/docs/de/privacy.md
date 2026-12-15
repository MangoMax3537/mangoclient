---
title: Datenschutz und Sicherheit
description: Was MangoClient speichert, was es sendet und wohin es sich verbindet.
---
MangoClient ist kostenlos, hat keine Werbung, bündelt keine andere Software und verkauft keine Daten. Zum Installieren brauchst du keinen Account.

## Deine Microsoft-Anmeldung

1. **Geräteschlüssel:** Beim ersten Start erzeugt der Launcher einen zufälligen 256-Bit-Schlüssel. Der liegt nur im Keystore deines Systems, nie als Datei, unter dem Namen `dev.mangomax.mangoclient`:
   - Windows: Anmeldeinformationsverwaltung
   - macOS: Schlüsselbund
   - Linux: Secret Service (GNOME Keyring oder KWallet)
2. **Was gespeichert wird:** nur das Microsoft-Refresh-Token. Es wird mit diesem Schlüssel verschlüsselt (XChaCha20-Poly1305) und als Umschlag mit `mc2:` am Anfang in `accounts.json` gespeichert. Die Account-UUID ist mit eingebunden, also lässt sich ein Umschlag keinem anderen Account unterschieben.
3. **Beim Start:** Der Launcher holt den Schlüssel, entschlüsselt das Refresh-Token und holt sich damit frische Access-Tokens von Microsoft, Xbox und Minecraft. Die liegen nur im RAM, werden nach Gebrauch überschrieben und landen nie in Logs.

**Was das bringt:**

- `accounts.json` (deine Accounts und Profile, im [MangoClient-Ordner](doc:data-folder/)) ist auf einem anderen PC nutzlos: Dort fehlt der Schlüssel.
- Es schützt auch vor anderen Benutzern am selben PC, kopierten Profilen und Backups und vor Datenrettung von der Platte.

**Angemeldet bleiben:** Du bleibst angemeldet, auch nach dem Schließen des Launchers oder einem PC-Neustart. Nur wenn dein System keinen Keystore hat oder er gesperrt ist (meist bei manchen Linux-Setups ohne GNOME Keyring oder KWallet), speichert der Launcher deinen Login nicht und sagt dir das. Dann meldest du dich nach jedem Launcher-Start neu an, bis ein Keystore da ist.

> [!NOTE]
> Ehrliche Grenze: Schadsoftware, die als du in deiner Sitzung läuft, kann den Keystore oft genauso fragen wie der Launcher. Die Verschlüsselung schützt vor kopierten Dateien, anderen Benutzern am PC und alten Festplatten.

## Der Nutzungs-Ping

Einmal pro Minute sendet der Launcher `POST /v1/launcher` mit genau drei Feldern:

```json
{ "id": "<random install id>", "version": "{{version}}", "os": "<platform>" }
```

Die ID ist zufällig, entsteht bei der Installation und hängt nicht an deinem Account. Ausschalten unter **Einstellungen, Anonymen Nutzungs-Ping senden**; er stoppt sofort.

Beim Spielen schickt MangoConfig dem MangoClient-Dienst deine Spieler-UUID und deinen Namen, deine Minecraft- und MangoConfig-Version und deinen Server. So sehen andere MangoClient-Spieler dein Abzeichen und deine Cosmetics.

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

Die Musikfunktionen von MangoConfig nutzen außerdem lrclib.net und, wenn du es verbindest, Spotify. Die Bilder für deinen Discord-Status lädt Discord selbst.

## Deine Downloads

- Jeder Download wird über SHA-512-Hash und genaue Größe geprüft; passt etwas nicht, wird die Datei gelöscht.
- Launcher-Updates brauchen zusätzlich die Release-Signatur von MangoClient.
- Archive werden mit Grenzen für Pfade, Links und Größe entpackt.

## Diese Website

mangoclient.com lädt nichts von anderen Hosts: Schriften, Bilder und Skripte kommen von dieser Seite. Keine Cookies, keine Analyse-Tools.
