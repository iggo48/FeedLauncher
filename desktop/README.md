# FeedLauncher Desktop (Linux)

The desktop version of FeedLauncher, built with Compose Multiplatform. It reuses the Android app's code
(`../app/src/main/java`) through a thin compatibility layer in `src/main/kotlin`, so features stay in sync:

- **Home:** clock + wallpapers (no app drawer on desktop)
- **Feed:** FreshRSS reader (Google Reader API), full-article extraction
- **Podcasts & YouTube:** channels, episodes, resume, "From start", now-playing widget
- **Recipes** and **Saved boards**
- Local SQLite database and optional WebDAV sync (same format as the Android app)

## Requirements

- Java 17+ (`jre17-openjdk` or newer)
- Podcasts (MP3) play out of the box with the built-in player. Optional, for other audio formats, speed without pitch change and video: `mpv` (audio and video) and `yt-dlp` (YouTube):

```bash
sudo pacman -S mpv yt-dlp
```

Podcasts play through an `mpv` process; YouTube videos open in an `mpv` window and are controlled from the app.

## Run / build

```bash
cd desktop
../gradlew run                          # run from source
../gradlew packageUberJarForCurrentOS   # single jar: build/compose/jars/feedlauncher-linux-x64-<version>.jar
../gradlew createDistributable          # app folder with bundled runtime: build/compose/binaries/main/app/feedlauncher
```

Run the jar with `java -jar feedlauncher-linux-x64-<version>.jar`.

On Arch you can build a package from `packaging/arch/PKGBUILD` (`makepkg -si`).

## Data location

`~/.local/share/feedlauncher` (database, settings, wallpaper) and `~/.cache/feedlauncher`.

## Keys

- `Esc` works as the Android "Back" button.
- `F11` toggles fullscreen (also in Settings -> Layout).
- `Up` / `Down` / `Page Up` / `Page Down` scroll the visible list; `Tab` / `Shift+Tab` and `Enter` navigate and activate.

## Windows

The same app runs on Windows 10 / 11 (64-bit). CI builds it on every push: **FeedLauncher-Desktop-Windows-portable** (zip, unpack and run `feedlauncher.exe`; the Java runtime is bundled) and **FeedLauncher-Desktop-Windows-installer** (MSI). Data lives in `%APPDATA%\FeedLauncher`, the cache in `%LOCALAPPDATA%\FeedLauncher\Cache`.

- **Gamepad**: XInput pads (Xbox 360 / One / Series, or any pad presented as one through Steam Input / DS4Windows). Same controls as on Linux (table below).
- **Games**: Steam games are found through the registry / `Program Files (x86)\Steam` and started through the `steam://` protocol.
- **ROMs**: default folder `%USERPROFILE%\ROMs`. RetroArch is looked up on the PATH and in `Program Files\RetroArch-Win64`; cores are read from its `cores` folder (`<core>_libretro.dll`). Dolphin, PCSX2, Azahar, Eden / Yuzu, PPSSPP, DuckStation, Flycast and melonDS are looked up on the PATH and in their usual `Program Files` / `%LOCALAPPDATA%\Programs` folders; for anything else use the "Custom command" emulator in Settings.
- **Podcasts / YouTube** need [mpv](https://mpv.io) (and yt-dlp for YouTube) on the PATH: `winget install mpv yt-dlp`.
- Known gaps: DualShock / DualSense pads need DS4Windows or Steam Input (no XInput otherwise).

## Rendering

The app uses Skia's software renderer on every platform (the GPU renderers glitch: hover overlays that are only partly drawn, dark overlays and white bars on buttons / chips). Set `FEEDLAUNCHER_RENDER_API=OPENGL` (Linux) or `DIRECT3D` (Windows) to force the GPU renderer, or `SKIKO_RENDER_API=...` for any other Skiko API.

## Gamepad

Any gamepad that Linux exposes as `/dev/input/js*` works (set `FEEDLAUNCHER_JOYSTICK_DEVICE` to use another device):

| Control | Action |
| --- | --- |
| D-pad | select the main item: article, episode, pin, board, recipe, game (highlight ring, the list follows). On screens without such items (Home, Settings, dialogs) it moves between buttons |
| A | open / play the selected item (or press the focused button) |
| X / Y | extra actions of the selected item - shown in the legend (Feed: save / mark read, Podcasts: from start / mark played, Saved: boards / remove) |
| B | back |
| LB / RB | previous / next tab |
| Right stick | scroll |
| Left stick | move between buttons and controls (Tab / Shift+Tab) |
| Start | Settings |
| Select / Back | Home tab |
| L3 (left stick click) | toggle fullscreen |
| R3 (right stick click) | show / hide the full controls legend |

The pad layout (Xbox, DualShock...) is detected automatically; if a button is wrong, run with `FEEDLAUNCHER_PAD_DEBUG=1` to see what was detected, or force `FEEDLAUNCHER_PAD_LAYOUT=xbox` / `ps`.

A strip with the controls that matter right now appears at the bottom whenever you use the pad; the full legend is also in Settings -> Layout.

## Not included (compared to Android)

- App drawer (and with it the favorite apps row on Home)
- Google sign-in for YouTube history (YouTube plays via `mpv` / `yt-dlp`, which can use your browser cookies if you configure yt-dlp)
- Lock-screen / notification media controls
