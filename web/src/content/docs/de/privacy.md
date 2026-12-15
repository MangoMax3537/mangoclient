---
title: Datenschutz und Sicherheit
description: Was MangoClient speichert, was es sendet und wohin es sich verbindet.
---
MangoClient ist kostenlos, zeigt keine Werbung, bündelt keine andere Software und verkauft keine Daten. Zur Installation brauchst du keinen Account.

## Deine Microsoft-Anmeldung

So schützt MangoClient deinen Login:

1. **Geräteschlüssel:** Beim ersten Start erzeugt der Launcher einen zufälligen 256-Bit-Schlüssel. Der landet nur im Schlüsselbund deines Systems, nie als Datei auf der Platte. Er liegt unter dem Namen `dev.mangomax.mangoclient`:
   - unter Windows in der Anmeldeinformationsverwaltung,
   - unter macOS im Schlüsselbund,
   - unter Linux im Secret Service (GNOME Keyring oder KWallet).
2. **Was gespeichert wird:** Nach dem Microsoft-Login bewahrt der Launcher nur das Refresh-Token dauerhaft auf. Es wird mit diesem Schlüssel verschlüsselt (XChaCha20-Poly1305) und als Umschlag mit `mc2:` am Anfang in `accounts.json` geschrieben. In die Verschlüsselung ist die Account-UUID eingebunden. Deshalb kann man einen Umschlag nicht einfach einem anderen Account unterschieben.
3. **Beim Start:** Der Launcher holt den Schlüssel aus dem Schlüsselbund, entschlüsselt das Refresh-Token und besorgt sich damit frische Zugangstokens von Microsoft, Xbox und Minecraft. Die liegen nur im RAM, werden nach Gebrauch überschrieben und tauchen nie in Logs auf.

**Was das bringt:**

- `accounts.json` ist die Datei im [MangoClient-Ordner](doc:data-folder/), in der deine Accounts und Profile stehen. Kopiert jemand sie auf einen anderen PC, kann er deinen Login darin nicht lesen, weil dort der Schlüssel fehlt.
- Das schützt auch vor anderen Benutzern am selben PC, vor kopierten Profilen und Backups und vor Datenrettung von der Festplatte.

**Angemeldet bleiben:** Normalerweise bleibst du angemeldet, auch wenn du den Launcher schließt oder den PC neu startest. Nur wenn dein System gar keinen Schlüsselbund hat oder er gesperrt ist (das kommt vor allem bei manchen Linux-Setups ohne GNOME Keyring oder KWallet vor), speichert der Launcher deinen Login nicht und sagt dir das. Dann meldest du dich nach jedem Neustart des Launchers neu an, bis ein Schlüsselbund da ist.

> [!NOTE]
> Ehrliche Grenze: Schadsoftware, die als du in deiner Sitzung läuft, kann den Schlüsselbund oft genauso fragen wie der Launcher. Die Verschlüsselung schützt vor kopierten Dateien, anderen Benutzern am PC und alten Festplatten.

## Der Nutzungs-Ping

Einmal pro Minute sendet der Launcher `POST /v1/launcher` mit genau drei Feldern:

```json
{ "id": "<random install id>", "version": "{{version}}", "os": "<platform>" }
```

Die ID ist zufällig und wird bei der Installation erzeugt; sie ist nicht mit deinem Account verknüpft. Schalte den Ping unter **Einstellungen, Anonymen Nutzungs-Ping senden** aus; er stoppt sofort, ohne Neustart.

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
