# Changelog

## 1.36.6
- Disc player: PCSX2 gets the disc drive as `F:\` (the form of its own drive list) - with `F:` it cut off the colon and failed with "Failed to open CDVD F:: Win32 Error 2".

## 1.36.5
- Disc player: PlayStation 2 discs finally start in PCSX2 on Windows. The drive was still handed over as a file path (`-- \\.\F:`, "Requested filename does not exist") because the drive pattern did not match the `\\.\` prefix; it is now `-batch -disc F:`.

## 1.36.4
- Disc player: the disc log now shows the exact command the emulator was started with and what the emulator printed (errors that appear nowhere else), and no longer repeats the same disc table every second and a half.

## 1.36.3
- Disc player: PlayStation 2 games from the disc drive start in PCSX2 again on Windows ("Requested filename \\.\F: does not exist"): the drive is now given to PCSX2 as a disc source (-disc F:) instead of a file path.

## 1.36.2
- Disc player: PlayStation 2 games now get the real printed disc (European, American and Japanese) from the PS1-PS2-DISC-ART collection, found by the serial number from the disc; the drawn disc is only the fallback.
- Disc player: "Choose disc print…" lets you pick your own picture of the disc for the game in the drive (kept for that game, "Reset print" brings the automatic one back).

## 1.36.1
- Desktop: the display mode picker is always shown fullscreen (also when the last mode was Desktop; closing it without a choice returns to the window).
- Desktop: in fullscreen the launcher always stays on top of other windows, except while a game is played: starting a ROM, a recomp, a Steam game or a PlayStation disc steps it back until the program ends or the launcher gets the focus again. It also steps back for the browser, video windows and file choosers so they never open behind it.

## 1.36.0
- Windows desktop: display mode switching built in (replaces the separate display switcher script). Desktop Mode duplicates the picture on the monitor and opens the launcher in a window; TV Mode sends the picture to the TV and opens the launcher in fullscreen (Kodi is no longer started - the launcher takes its place). A full-window picker with two big tiles is shown at startup (mouse, keyboard, or pad: left/right, A, B); the mode can also be switched in Settings > App > Display mode, where the picker at startup can be turned off. The last mode decides whether the launcher starts in a window or in fullscreen.

## 1.35.1
- Desktop: new option "Start in fullscreen" (Settings > App, under Fullscreen). It is remembered, and the launcher then opens straight in fullscreen.

## 1.35.0
- Desktop: you can point the launcher at an emulator program (Settings > Games > the emulator row of a console: "Choose program…", with a "Reset"). The chosen program is tried before the automatic search by name. When the disc player cannot find PCSX2 / DuckStation, the disc panel has a "Choose the emulator program…" button that starts the game right after.
- PlayStation 2 discs: the box art is also taken by serial from a community collection (it knows games missing from the name database); the colour of the ring on the printed disc comes from it. There is no collection of real PS2 disc scans, so the print is still drawn.

## 1.34.5
- PS2 Slim model: the front is back to the version with the thick lip under the lid (eject key at the left, colour PlayStation logo in the middle, RESET and power mark at the right, vents and the IR window below); the lid is the right part of the top over the whole depth, separated from the left panel by the stripe; no PS2 text.

## 1.34.4
- PS2 Slim model: the colour PlayStation logo, the eject key (blue triangle) and RESET / power are on the front under the lid again, no longer hidden by the overhang; the PS2 text on the stripe is gone.

## 1.34.3
- PS2 Slim model, after the reference photos: the stripe across the console and the left panel are back; the lid (right part) now runs the whole depth of the console, with no strip along its front; the inside of the tray has the round disc recess, the laser sled, the two round dents at the front and the "never touch the lens" label.

## 1.34.2
- PS2 Slim model: the top is one plain lid across the whole width (no stripe or separate left panel); the top slab sticks out a little to the front and to the right.

## 1.34.1
- PS2 Slim model: no memory card flaps, controller ports or USB ports; the top slab now sticks out past the front panel.

## 1.34.0
- Disc player: PlayStation 2 game discs are recognised (BOOT2 in SYSTEM.CNF). The disc is looked up in the Redump / libretro database (name, box art), drawn with a PlayStation 2 print, put into a new 3D model of the PS2 Slim (left panel, PS2 stripe, lid on the right that closes after the game starts, memory card flaps, controller ports, USB, vents), and "Play in PCSX2" starts the game from the drive.

## 1.33.2
- "Insert a disc" screen: only the sample audio CD is shown (the smaller PlayStation disc is gone); it sits where the inserted disc will appear.

## 1.33.1
- Disc player, no disc in the drive: an "Insert a disc" screen in the style of the Wii Disc Channel - a sample audio CD and a PlayStation disc shown straight on, hovering above a glossy floor with soft shadows and reflections. A disc that goes in is shown straight on as well (spinning fast while it is read, with its reflection), then the camera tilts as the CD player / PlayStation appears under it and the disc is lowered in.

## 1.33.0
- Disc player: with no disc (or tray open) only a bare disc is shown. When a disc goes in it spins fast while it is read; once the album / game and its picture are in, the right player (CD player or PlayStation) appears under it, its lid opens, the disc is lowered in with the cover (or the printed disc) and the lid closes. Ejecting lifts the disc out and the player fades away. The same bare-disc start is used when an album is picked on the virtual shelf.

## 1.32.1
- Tab bar: the coloured highlight now glides to the active tab (with a soft spring) instead of jumping, and the icon colour fades with it.
- Settings and power buttons: light outline like the tab bar, so they no longer melt into the wallpaper, and a hover / press highlight.
- Chips (Settings choices such as tab bar position, filters, board and wallpaper chips) and the Settings tab pills are now drawn by hand: a full fill with a hover tint, no Material ripple that repainted only part of a pill on Windows.

## 1.32.0
- Desktop: power options button in the top-left corner (sleep, lock, sign out, restart, shut down, quit FeedLauncher); sign out / restart / shut down ask for confirmation first. Windows and Linux.

## 1.31.0
- Settings are split into separate tabs: Appearance (theme, accent, tab bar layout), Sync, RSS, Podcasts, Games (ROMs) and App (fullscreen, start with the system, updates, gamepad, default launcher). The tab row scrolls sideways on a narrow screen; each tab starts at the top.

## 1.30.1
- Fix: a custom / downloaded / gallery wallpaper showed as a black or white screen on the desktop. The picture is now decoded by the app itself (down-sampled, with a second decoder for CMYK / WebP files) instead of being loaded through a file: URL; the image loader is only the fallback.

## 1.30.0
- Wallpaper catalogue: "Browse wallpapers online" in the clock / wallpaper sheet opens a searchable catalogue (wallhaven.cc, safe-for-work only): search box, Popular / Latest / Random, topic chips, endless scrolling; tall pictures on a phone, wide ones on the desktop. Tap a picture to use it.
- New accent "from the wallpaper" in the palette: the theme accent follows the colour of the current wallpaper (a built-in one gives its accent, a picture its most vivid hue) and changes with it.

## 1.29.1
- The custom colour picker is a rainbow wheel (angle = hue, distance from the centre = saturation) with a brightness slider and a #RRGGBB field.

## 1.29.0
- Accent colour: a "custom colour" swatch at the end of the palette opens a picker (hue / saturation / brightness sliders or a #RRGGBB code) for any colour.

## 1.28.0
- Themes rebuilt: "Clean white" is the base look, with three modes - White, Dark and Black (AMOLED) - all sharing the same clean layout, and an accent colour picked from a palette of 12 colours (Settings > Appearance). The old Light and Material You themes are gone; a saved one becomes White. The accent applies to the selected tab, switches, buttons and chips; the default is the monochrome graphite (near-white on dark modes).

## 1.27.1
- Desktop: after leaving a game the launcher no longer comes back as a black window: the window surface is rebuilt after the restore (a 1 px resize, or fullscreen off and on).

## 1.27.0
- Desktop: the Settings button (bottom-left) now has the size of a tab button.
- Desktop: new option "Start with the system" (Windows: current user's Run key; Linux: an autostart entry), available in the installed app.
- Desktop: the picture chooser for the wallpaper opens in front of the app window, shows pictures only on Windows, and failures are written to disc.log.
- Games: the Recomps tab is the same size as the console tabs.
- Games: in a dark theme the black logos (Steam, 3DS, DS, GameCube, PSP, PS1, PS2, Dreamcast, Game Gear) are shown with white lettering.
- Clock: the text colour follows the real background; the Material You wallpaper no longer has white text on a light theme.

## 1.26.1
- Desktop: a Settings button (gear) in the bottom-left corner of the window, on every tab.

## 1.26.0
- Desktop: the app updates itself. In the background (at start and every few hours) it looks for the newest build of this repository in GitHub Actions, downloads it, checks it and installs it the next time the app starts (or at once with "Restart and update" in Settings > Updates). Downloading an Actions artifact needs a GitHub login: paste a personal access token (read access to Actions and Contents) in Settings, or sign in with the gh tool / GH_TOKEN. Works for the portable folder and the per-user MSI; a development run or a folder that cannot be written to says so.

## 1.25.7
- Discs (desktop): starting a PlayStation game shuts the console lid and steps the launcher aside (minimizes it); when the emulator closes, the lid opens again and the launcher comes back to the front with the focus.

## 1.25.6
- Discs (desktop): the lid has only the colour PlayStation logo (clean transparent picture), no text; the left side block is fixed around the round cut-out (wall and edge).
- Discs: when the disc print of a game is not in the collection for its region, the print of the same game and disc from another region is used (USA, Europe, Japan...), and the log says so.

## 1.25.5
- Discs (desktop): the PlayStation lid is much bigger, reaches into the two side blocks (they are cut away round it, as on the real console) and sits nearer the front; the lid carries the original SONY text and the colour PlayStation logo again.

## 1.25.4
- Discs (desktop): a minimal PlayStation model: half as tall, with no memory card slots or controller ports and no SONY / PlayStation logos on the lid.

## 1.25.3
- Discs (desktop): the PlayStation model is taller, its lid and the disc drive are bigger, and OPEN now sits level with POWER.

## 1.25.2
- Discs (desktop): the PlayStation model again, closer to the photos: a box with a flat front panel (memory card slots 1 and 2 with the controller ports under them), two tall side blocks with POWER / RESET and OPEN near their fronts, a lower middle with a smaller round lid. The disc is smaller than the lid, so it no longer shows from under the shut lid.

## 1.25.1
- Discs (desktop): the PlayStation model was redrawn after the original SCPH-1001 (one flat grey top with the round SONY lid, POWER and RESET on the left, OPEN on the right, the lower field with the two memory card slots, controller ports under it, vents on the right side). The game case beside the console is gone.
- Discs: the disc that turns in the PlayStation is now the real printed disc (scan from the PSX1G1B1C1D collection, found by the Redump name and cached); a generated print is used only when no scan exists.

## 1.25.0
- Discs (desktop): PlayStation 1 game discs are recognised (SYSTEM.CNF; data discs and mixed-mode discs with music tracks, read through the mounted disc or straight from the drive). The player turns into a PlayStation model (grey body, POWER / RESET / OPEN, memory card slots and controller ports, round lid with SONY and the PlayStation logo; click it to shut or open the lid), the game name comes from the Redump / libretro database (cached), the box art stands beside the console and a printed disc (name, serial, region, an accent colour from the box art) turns inside. "Play in DuckStation" starts the game from the drive (`-batch -- <drive>`).
- Discs: the next track of an audio CD starts when the previous one ends also when the drive does not report the end of the track: the position reaching the end, or the drive stopping within the last seconds, counts too. The log says `track N is over (...)`.

## 1.24.3
- Discs: the next track of a virtual disc starts when the previous one ends. The end of a track is now detected from the device clock instead of SourceDataLine.drain(), which never returned on some Windows drivers.

## 1.24.2
- Discs: the shelf only picks an album; it opens in the Player tab as a virtual disc (same player scene, controls and track list) and the eject button returns to the real drive. A real disc starting to play ejects the virtual one.
- Discs: the player display is bigger and the text is centred in it, so "FLAC 12  01:26" fits.

## 1.24.1
- Discs: ripping now downloads the cover even when its address redirects from http to https (Cover Art Archive does), logs why a cover could not be fetched, and falls back to an iTunes cover.
- Shelf: albums that were ripped without a cover get one looked up in the background (saved as cover.jpg; it is not added inside the FLAC files of an album that was already ripped).

## 1.24.0
- Discs (desktop): "Rip to FLAC" copies an audio CD to lossless FLAC files (one per track, tagged, with the cover embedded and saved as cover.jpg). Bad sectors are retried, then reported and replaced with silence; a CRC32 of every track is stored in album.json.
- Discs (desktop): a virtual shelf with the ripped albums (Player / Shelf toggle). Open an album to play it in the player scene, with seek, previous/next and a track list; albums can be deleted; the library folder (default ~/Music/FeedLauncher) can be changed.

## 1.23.6
- Discs (Windows): all MCI commands run on one thread (a cdaudio device answered "not open" to commands from other threads, which broke next/previous, position and state).
- Discs (Windows): drive status and the table of contents are read straight from the drive (DeviceIoControl) instead of MCI, so a swapped disc is loaded without restarting the program; MCI is the fallback.

## 1.23.5
- Discs: a track that ended no longer skips the next one (the "ended" state was acted on every tick).
- Discs: every player command and drive state change is traced in disc.log; a new button in the Discs header copies the log to the clipboard for a bug report.

## 1.23.4
- Discs (Windows): a disc swap is now noticed by a second, independent check (the drive letter stops / starts answering) besides MCI, also while music plays; the playing session reports an open tray by its mode. Drive state changes are written to disc.log.

## 1.23.3
- Discs: the drive is watched all the time (also while music plays), so opening the tray with the button on the drive or swapping the disc is noticed and the new disc loads by itself.
- Discs: albums of another pressing are found again: MusicBrainz and GnuDB near-matches are accepted when the track lengths agree with the disc (unrelated albums are still rejected).

## 1.23.2
- Discs: sharper covers - 1200 px from Cover Art Archive, up to 1200 px from iTunes; covers saved earlier from 500/600 px thumbnails are upgraded automatically when a bigger one exists.

## 1.23.1
- Discs: the disc is now shown in a slim top-loading player: the lid opens, the disc is lowered onto the spindle, the lid closes and the disc spins under smoked glass (fast while reading, slow while playing). Ejecting reverses it. The front display shows the track and time.

## 1.23.0
- Discs: search MusicBrainz, Deezer and iTunes for the right album (pencil next to the title) and pick it; the choice is saved under the disc signature and loaded automatically next time. Manual editing of title, artist, cover and track names; "Forget saved" returns to the automatic lookup.

## 1.22.4
- Discs: exact MusicBrainz disc-ID match only (no more wrong albums from fuzzy matches); GnuDB entries are checked against the disc track offsets.
- Discs: next/previous and seeking no longer fail with MCI 263 (device is re-opened and the play retried; play is serialized); seeking keeps pause state; slider no longer jumps back.
- Discs: a disc inserted after the drive was empty or the tray open starts playing by itself.

## 1.22.3
- Discs: MusicBrainz answered 503 because the app sent two requests back to back (limit: one a second). Requests are now spaced out and retried; when MusicBrainz still has nothing, names come from GnuDB (CDDB) and the cover from the iTunes search.

## 1.22.2
- Discs: MusicBrainz requests identify the app properly (name + project page); when no album is found the reason is shown under the artist line.

## 1.22.1
- Discs (Windows): the drive-status check used the same MCI alias as the playing disc and closed it every 1.5 s, so playback never lasted - fixed (own alias, and no status polling while a disc plays).
- Discs: album lookup also tries a fuzzy match by table of contents; everything the disc code does (TOC, disc id, MusicBrainz answers, MCI / SG_IO errors) is written to disc.log in the cache folder and the last problem is shown under the track list.

## 1.22.0
- Desktop only: new **Discs** tab (before Podcasts) - an audio CD player. Choose the drive when there is more than one, eject / close the tray, play / pause / seek / skip, track list. The disc spins fast while it is being read and slowly while it plays, with the disc print or the album cover as its face (MusicBrainz + Cover Art Archive, best effort). Linux reads the disc itself (cdrom ioctl + SG_IO, needs read access to /dev/sr*), Windows uses MCI. Not tested with a real drive.

## 1.21.2
- Desktop: the pad is ignored while FeedLauncher is minimized or not the active window, so a game started from it keeps full control of the controller.

## 1.21.1
- Desktop: Material ripple / hover state layers are switched off everywhere (they were repainted only partly on Windows - half-lit chips in Settings and elsewhere).

## 1.21.0
- Every game (Steam, ROM, recomp, installed app) can get its own **cover and logo**: long-press a tile > pick from the repositories (libretro, Steam, SteamGridDB, TheGamesDB), paste a URL / path or choose a file. Replaces the ROM-only logo dialog.
- Games tab: the **Recomps** chip now sits right after Steam.
- Console chips are drawn without Material hover / press layers, which should end the partly highlighted chips on Windows.

## 1.20.1
- Desktop (Windows): settings saved to disk only the first time - every later save was silently dropped (File.renameTo does not overwrite on Windows). Fixes Recomps / other preferences not persisting after a restart.

## 1.20.0
- Games tab: new **Recomps** chip - add ports / recompiled games by hand (name, program or app, optional cover); + in the header adds, long-press edits or deletes. Desktop starts a program/AppImage/script, Android starts an installed app.
- Optional **tab labels**: Settings > tab bar > "Tab labels" shows the name under each main tab icon.

## 1.19.8
- Gamepad debug log (FEEDLAUNCHER_PAD_DEBUG=1) also prints where the selection moves and which items exist.

## 1.19.7
- Gamepad: R3 now hides / shows the button-hints strip (the full legend overlay is no longer opened by R3).

## 1.19.6
- Gamepad: the console chips switch the console as soon as the D-pad selection lands on them (no A needed).
- TheGamesDB: retries the title without a trailing version number; earlier misses are searched again.

## 1.19.5
- Covers: optional TheGamesDB API key (ROM settings) - box art and clear logos for Switch, 3DS, Wii, GC, PS2, PSP, DS, Dreamcast, PS1, N64 when libretro has none. SteamGridDB stays as the next fallback.

## 1.19.4
- Games tab: the console chips (and Steam) can be selected with the D-pad / gamepad (A opens, Left/Right scrolls the row).

## 1.19.3
- Games tab speed: switching to the tab no longer rescans the games / ROMs every time (at most once a minute, the refresh button forces it), and ROM covers are kept in memory, so switching consoles shows them instantly; the other consoles' covers are fetched in the background. Fixes the stutter when switching tabs quickly (Retroid Pocket 5).

## 1.19.2
- Desktop: back to the GPU renderer on Windows and X11 (the software renderer introduced in 1.19.1 made the app laggy); only Wayland keeps the software fallback. Games tab: the blur layer / dimming of a tile is only created while its hover effect is visible.

## 1.19.1
- Desktop: **podcasts play without installing anything** - a built-in MP3 player is used when mpv is not found (mpv is still used when installed, and needed for other formats, YouTube / video). Episodes are downloaded first, then played; speed changes the pitch with the built-in player.
- Desktop: software rendering on every platform, fixing partly highlighted tiles / chips on hover (Windows and X11).
- Random wallpaper: creates its folder if missing and shows "No connection - try again" when the download fails.

## 1.19.0
- Wallpaper: **Random wallpaper** button in the clock & wallpaper sheet downloads a random photo from the internet (Picsum, fallback Bing picture of the day) and uses it as the wallpaper (portrait or landscape to match the window).
- Right mouse button on the clock screen opens the wallpaper & clock customisation sheet (desktop).
- New default theme is Clean white; the default wallpaper dimming is 0%. Existing choices are kept.
- Steam logo in the Games tab.
- Switch (and any ROM with no libretro cover): covers now also come from SteamGridDB when an API key is set in Settings -> ROMs (libretro has no Switch thumbnails at all).

## 1.18.2
- Games tab: the platform tabs show the platform's original logo only (no text) - console logos bundled from the "Console logos, professionally redrawn" pack. Arcade and Steam fall back to an icon and name until their logo file (`arcade.png`, `steam.png`) is added.

## 1.18.1
- Games tab: on desktop the Steam games now sit under a chip with the Steam logo, and every console chip shows that platform's icon (RetroArch assets, loaded from the network). The chips are larger (48 dp tall, 16 sp text, bigger icons).

## 1.18.0
- Games tab: **choose a ROM's logo yourself.** Press and hold a ROM tile (long press / hold the mouse button) to open a picker with every logo the repositories offer (libretro logos and titles, SteamGridDB with your key), or paste an image URL / file path, or pick an image file. Reset returns to the automatic one.

## 1.17.9
- ROM logos: second source, SteamGridDB, for games the libretro thumbnails have no logo for (e.g. PSP Need for Speed Carbon). Needs a free API key from steamgriddb.com, pasted in Settings -> ROMs; without a key nothing changes (the game title is shown on hover instead).

## 1.17.8
- Desktop: Steam games in the Games tab now get the same hover effect as ROMs — the cover blurs and the game's logo appears on mouse-over / press / pad selection (logo from Steam's library cache or its image server). Games without a logo show their title over the blurred cover instead.

## 1.17.7
- Fix (Android): Flycast: the launcher tried to hand over a read grant for the system storage address, which Android refuses (SecurityException), so it fell back to the plain path that Flycast cannot read. The address is now sent without a grant (Flycast reads it with its own folder permission).

## 1.17.6
- Fix (Android): Flycast still said "Cannot open CDI file" when the ROM folder in Settings was spelled differently from the real folder (e.g. `ROMs` vs `Roms`). Storage ignores letter case but Flycast's folder permission does not, so the address now uses the folder names exactly as they are on disk.

## 1.17.5
- Fix (Android): Flycast could not open the ROM ("Cannot open CDI file"): it only reads files through Android's storage access (the folder added in its settings). It now gets the system storage document address of the ROM (tree = the console folder, e.g. `Roms/Dreamcast`, matching the content location added in Flycast).

## 1.17.4
- Fix (Android): Flycast showed "Cannot stat file:///…" — it uses the given address as a literal path, so it now gets the bare path (`/storage/emulated/0/...`) without the `file://` prefix.

