### MangoClient 2.6.4

- Fix: "Check for updates" now shows when it last checked, so a check that finds nothing is visible.
- Old update downloads are deleted after an update (they could add up to several GB).

### MangoClient 2.6.3

- Ships MangoConfig 1.16.2 (below).

### MangoConfig 1.16.2

- Fix: on 26.3 and 26.4 the title screen's buttons did not react to clicks (Minecraft numbers the mouse buttons differently since 26.3).

### MangoClient 2.6.2

- Ships MangoConfig 1.16.1 (below).
- MangoConfig in an instance's settings is a simple on/off switch, on by default; the launcher-wide switch is gone.
- The "Game window" choice in instance settings is only as wide as its options.

### MangoConfig 1.16.1

- Title screen works with mods that bring their own (like Essential): their buttons, player model and icons stay as the mod draws them, and anything that would sit on the MangoClient menu moves next to it (1.21.11, 26.3, 26.4).

### MangoClient 2.6.1

- Fix: after updating from 2.5.0 on Windows, games still got MangoConfig 1.15.0, left behind in the install folder by the update. Only jars of the current MangoConfig version count now; the right one is downloaded.

### MangoClient 2.6.0

- Ships MangoConfig 1.16.0 (below).
- **Much smaller download:** the installer no longer carries the MangoConfig jars. The first start of an instance downloads just the one it needs (about 6 MB, checked and signed) and keeps it for every instance of that Minecraft version.
- New loading screen: your last wallpaper behind the floating MangoClient icon and a framed progress bar.
- Jumping to a section on the settings page no longer moves the whole window, title bar included.

### MangoConfig 1.16.0

- **The MangoClient look on every version**, from 1.19 to 26.4: pause menu with icons and the floating mango, the loading screen, buttons and option lists.
- **Loot Beams** (1.21.11, 26.3, 26.4): a glowing beam over every dropped item, coloured by rarity (common grey, uncommon green, rare blue, epic purple, legendary gold).
- New loading screen: a launcher wallpaper behind the floating mango and the MangoClient name in Minecraft's font, with a framed progress bar.
- Title screen: always the MangoClient one, always at GUI scale 3, no entry animation, Minecraft's own panorama on older versions; every button keeps its icon, a long label scrolls slowly.
- The options button opens Minecraft's own options again (in the MangoClient look). Settings has a switch to turn that look off for all menus but the title screen.
- HUD editor: resize a module by its bottom right corner, a small settings button in its corner, sample armour while arranging; keystrokes without the shadow.

### MangoClient 2.5.0

- Ships MangoConfig 1.15.0 (below).
- **Team panel:** team members link their Minecraft account to their login at intern.mangoclient.com with a code from the panel (Settings → Accounts → Team panel). The section only shows while the panel waits for this account.
- The anonymous usage ping is sent only by released versions, never by test or development builds, so the numbers on the stats page are real.

### MangoConfig 1.15.0

- Ranks, role colours and cosmetics are only shown when the MangoClient server signed them, so nobody can fake them on the way (an open Wi-Fi) or with a copy of the server.
- Talks to the server over HTTPS; the old address is only a fallback.
- New role: **Engineer** (lilac mango). Custom roles wear one of eleven new painted mangos.
- Engineers get the team cosmetics.

### MangoClient 2.4.2

- Ships MangoConfig 1.14.2 (below): the update is about a third of 2.4.1's size again.
- The first game start with MangoConfig waits for the in-game menu's Chromium download (shown as a step) instead of starting without it and showing "MangoConfig failed to load" until the next start.

### MangoConfig 1.14.2

- Smaller: the in-game menu page is only packed for the versions that can show it (1.21.11 and 26.1 to 26.3), and files of the old HTML title screen are gone.
- The title screen always has the size of GUI scale 3, whatever the GUI scale setting; every other screen still follows the setting.

### MangoClient 2.4.1

- Ships MangoConfig 1.14.1 (below).
- The in-game menu now loads for everyone: the Chromium download it needs was missing for releases.

### MangoConfig 1.14.1

