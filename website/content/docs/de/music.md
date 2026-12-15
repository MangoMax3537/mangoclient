---
title: Musik und Songtexte
description: Läuft gerade, Songtexte am Himmel und woher die Musik auf jedem System kommt.
---
MangoConfig kann zeigen, was du gerade hörst. Die Seite **Musik** hat **Songtexte am Himmel** (die aktuelle Zeile quer über den Himmel), **Songtext-Stil**, **Läuft gerade**, **Song & Text**, **Musikquelle** und **Eigener Himmel**. Songtexte am Himmel und Eigener Himmel sind standardmäßig aus. Das HUD-Modul **Läuft gerade** zeigt den aktuellen Song auf dem Bildschirm.

## Musikquelle

![Die Seite Music: Sky Lyrics, Lyric Style, Now Playing, Song & Lyrics, Music Source und Custom Sky](shot:ingame-menu-music)

| Quelle | Liest |
| --- | --- |
| Windows | Die Mediensteuerung von Windows (was dort gerade läuft) |
| Linux | Player über MPRIS: Spotify, Browser, VLC und andere |
| macOS | Die Apps Spotify und Musik |
| Spotify-Account | Deine Spotify-Wiedergabe, auf jedem System |

**Automatisch** wählt die Quelle des Systems.

## Spotify-Account

Die Quelle Spotify braucht eine Client-ID aus deiner eigenen Spotify-Entwickler-App. Die Anmeldung läuft in deinem Browser über eine lokale Seite; das Token liegt in `config/mangoconfig-spotify.json` des Profils.

Songtexte kommen von lrclib.net. Eigene Schriften für die Songtexte gehören nach `config/mangoconfig/fonts`.