## 1.17.3
- Fix (Android): Flycast started but showed "Storage access failed: Invalid URI: content://…". Flycast now gets the plain file path of the ROM (needs all-files access, same as FeedLauncher); the content URI is only a last resort.

## 1.17.2
- Fix (Android): Flycast (Dreamcast) failed to start with "Nie udało się uruchomić". The ROM is now sent straight to Flycast's `MainActivity` (no forced MIME type) and, if that is refused, retried with other URI forms (content URI variants, plain file path — `.gdi` / `.cue` try the file path first). The other emulators that are started with a plain "open file" intent get the same retries. Not tested on a device.

## 1.17.1
- Fix (Android): pins in Saved were shown one per row, with huge images, on narrow phones. They are back to at least 2 columns (more only on wide windows).

## 1.17.0
- **Windows version of the desktop app** (Windows 10 / 11, 64-bit): portable zip and MSI installer built by CI. Data goes to `%APPDATA%\FeedLauncher`. XInput gamepad support (same controls as on Linux), Steam library detection (registry / Program Files) and launching, ROM emulators found in their usual Windows install folders (RetroArch cores from its `cores` folder), podcasts and videos through mpv (named-pipe control and embedded video on Windows). See `desktop/README.md`.

## 1.16.3
- ROM tiles go back to the box art (not the in-game screenshot), fitted to the square tile as before; the blur + centred logo on hover / press / pad selection stays.