- The old built-in menu is gone. If the in-game menu cannot load (Chromium missing or not starting), a short message says why instead.

### MangoClient 2.4.0

- Ships MangoConfig 1.14.0 (below) for every Minecraft version from 1.19 to 26.4.
- **Creator profiles.** Click a mod's author in Discover, a project page or an instance's content to see their profile and all their projects.
- **The game follows the launcher.** The in-game menu shows the same background as the launcher and changes with it, uses the launcher's language when the game's is neither English nor German, and capes, wings and hats picked in the game stay picked in the launcher.
- **Switch accounts in the game** from the title screen's account chip, without going back to the launcher.
- The launcher hands its Chromium to the game, so the in-game menu can be the launcher's own pages (downloaded once, checked by SHA-512).
- Fixed: the console window stuck on its loading screen.

### MangoConfig 1.14.0

- **The launcher's menu, in the game (1.21.11 and 26.3, with Chromium).** The MangoClient menu is the launcher's own page: its cards, settings rows, fonts and the 3D avatar viewer with your real skin, cape, wings and hat, over the launcher's background. Without Chromium the menu is drawn by the game as before.
- **Minecraft's options as a launcher page (1.21.11 and 26.3).** Options opens an overview of vanilla's areas (skin, sound, video, controls, language, chat, accessibility, ...) with a page for each. Key binds get their own page: press a key or a mouse button (side buttons too), clashes in red, reset one or all. Languages are a searchable list. An area a mod replaced (Sodium's video settings) opens that mod's screen.
- **Cosmetics, skins and accounts in the menu.** Save and switch skins, Classic or Slim, upload a skin, pick Mojang capes, and switch between your launcher accounts. Items you do not own are not shown.
- **Freelook.** Hold Left Alt (or press it, with "Toggle instead of hold") to look around your player in third person; you keep walking where you face.
- **Modules as clear cards** with a short description and a large Enabled / Disabled button.
- **Discord status like other clients.** "Minecraft <version>" and "In the Menu", "In a World" or "On <server>", with your head or the server's icon. Works on Windows, macOS and Linux, including Discord from Flatpak or Snap and Vesktop.
- **Music on every system.** Sky Lyrics and Now Playing read what is playing on Windows, Linux (Spotify, browsers, VLC, ... over MPRIS) and macOS (the Spotify and Music apps), besides the Spotify account.
- **MangoClient loading screen** instead of Mojang's: the MangoClient icon and a thin mango progress line.
- **Title screen and pause menu** with the MangoClient mango, Phosphor icons on the buttons and translucent buttons; text stays in Minecraft's own font everywhere except the MangoConfig menu. Every title-screen button reacts to the first click.
- The menu opens fast: it loads in the background shortly after the game starts.
- MangoConfig follows the game's language (English or German).
- Fixed: a crash with Exordium and some other mods ("Scissor stack underflow" on the title screen).
- Fixed: a crash when the language or resource packs were reloaded after the menu had been opened.

### MangoClient 2.3.0

- **Mods as a table.** Project, version, client/server side and actions in aligned columns. Select several at once to update, enable, disable or delete them together. "Reload" picks up jars you added yourself, and the list sorts by name or date.
- **Fast updates.** All mod updates download at the same time, the version shows a percentage while it updates, and the launcher checks for mod updates quietly on every start.
- **Discover.** Every result shows whether it is needed on the client, the server or both. A click on a result opens it, with a Description tab (full Markdown) and a Versions tab. Installing asks only when required dependencies are missing.
- **Cosmetics.** The Skins tab is now Cosmetics: pick your MangoConfig cape, wings and hat with a live 3D preview, switch between Classic and Slim right under your skin, and see your saved skins in 3D. Exclusive capes only show when you own them.
- **New instance in one step.** Icon (upload, randomize or customize, with colour), name, loader with its real logo, game version and loader version on one page. New Fabric instances come with Fabric API.
- **First start.** A short tour points at everything in the side bar instead of creating an instance during setup, and a loading screen shows while the launcher starts.
- **Console in its own window**, opened from the running game in the activity list.
- **Servers** lists the servers from all your instances.
- **What's new.** Click the version number in the title bar to read these notes.
- Wide windows show labels, instance names and your account in the side bar.
- Sharper block icons, a better skin renderer, cleaner dropdowns, no more pop-up notifications (errors still show), and automatic snapshots are off by default.

### MangoClient 2.2.1

- **Fixed: the server list of a new instance failing to load** ("Couldn't load server list", "Invalid tag id: 31"), so the partner servers never showed up. The launcher wrote servers.dat gzip-compressed; Minecraft reads it uncompressed. It now writes it the way the game does and repairs lists written by earlier versions, keeping every server in them.

### MangoClient 2.2.0

- Ships MangoConfig 1.13.0 (below): a new menu, cosmetics synced between players, and support for every Minecraft version from 1.19 to 26.4.
- **Fixed: Minecraft crashing on Apple Silicon Macs with "Failed to locate library: liblwjgl.dylib".** The launcher reused an Intel (x86_64) Java left over from an older version; it now skips a managed Java built for another processor and downloads the right one.

### MangoConfig 1.13.0

- **Every version from 1.19 to 26.4.** MangoConfig now ships for 30 Minecraft versions: 1.19 to 1.19.4, 1.20 to 1.20.4 and 26.1 to 26.4 are new, next to 1.20.5 to 1.21.11. A few features need newer versions: lyrics holograms and Custom Sky work on 1.21.11 and 26.1.x (elsewhere the lyrics stay on screen), the menu blur slider needs 1.20.5, the Ping module needs 1.20.2, and keybinds saved before 26.3 are moved to the new key codes automatically.
- **A new menu.** MangoConfig is rebuilt from the ground up: a window with the pages down a side bar, mods as cards with an Enabled/Disabled pill and a gear into their settings, search across every page, All/Enabled/Disabled filters, smooth animations and the Poppins typeface. The vanilla-styled "Minecraft" look is gone. Theme options (accent colour, card size, descriptions, animation speed, menu blur) are on the Settings page.
- **Cosmetics.** Capes (Mango, Sunset, Midnight, Aurora, Ocean, Sakura, Ember, Forest, plus Mango+ and Staff capes), wings (Angel, Demon, Butterfly, Phoenix, Crystal) and hats (Crown, Top Hat, Halo, Horns, Mango) on the new Cosmetics page. Everyone on MangoClient sees what you wear: your pick is synced through the presence server after Mojang confirms the account is yours, the same check a server does at login. Offline accounts can still wear them, but only they see them. Picked capes also show on an elytra; wings hide while one is worn. All of it is hand-made HD art: capes at 16x the vanilla resolution (the Mango, Mango+ and Staff capes carry the MangoClient logo), wings with a hinged outer section that beats in a wave, hard in the air, quicker when sprinting and tucked in when sneaking (Phoenix and Crystal glow in the dark), and sculpted 3D hats built from many shaped pieces.
- **Mod Menu.** MangoConfig shows up in Mod Menu's list with its own config screen.
- **Flashback and other mods' buttons** on the home screen are easier to find.
- **New visual settings.** Item View (hand position and scale, no switch animation), Particles (amount, extra hit particles, hide block breaking, rain splashes and potion swirls), Weather & Time (client-side clear, rain or thunder, and a fixed time of day).
- **Overlays.** Low Fire (with a height slider), Hide Pumpkin, Hide Frost, Hide Vignette and Hide Underwater.
- **A fast menu on 1.21.6 and newer.** The menu's rounded, anti-aliased shapes are now handed to the game as one batch each, not as hundreds of single-pixel fills, which the GUI renderer since 1.21.6 sorts one by one. The Cosmetics page went from about 1 FPS to over 100 FPS.

### MangoClient 2.1.1

- Ships MangoConfig 1.12.0 (below): Sky Lyrics, Custom Sky skyboxes and the Now Playing module.

### MangoConfig 1.12.0

- **Lyrics page: Sky Lyrics.** The song you play on Spotify, as giant holograms in the world, line by line as it plays (synced lyrics from LRCLIB). On 1.21.11 they are real 3D text: *Sky hologram* hangs high in the sky like the moon, *World hologram* stays at a spot you can walk around, *Follow me* drifts after your view, and *Screen* is a classic overlay (and what older versions use). Hills hide them unless you let them glow through. Settings for distance, direction, height, size, facing, lines before and after, spacing, a karaoke highlight (smooth, word by word or whole line), fonts (Minecraft, Inter, Bricolage, Uniform, Enchanting or any `.ttf`/`.otf` in `config/mangoconfig/fonts`), colour themes including the album cover, shadow, outline, glow, background plate, animations and a timing offset.
- **Layouts.** *Stacked*, *Left & right* (lines take turns on either side of a gap, to frame your player in F5 with the *Around me* placement) and *Scattered words* (each word pops in as it is sung, at its own height, like the lyric videos). Holograms stay put when you look around (*Turn with camera* makes them spin to face you instead), and by default each new line is placed wherever you are looking, so it is always in view.
- Text in the client's own typefaces (Inter, Bricolage and fonts you add) now gets a soft shadow instead of vanilla's, which drew a full second copy of the text one pixel off and made it look doubled - most visibly on the MangoClient wordmark of the home screen.
- **Tab & Scoreboard:** text shadow for the tab list and the scoreboard, each *Vanilla*, *On* or *Off*.
- **Now Playing.** A HUD module with the song, artist and a progress bar, on the Lyrics and Mods pages.
- **Music source.** On Windows the Spotify app is read through Windows' media controls, no login needed; on any OS you can also sign in with your own Spotify developer app in the browser. The login is kept in `config/mangoconfig-spotify.json`, never in `mangoconfig.json`.
- **Custom Sky (1.21.11).** Skyboxes in place of the vanilla sky: Starry night, Nebula, Aurora, Synthwave, Sunset, Blood moon, Deep space and Pastel dream, or your own PNGs in `config/mangoconfig/skies` (3 x 2 faces: down, up, north / south, west, east). Show it always, only at night or only in the day; keep the sun, moon and stars on top; spin it; tint it with the album cover; and fade distant terrain into its horizon.

### MangoClient 2.1.0

- **Import from the CurseForge app.** Library → Import → *From the CurseForge app* lists the instances the CurseForge app installed on this computer (name, Minecraft version, loader, number of mods); *Choose folder…* finds one stored elsewhere. Importing copies its mods, configs, worlds, resource packs and options into a new instance and keeps the memory you gave it in the app. Nothing is downloaded and the original instance is left as it is.
- A CurseForge modpack `.zip` still cannot be imported (it only lists file ids); the message now points to the CurseForge app import instead.
- Imports that copy files (CurseForge, Prism / MultiMC) show "Size" instead of "Download size".
- Ships MangoConfig 1.11.0 (below).

### MangoConfig 1.11.0

- **Two looks, one switch.** *Client* is MangoClient 2.0 itself: its colours, notched corners, square switches and the launcher's typefaces (Inter and Bricolage Grotesque). *Minecraft* is the game's own options screen: full window, title over the header separator, vanilla buttons, sliders, text fields and the list background, ON/OFF buttons, tooltips and the click sound. Switch in the footer of MangoConfig (or press L); the choice is saved and also applies to the home screen and the HUD editor. Resource packs that restyle Minecraft's widgets restyle the Minecraft look too.
- The MangoConfig buttons on the home screen show the MangoClient logo.
- Buttons other mods add to Minecraft's title screen (Mod Menu's *Mods*, Flashback's replays, ...) now appear on the MangoClient home screen: text buttons in the column, icon buttons in the top bar.
- MangoConfig's own fonts (the rank mangos in the tab list) now load without Fabric API.

### MangoClient 2.0.0

A complete rewrite: the launcher core is now Rust, the app is a Tauri shell with a new interface. It ships MangoConfig 1.10.1.

- **New design.** A new, calmer look with a gold-yellow brand, skeleton loading, a custom title bar with back and forward, smooth transitions, keyboard shortcuts (press ? for the list) and a settings search that understands aliases ("darkmode" finds Design).
- **Instances.** Per-instance RAM (sensible defaults of 4 GB on 16 GB machines, 5 GB on 32 GB, 6 GB on 64 GB and more, packs can recommend their own), Java and window size per instance, groups and tags, instance icons from your modpack, your own image or real Minecraft blocks read from your own game files, and a background per instance: a wallpaper for the Minecraft version, the version's panorama, or your own picture. Home cycles through the backgrounds.
- **Content.** Mods, shaders and resource packs have their own tabs. Installing asks which instances (instances that already have it or cannot take it are dimmed with the reason) and shows required and optional dependencies before anything is installed. Modrinth modpacks install as new instances; Modrinth `.mrpack` and Prism/MultiMC instances can be imported, instances can be exported as `.mrpack`.
- **Safety nets.** World backups and snapshots (automatic before updates and removals), restore never overwrites, crash analysis with plain-language causes and a diagnostics export that scrubs paths and tokens.
- **Accounts.** Microsoft sign-in tokens are encrypted with a key that exists only on your device (stored in the system keystore); a copied accounts file is useless elsewhere. A skins page with a 3D preview, skin upload, capes and a skin library. Offline accounts still work. Accounts from 1.3.x need one new sign-in.
- **Servers.** Real SRV lookups, server icons from the ping, quick join.
- **Updates.** Updates are verified with an Ed25519 signature bound to version, platform and file hash.
- **Not included.** CurseForge is not supported in 2.0 (Modrinth only).
- **Upgrade note.** 2.0 is a new installation: download it from the release page. Your game data, profiles and settings are picked up from the same folder; Microsoft accounts must be signed in again.

### MangoClient 1.3.4

- Ships MangoConfig 1.10.1 (below).

### MangoConfig 1.10.1

- The presence heartbeat now also sends your Minecraft name, the Minecraft and MangoConfig versions, and the address of the server you are on (or "singleplayer"). It beats immediately when you switch servers. This powers the staff dashboard; nothing new is shown publicly.

### MangoClient 1.3.3

- Ships MangoConfig 1.10.0 (below): the new MangoClient home screen in game and the Visuals page. The launcher swaps the old MangoConfig jar for the new one on the next game start.

### MangoConfig 1.10.0

- New MangoClient home screen in place of Minecraft's title screen: the pixel mango and wordmark over the blurred panorama, Singleplayer / Multiplayer / Options / MangoConfig, a bar top right with your face and name plus MangoConfig, Options, Language, Accessibility and Realms, and a "Join our Discord" card.
- New **Visuals** page in MangoConfig with nine mods:
  - **Block Overlay**: your own colour and opacity on the outline of the block you look at.
  - **Brightness**: light the world anywhere from 0% to 1000% without touching Minecraft's own brightness slider.
  - **Colour Saturation**: from black and white (0%) to vivid (200%). It applies to the world only, so the HUD keeps its colours.
  - **Custom Chat**: smooth chat (new messages slide in, with an adjustable slide time), plus chat background, line spacing and width in one place.
  - **Custom F3**: background opacity, text colour and text shadow of the debug screen.
  - **Custom Fog**: remove the world fog or set its distance, and optionally clear water and lava fog. Blindness and darkness are never touched.
  - **Hitboxes**: box colour for F3+B, and switches for the eye-height line and the look direction.
  - **Tab & Scoreboard**: see-through tab list and scoreboard, with a separate opacity for the tab list rows.
  - **UI Scale**: inventories and containers get their own GUI scale, separate from the rest of the GUI.
- MangoConfig now loads its own bundled assets without Fabric API.

### MangoClient 1.3.2

- Added macOS builds. MangoClient now ships as a `.dmg` (and an update `.zip`) for both Apple Silicon (arm64) and Intel (x64) Macs, built on a macOS CI runner and published alongside the Windows and Linux artifacts. Game data on macOS lives in `~/Library/Application Support/mangoclient`. The builds are unsigned, so the first launch needs a right-click → **Open**.

### MangoClient 1.3.1 HOTFIX

Fixed the issue with Servers not appearing after Instance Restart / Client Update (yes thats it)