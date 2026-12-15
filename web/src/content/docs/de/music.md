---
title: Musik und Songtexte
description: Läuft gerade, Songtexte am Himmel und woher die Musik auf jedem System kommt.
---
MangoConfig zeigt, was du gerade hörst. Die Seite **Musik** hat:

- **Songtexte am Himmel**: die aktuelle Zeile quer über den Himmel (standardmäßig aus)
- **Songtext-Stil**, **Läuft gerade**, **Song & Text**, **Musikquelle**
- **Eigener Himmel** (standardmäßig aus)

Das HUD-Modul **Läuft gerade** zeigt den Song auf dem Bildschirm.

## Musikquelle

![Die Seite Music: Sky Lyrics, Lyric Style, Now Playing, Song & Lyrics, Music Source und Custom Sky](shot:ingame-menu-music)

| Quelle | Liest |
| --- | --- |
| Windows | Die Mediensteuerung von Windows (was dort gerade läuft) |
| Linux | MPRIS-Player: Spotify, Browser, VLC und andere |
| macOS | Die Apps Spotify und Musik |
| Spotify-Account | Deine Spotify-Wiedergabe, auf jedem System |

**Automatisch** nimmt die Quelle deines Systems.

## Spotify-Account

- Du brauchst eine Client-ID aus deiner eigenen Spotify-Entwickler-App.
- Du meldest dich im Browser über eine lokale Seite an.
- Das Token liegt in `config/mangoconfig-spotify.json` des Profils.

Songtexte kommen von lrclib.net. Eigene Schriften für die Songtexte kommen nach `config/mangoconfig/fonts`.