## 1.16.2
- ROM tiles now show an **in-game screenshot** instead of the box art (the box art has the title printed on it, and the square crop cut it in half). Games without a screenshot in the repository fall back to the box art. The logo + blur on hover / press / pad selection stays.

## 1.16.1
- ROM tiles show the plain box art again; the blur + centred game logo now appears only while you hover a game with the mouse, press it, or select it with the gamepad (smooth fade).

## 1.16.0
- ROM tiles show the **game logo centred on the tile**: the logo (transparent image from the libretro-thumbnails repository) is drawn over the box art, which becomes a blurred, darkened backdrop. Games without a logo in the repository keep the plain box art.

## 1.15.2
- Fix: some ROMs still had no cover (e.g. PSP "Need for Speed - Carbon - Own the City"). The official game lists of both No-Intro and Redump are now used together (PSP and other systems are spelled differently in each), and every candidate name is checked against the cover repository before it is used, so the first one that really has a cover wins. Found covers are remembered, so the check happens once per game.

## 1.15.1
- Fix: ROMs got no cover art unless the file name was an exact No-Intro name. Covers are now looked up by matching the (cleaned-up) file name against the console's official game list from the libretro database (cached for 30 days), so "Super Mario World.sfc" or "Pokemon Emerald.gba" find their box art, and multi-disc games work too. Covers come from the libretro-thumbnails repository on GitHub. Consoles without an official list (Switch, arcade) still try the exact file name.

