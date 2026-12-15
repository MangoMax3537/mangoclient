---
title: Music and lyrics
description: Now Playing, Sky Lyrics and where the music comes from on each system.
---
MangoConfig can show what you are listening to. The **Music** page has **Sky Lyrics** (the current line across the sky), **Lyric Style**, **Now Playing**, **Song & Lyrics**, **Music Source** and **Custom Sky**. Sky Lyrics and Custom Sky are off by default. The **Now Playing** HUD module shows the current song on screen.

## Music source

![The Music page: Sky Lyrics, Lyric Style, Now Playing, Song & Lyrics, Music Source and Custom Sky](shot:ingame-menu-music)

| Source | Reads |
| --- | --- |
| Windows | Windows' media controls (whatever plays there) |
| Linux | Players over MPRIS: Spotify, browsers, VLC and others |
| macOS | The Spotify and Music apps |
| Spotify account | Your Spotify playback, on any system |

**Auto** picks the system source.

## Spotify account

The Spotify source needs a Client ID from your own Spotify developer app. Sign-in runs in your browser through a local page; the token is kept in the profile's `config/mangoconfig-spotify.json`.

Lyrics come from lrclib.net. Custom fonts for the lyrics go into `config/mangoconfig/fonts`.
