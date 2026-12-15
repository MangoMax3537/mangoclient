---
title: Music and lyrics
description: Now Playing, Sky Lyrics and where the music comes from on each system.
---
MangoConfig shows what you are listening to. The **Music** page has:

- **Sky Lyrics**: the current line across the sky (off by default)
- **Lyric Style**, **Now Playing**, **Song & Lyrics**, **Music Source**
- **Custom Sky** (off by default)

The **Now Playing** HUD module shows the song on screen.

## Music source

![The Music page: Sky Lyrics, Lyric Style, Now Playing, Song & Lyrics, Music Source and Custom Sky](shot:ingame-menu-music)

| Source | Reads |
| --- | --- |
| Windows | Windows' media controls (whatever plays there) |
| Linux | MPRIS players: Spotify, browsers, VLC and others |
| macOS | The Spotify and Music apps |
| Spotify account | Your Spotify playback, on any system |

**Auto** picks your system's source.

## Spotify account

- You need a Client ID from your own Spotify developer app.
- You sign in in your browser through a local page.
- The token is saved in the profile's `config/mangoconfig-spotify.json`.

Lyrics come from lrclib.net. Put custom lyric fonts in `config/mangoconfig/fonts`.