## 1.15.0
- **ROMs in the Games tab**, split by console. Pick a ROM folder in Settings -> ROMs (put each console's games in a sub folder named after it: snes, gba, ps2, switch, psx, n64, nds, 3ds, gc, wii, genesis, dreamcast, psp, arcade...; loose files are recognised by an unambiguous extension). The Games tab gets a chip per console that has ROMs; tapping a ROM starts it in the console's emulator. Covers are fetched from the libretro thumbnail server when the file name matches (otherwise a console tag is shown).
- **Emulators**: RetroArch (cores) for most consoles; dedicated emulators for 3DS, Switch, PS2, GameCube / Wii (and optional ones for PSP, PS1, Dreamcast, DS). Each console's emulator can be changed in Settings; Android also offers the system app chooser, desktop a custom command (`{rom}` = game file).
- Android: needs "all files access" for the ROM folder (Settings shows a button). Launch recipes for the emulators are best effort. Desktop: native installs and Flatpak are tried.

## 1.14.1
- **Games tab** is now a fixed icon grid: 2 columns in portrait, 4 in landscape (also on desktop, by window shape).
- Desktop: the **Games tab shows cover art** instead of small icons: the tiles stay square and the cover fills them (centre-cropped). Covers come from Steam's local library cache when it has them, otherwise they are fetched from Steam's CDN and cached.

## 1.14.0
- **Gamepad support on Android** (Bluetooth / USB pads, Android TV remotes with a pad layout): the same controls as on the desktop. The D-pad selects the main item of a screen (article, episode, pin, board, recipe, game) with a highlight ring, **A** opens it, **X / Y** run its extra actions, **B** goes back, **LB / RB** switch tabs, the **right stick** scrolls, the **left stick** moves between buttons and controls, **Start** opens settings, **Select** goes Home and **R3** shows the full legend. The on-screen controls strip appears while you use the pad; touching the screen hides the selection ring again. The legend is also in Settings -> Layout.
- Internal: the pad logic (selection, scrolling, button mapping) now lives in shared code used by both the Android app and the desktop app; only reading the device differs.

## 1.13.1
- Fix (Android): with the tab bar at the top it ran into the front camera / notch. Screens now keep their top content below the camera cut-out (plus a small margin) - the status bar is hidden in this app, so the old status-bar padding was zero. Applies to the tab bar and the top bars of Settings, the reader, recipes, the podcast player, the weather screen and the app drawer.

## 1.13.0
- **Weather pill on Home** (under the date): current temperature, condition icon and city. Tapping it opens the **weather screen**, which is reachable only from that pill (it is not a tab): current conditions with feels-like, humidity, wind and rain chance, the next 24 hours, a 7-day forecast, sunrise / sunset, and a °C / °F switch. Without a city the pill reads "Add weather" and the screen asks you to search for one (no location permission needed). Data comes from Open-Meteo (free, no account); it is cached, so Home shows the weather instantly, and refreshed in the background (every 30 minutes).
- **Favorite apps on Home** (Android): round icons in the bottom part of Home, up to 6. Long-press an app in the app drawer to add it to (or remove it from) the favorites; long-press a favorite on Home to remove it or open its info.
- Desktop: the weather works the same; favorites are not shown (there is no app drawer on desktop).

## 1.12.1
- Desktop on **Wayland**: the software renderer is now used by default. Through XWayland the GPU renderer left stale pixels, so hover / press overlays piled up (chips turned dark gray) and a white bar showed through button labels. Set `FEEDLAUNCHER_RENDER_API=OPENGL` to get the GPU renderer back (X11 sessions keep using it by default).

## 1.12.0
- Desktop **gamepad rework**:
  - **D-pad** now selects the main item of a screen: article, podcast episode, saved pin, board, recipe, game or "load older". The selected item gets a highlight ring and the list follows it automatically (it also works in the Feed now).
  - **A** opens the selected item, **X / Y** run its extra actions (Feed: save / mark read, Podcasts: from start / mark played, Saved: boards / remove), **B** goes back.
  - **LB / RB** switch tabs, the **right stick** scrolls, the **left stick** moves between buttons and controls (A presses the focused one). On screens without selectable items (Home, Settings, dialogs) the D-pad moves between buttons as well.
  - **Start** settings, **Select** Home, **L3** fullscreen, **R3** shows the full controls legend.
  - New on-screen **controls legend**: a strip with the buttons that matter right now appears at the bottom whenever you use the pad and fades out; R3 opens the full legend; it is also listed in Settings -> Layout.
- Fullscreen on the pad moved from Y to L3 (F11 still works).
- Fix: the pad layout is now **detected from the kernel** (axis / button codes) instead of assuming an Xbox pad. On DualShock-style pads the R2 trigger used to be read as the right stick, which scrolled the feed to the top non-stop, blocked scrolling and kept the legend on screen; buttons (Start, L3, R3...) were also shifted. Triggers are ignored; D-pad buttons are supported. Force a layout with `FEEDLAUNCHER_PAD_LAYOUT=xbox|ps`, print detection details with `FEEDLAUNCHER_PAD_DEBUG=1`.

## 1.11.0
- Feed: back to the previous card layout (multi-column cards) - the social-style feed from 1.10.0 was reverted.
- Desktop: **fullscreen mode** (F11, Settings -> Layout, or the Y button on a pad).
- Desktop: **gamepad support** through the Linux joystick API: D-pad / left stick to move between items, right stick to scroll, A to activate, B back, LB / RB to switch tabs, Y fullscreen, Start settings, Select Home. See `desktop/README.md`.
- Keyboard / gamepad focus is now clearly visible (ring around the focused button) and only the tab that is on screen takes part in focus navigation.

## 1.10.0
- **Social-style Feed:** one centred timeline column (full width on phones, capped on wide windows); a "stories" row of your sources (ring = unread) above the posts; each post is flat with an avatar, source, "domain - time", a bold title, a big rounded picture, an icon-only action row (read, save, share, mark read) and hairline separators instead of boxed cards.
- **Bigger tab bar** on wide windows (desktop, tablets, landscape): larger icons, pills and bars.
- **Hover / press feedback** is now a plain translucent overlay on every button, replacing the Material ripple that drew a lighter band over buttons on desktop.
- Desktop: a paused video stays paused when mpv has to restart (for example after opening Settings and coming back).

## 1.9.0
- **Wide layouts** for 16:9 desktop windows, tablets and phones in landscape (decided by the window width, so it also reacts to resizing and rotation):
  - Feed, Podcasts and recipe lists flow into several columns; Saved pins and boards use more columns; Games get larger icons.
  - Settings, the reader, recipe details and the full player are centred reading columns instead of stretching across the screen.
  - The tab bar capsule / bar keeps a sensible width; the Home clock scales down in short windows so it always fits.
- Desktop: the app opens in a 16:9 window (1280x720, minimum 900x506).
- Portrait phones keep the single-column layout.

## 1.8.4
- Auto-hide: the tab bar no longer pops up while you scroll a list. Only real pointer movement or a press on the bar / its edge brings it back, and tiny sideways nudges from touchpad scrolling no longer count as swiping between tabs. The right-edge reveal zone sits next to (not on) the scrollbar.

## 1.8.3
- Tab bar "Auto-hide" now works on every tab, not just Home: the bar shows for a moment after you arrive on a tab and while swiping, then hides. Hover or touch the bar's screen edge to bring it back; it stays while the pointer is on it.
- Side panel: tabs other than Home now shrink to make room when the panel is out (Home keeps the full-screen wallpaper with the panel floating over it) and grow back when it hides.
- Top / bottom bars also give their space back to the page when hidden.

## 1.8.2
- Side tab bar (left / right): only the tab panel slides in, floating over the content. The page keeps the full screen width and the white strip is gone.

## 1.8.1
- Clean white: monochrome (near-black) accent instead of blue.
- Clean white: the tab bar is now a floating capsule with a filled pill marking the selected tab (top, bottom and side positions).

## 1.8.0
- New theme **Clean white** (Settings -> Appearance): pure white pages, soft grey cards, crisp blue accent and much rounder corners everywhere (buttons, chips, cards, dialogs and the app's own shapes).
- In the Clean theme the tab bar is always solid: no transparency, no dark gradient and no wallpaper glow over Home or the neighbouring tabs.

## 1.7.0
- New Settings section **Layout**: every tab (Feed, Podcasts, Saved, Games) can be turned on or off and moved earlier/later; Home can only be moved, never turned off.
- Tab bar position and visibility moved from Appearance to Layout.
- The wallpaper edge glow now follows whichever tabs sit next to Home. Turning Podcasts off also stops playback and hides the Home now-playing pill.

## 1.6.0
- New **Games** tab (fifth tab): square icons with the game name underneath, tap to launch.
  - Android: lists installed apps that Android classifies as games.
  - Desktop: lists installed Steam games (native, legacy and Flatpak Steam, all library folders) and launches them through Steam.

## 1.5.0
- Recipes are merged into the Saved tab (the separate Recipes tab is gone; the tab bar has four tabs).
- New board type: **recipe boards**. Create one with "New board" -> Recipes, then paste recipe URLs into it to import them. Article boards work as before.
- Existing recipes are moved into a default "Recipes" board automatically. Board type and a recipe's board are included in backups and WebDAV sync (database upgraded to v2).

## 1.4.0
- Settings rebuilt into sections: Sync (RSS login, WebDAV login, backup), Appearance (theme, tab bar position and visibility), Defaults (default launcher, Android only), RSS (folders & subscriptions) and Playback (YouTube on/off).
- The settings button moved into the clock & wallpaper customization sheet and is now a labelled gear (the hamburger on Home is gone).
- New: tab bar position (top, bottom, left, right) and tab bar visibility (always show, auto-hide, always hide).
- New: switch to turn YouTube support off (hides YouTube channels, search and video playback).

## 1.3.3
- Desktop: video no longer restarts when switching tabs or opening menus (the video surface is shrunk instead of removed).
- Desktop: fixed the pause button of the now-playing widget for videos.
- Desktop: removed the "Default launcher" option from the menu.

## 1.3.2
- Desktop: YouTube video plays inside the now-playing widget on the Podcasts tab (no separate window, no separate player screen); other tabs keep the audio going.
- Desktop: scrollbars on all long lists and screens (Feed, Podcasts, Recipes, Saved, Settings menu, Reader, recipe and player pages).
- Desktop: scroll with Up / Down / Page Up / Page Down.

## 1.3.1
- Desktop: scrollbar in the Feed list.
- Desktop: YouTube video now plays inside the app window (mpv embedded) instead of a separate window; minimizing keeps the audio playing.
- Desktop: fixed the bundled Java runtime (java.sql etc.) so the packaged app starts.

## 1.3.0
- New: Linux desktop version (Compose Multiplatform) sharing the Android code: Home clock & wallpapers, Feed, Podcasts & YouTube, Recipes, Saved. No app drawer. See `desktop/README.md`.
- Android: no functional changes (code split to share it with desktop).

## 1.2.1
- Removed the bottom player bar; the now-playing widget lives only in the Podcasts tab.
- Home: now-playing pill under the date; tapping it opens the Podcasts tab.

## 1.2.0
- Podcasts: now-playing widget at the top of the tab (replaces the search bar), shared by podcasts and YouTube.
- YouTube: the video keeps playing when you leave the player screen (minimize to the widget / bottom bar).
- YouTube: optional Google sign-in so watched videos are saved to your YouTube history.

## 1.1.0
- Podcasts: unified YouTube and podcast player UI (shared controls, seek bar, description).
- Podcasts: YouTube playback now remembers position and marks episodes as played.
- Podcasts: "From start" button on episode cards.
- Podcasts: removed the search bar; added an "Add" button in "Your channels".
- Launcher: status bar is hidden everywhere (along with the navigation bar).

## 1.0.0
- Initial release.
