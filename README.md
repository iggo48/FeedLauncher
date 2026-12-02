# FeedLauncher

A minimalist, self-hosted **Android Home Launcher & Content Hub** built with Kotlin and Jetpack Compose.

FeedLauncher brings your **Home screen**, **FreshRSS feeds**, **Podcasts & YouTube channels**, **Recipes**, and **Pinterest-style Saved Boards** into a single distraction-free swipeable workspace — powered by a local **SQLite** database and optional two-way **WebDAV** sync.

---

## Features

- **Home Launcher & App Drawer** — Full-screen customizable clock (Stacked, Digital, Analog), procedural & custom gallery wallpapers with directional ambient edge glow on adjacent tabs, swipe-up app drawer with instant search, and pure black **AMOLED**, Dark, Light, and **Material You** themes.
- **Clean FreshRSS Reader** — Connects directly to your self-hosted FreshRSS server via the Google Reader API (`/api/greader.php`) over LAN HTTP, Tailscale, or HTTPS. Includes full-article extraction, folder/category management, unread filter, and custom subscription ordering.
- **Podcasts & YouTube Hub** — Search podcasts (iTunes directory) and YouTube channels by name or paste any RSS/YouTube URL. Includes an in-app background audio player (with lock-screen media controls, playback speed, and position resume) and an in-app YouTube player.
- **Offline Recipe Scraper** — Paste any recipe URL (Schema.org JSON-LD, microdata, food blogs) to extract ingredients with an interactive checklist and step-by-step instructions stored offline.
- **Saved Boards** — Pin RSS articles or links shared from other apps into visual, Pinterest-style masonry boards.
- **Local SQLite + WebDAV Sync** — Non-RSS data (recipes, boards, saved links, podcast channels, playback progress, clock settings, and your custom wallpaper) is stored locally in SQLite (`feedlauncher.db`) and synced across devices via standard WebDAV (Nextcloud, Synology, `rclone`, `dufs`, etc.). Your FreshRSS instance stays completely clean.
- **Multi-language Support** — Available in **English** (default) and **Polish**, with Android 13+ per-app language selection.

---

## Quick Start

### 1. Connect FreshRSS
1. In your FreshRSS web UI, enable API access under **Configuration → Authentication → Allow API access**.
2. Set an API password under **Profile → API Management**.
3. Open FeedLauncher and enter your server URL (e.g. `http://192.168.1.50` or your Tailscale/HTTPS URL), username, and API password — or tap **Try Demo Mode** to explore offline.

### 2. Optional: Set up WebDAV Sync
WebDAV sync keeps your podcasts, recipes, boards, clock settings, and custom wallpaper synchronized and safe across reinstalls.

You can use **any existing WebDAV endpoint** (such as Nextcloud, OwnCloud, or a NAS), or spin up a lightweight server on your homelab:

#### Option A: `rclone` on an existing LXC / Linux server
```bash
apt update && apt install -y rclone
mkdir -p /var/lib/feedlauncher-sync
rclone serve webdav /var/lib/feedlauncher-sync --addr :5005 --user YOUR_USER --pass YOUR_PASS
```

#### Option B: Docker (`dufs`)
```yaml
services:
  feedlauncher-sync:
    image: sigoden/dufs:latest
    restart: unless-stopped
    ports:
      - "5005:5000"
    volumes:
      - ./feedlauncher-data:/data
    command: /data -A -a YOUR_USER:YOUR_PASS@/:rw
```

Then in FeedLauncher, tap the Home wallpaper → open **Menu (☰)** → **WebDAV Sync → Configure**, enter your URL (`http://YOUR_SERVER_IP:5005`), username, and password, and tap **Save & sync**.

---

## Building from Source

Requirements: **JDK 17** and **Android SDK (API 35)**.

```bash
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
./gradlew installDebug
```

### Building a Signed Release APK
Create a `keystore.properties` file in the project root (ignored by Git):

```properties
storeFile=feedlauncher-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=feedlauncher
keyPassword=YOUR_KEY_PASSWORD
```

Then run:
```bash
./gradlew assembleRelease
```
The signed APK will be generated at `app/build/outputs/apk/release/app-release.apk`.

---

## Desktop (Linux)

A desktop version for Linux lives in [`desktop/`](desktop/README.md) (Compose Multiplatform, shares code with the Android app).

---

## Contributing Translations

FeedLauncher uses standard Android XML string resources:
- Default (English): `app/src/main/res/values/strings.xml`
- Polish: `app/src/main/res/values-pl/strings.xml`

To add a new language:
1. Copy `app/src/main/res/values/strings.xml` to `app/src/main/res/values-<lang>/strings.xml` (e.g. `values-de`, `values-es`, `values-fr`).
2. Translate the string values while keeping format placeholders (`%1$s`, `%1$d`) intact.
3. Add `<locale android:name="<lang>" />` to `app/src/main/res/xml/locales_config.xml`.
4. Open a Pull Request!

---

## License

Released under the [MIT License](LICENSE).
