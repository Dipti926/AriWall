# AriWall

A personal-use native Android wallpaper app built with **Kotlin**, **Jetpack Compose**, and **Material 3 Expressive** design principles. AriWall syncs wallpapers concurrently from multiple shared Google Photos albums, automatically categorizes them on-device, delivers True OLED battery-friendly dark mode, and supports instant keyword/resolution search, favorites, original-quality (`=s0`) apply, download, and sharing.

## Features

- **3 Preconfigured Google Photos Albums & Persistent Source Switcher**
  - **Visual Vibes:** `https://photos.app.goo.gl/gQRQUw3ctSGZKsLP8` (300 portrait items)
  - **D O M Â:** `https://goo.gl/photos/eL5Fqb7Q5LhEk3eR9` (300 items)
  - **Wallpaper Zone:** `https://photos.app.goo.gl/1rM89NyrsVxUTjCv2` (300 items — portrait, widescreen/landscape & square)
  - Follows all HTTP redirects (including legacy `goo.gl/photos/...` links and HTML meta-refresh fallback) with a desktop `User-Agent` header.
  - Fetches enabled albums **concurrently** (`async`/`awaitAll`) with partial-failure isolation and cross-album `baseUrl` deduplication.
  - Compact pill-shaped **Source Switcher** (`All Sources` or any album) persisted in DataStore across launches and synchronized between **Explore**, **Categories**, and **Category Detail**.
  - **Settings → Albums Manager** lists all albums with item count, sync status, enable/disable switch, rename/edit dialog, add/remove custom albums, and **Refresh All Albums**.

- **Categories View & Smart On-Device Categorization**
  - Dedicated **Categories** tab displaying large `28dp` visual preview cards with count badges (plus a hero card when odd count).
  - Classifies wallpapers locally on-device using metadata/captions/alt-text, dimensions, aspect ratio, resolution, and throttled cached-thumbnail luminance analysis:
    - **AMOLED & Dark**, **4K & Ultra HD**, **Minimal & Abstract**, **Nature & Landscapes**, **Architecture & Urban**, **Space & Sci-Fi**, **Portrait**, **Widescreen & Landscape**, and **General Collection** fallback.
  - Tapping a category opens a filtered 2-column staggered grid supporting the Source Switcher, Keyword Search, Resolution Filter chips, and newest-first sort toggle.

- **Instant Keyword Search & Resolution Filtering**
  - Collapsible pill-shaped **Search Bar** (`150ms` debounced local filtering, clear `X` icon) accessible from the top bar search button.
  - Matches album names, titles/captions, category names, dimensions (`WxH`), orientation tags (`portrait`, `landscape`, `vertical`, `widescreen`), and resolution tags (`4k`, `uhd`, `2k`, `qhd`, `1440p`, `fhd`, `1080p`, `hd`).
  - Resolution filter chips (`All`, `4K+`, `2K / QHD`, `Full HD`, `Portrait Only`) combined with AND logic.

- **Material 3 Expressive UI & 4-Tab Floating Navigation Pill**
  - **True OLED Dark Mode** (`#000000` pure black default, toggleable in Settings to Obsidian `#0C0C0F`) + optional Android 12+ **Dynamic Color (Material You)** toggle.
  - 4-tab floating bottom navigation pill: **Explore** | **Categories** | **Favorites** | **Settings**.
  - `24dp`–`28dp` rounded cards, translucent resolution micro-badges (`4K`, `2K`, `FHD`), spring press animations, shared-element transitions into fullscreen preview, haptic feedback, and a crisp Adaptive + Monochrome stylized **"A"** mountain launcher icon.

- **Battery-Friendly Optimizations**
  - **Smart sync throttling:** No continuous background polling — syncs on manual pull-to-refresh, "Refresh All", HTTP `403`/`404` expiry, or at most once per 24h on launch when stale or an enabled album has never synced.
  - **Lightweight grid decoding:** Uses `=w600` thumbnails with GPU-backed hardware bitmaps (`allowHardware(true)`), pauses shimmer/crossfade overhead during fast scrolling, and fetches `=s0` originals only for fullscreen preview, download, wallpaper apply, or share.
  - **Throttled palette analysis:** Computes AMOLED darkness scores on `Dispatchers.Default` (`Semaphore(2)`) from tiny `24×24` software bitmaps read strictly from already-cached disk thumbnails (zero re-downloads), cancelling pending work in `onStop()`.
  - **True OLED black default:** Eliminates full-screen gradient background overdraw on OLED displays when enabled.

- **Fullscreen Preview, Wallpaper Apply, Download & Share**
  - Pinch-to-zoom (`1x–5x`), bounded pan, double-tap zoom toggle, single-tap chrome/system bar toggle, and compact resolution & file size pill.
  - Backfills missing dimensions and optional `Content-Disposition` filename titles into Room when loaded.
  - Floating Action Bar: **Set Wallpaper** (Home / Lock / Both, OOM-safe `WallpaperManager`), **Download** (raw `=s0` to `Pictures/AlbumWalls` via `MediaStore`), **Share** (raw `=s0` via `FileProvider` `content://` URI), and **Favorite** (Room-backed).

## Architecture & Permissions

Clean MVVM + Use Cases under `com.dipti.ariwall` (`data/`, `domain/`, `ui/`, `di/`), Room v3 DB with `MIGRATION_1_2` and `MIGRATION_2_3` preserving Favorites and darkness scores across updates.

Minimal Scoped Storage manifest (`minSdk = 29`, `targetSdk = 35`):
- `android.permission.INTERNET`
- `android.permission.SET_WALLPAPER`

Zero legacy storage permissions required. Sharing uses `androidx.core.content.FileProvider` (`${applicationId}.fileprovider`).

## Building

Requires **JDK 17+** (tested with OpenJDK 21) and **Android SDK 35**.

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
```

For optional custom release signing, export `ARIWALL_KEYSTORE_PATH`, `ARIWALL_KEYSTORE_PASSWORD`, `ARIWALL_KEY_ALIAS`, and `ARIWALL_KEY_PASSWORD` (or place them in a local git-ignored `keystore.properties`).
