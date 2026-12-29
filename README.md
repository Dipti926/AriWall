# AriWall

A personal-use native Android wallpaper app built with **Kotlin**, **Jetpack Compose**, and **Material 3 Expressive** design principles. AriWall syncs wallpapers concurrently from multiple shared Google Photos albums, automatically categorizes them on-device, checks for updates periodically only while open in the foreground, delivers True OLED battery-friendly dark mode, and supports instant keyword/resolution search, favorites, original-quality (`=s0`) apply, download, and sharing.

## Features

- **3 Preconfigured Google Photos Albums & Persistent Source Switcher**
  - **Visual Vibes:** `https://photos.app.goo.gl/gQRQUw3ctSGZKsLP8` (300 portrait items)
  - **D O M Â:** `https://goo.gl/photos/eL5Fqb7Q5LhEk3eR9` (300 items)
  - **Wallpaper Zone:** `https://photos.app.goo.gl/1rM89NyrsVxUTjCv2` (300 items — portrait, widescreen/landscape & square)
  - Follows all HTTP redirects (including legacy `goo.gl/photos/...` links and HTML meta-refresh fallback) with a desktop `User-Agent` header.
  - Fetches enabled albums **concurrently** (`async`/`awaitAll`) with partial-failure isolation and cross-album `baseUrl` deduplication.
  - Compact pill-shaped **Source Switcher** (`All Sources` or any album) persisted in DataStore across launches and synchronized between **Explore**, **Categories**, and **Category Detail**.
  - **Settings → Albums Manager** lists all albums with item count, sync status, enable/disable switch, rename/edit dialog, add/remove custom albums, and **Refresh All Albums**.

- **Foreground-Only Periodic Wallpaper Auto-Sync**
  - Driven by `ForegroundAutoSyncController` inside `MainActivity`'s `repeatOnLifecycle(Lifecycle.State.STARTED)`: automatically checks enabled albums for newly added wallpapers while AriWall is open and **immediately cancels on `ON_STOP`** (zero background polling or WorkManager wakeups).
  - Configurable interval in **Settings → Foreground Auto-Sync**: `Off` | `5m` | `15m` (default) | `30m` | `60m`.
  - Backs off cleanly for the full interval on offline/transient failures and displays a subtle non-intrusive Snackbar only when new wallpapers are discovered.

- **Categories View & Smart On-Device Categorization**
  - Dedicated **Categories** tab displaying large `28dp` visual preview cards with count badges (plus a hero card when odd count).
  - Classifies wallpapers locally on-device using metadata/captions/alt-text, dimensions, aspect ratio, resolution, and throttled cached-thumbnail luminance analysis (**AMOLED & Dark**, **4K & Ultra HD**, **Minimal & Abstract**, **Nature & Landscapes**, **Architecture & Urban**, **Space & Sci-Fi**, **Portrait**, **Widescreen & Landscape**, and **General Collection** fallback).

- **Instant Keyword Search & Resolution Filtering**
  - Collapsible pill-shaped **Search Bar** (`150ms` debounced local filtering, clear `X` icon) matching album names, titles/captions, categories, dimensions (`WxH`), orientation tags, and resolution tags (`4k`, `uhd`, `2k`, `qhd`, `1440p`, `fhd`, `1080p`, `hd`).
  - Resolution filter chips (`All`, `4K+`, `2K / QHD`, `Full HD`, `Portrait Only`) combined with AND logic.

- **Material 3 Expressive UI, Adaptive Icon & Battery Optimizations**
  - **True OLED Dark Mode** (`#000000` pure black default, toggleable in Settings to Obsidian `#0C0C0F`) + optional Android 12+ **Dynamic Color (Material You)**.
  - 4-tab floating bottom navigation pill (**Explore** | **Categories** | **Favorites** | **Settings**), `24dp`–`28dp` cards, resolution micro-badges, haptic feedback, and Adaptive + Monochrome stylized **"A"** mountain launcher icon.
  - GPU-backed hardware bitmaps (`allowHardware(true)`) on thumbnails, fast-scroll shimmer/crossfade throttling, and throttled `24×24` disk-cache-only palette analysis (`Semaphore(2)`, cancelled on `onStop()`).

- **Fullscreen Preview, Wallpaper Apply, Download & Share**
  - Pinch-to-zoom (`1x–5x`), bounded pan, double-tap zoom toggle, single-tap chrome/system bar toggle, and resolution & file size pill.
  - **Set Wallpaper** (Home / Lock / Both, OOM-safe `WallpaperManager`), **Download** (raw `=s0` to `Pictures/AlbumWalls` via `MediaStore`), **Share** (raw `=s0` via `FileProvider` `content://` URI), and **Favorite** (Room-backed).

## Common Release Keystore (In-Place Upgrades)

Starting with **`v1.3.0`**, every official release APK built by GitHub Actions and local builds is signed with the **same persistent PKCS12 release keystore** (`CN=AriWall, OU=Personal, O=Dipti926, L=India, C=IN`, SHA-256 `6B:56:4C:C5:AE:B4:0B:DF:F4:57:85:F1:BC:F9:C7:C6:E0:AA:F6:28:26:A6:4A:A7:FC:BD:03:F2:D4:A3:8B:63`, valid until May 2054).

- Upgrading from older debug-signed builds (`<= v1.2.0`) requires a **one-time uninstall** before installing `v1.3.0`.
- Every subsequent release (`>= v1.3.0`) installs **directly over** the previous version preserving all Favorites, album settings, and cache.
- Private keystore material is **never committed to Git**. GitHub Actions reads these repository secrets:
  - `ARIWALL_KEYSTORE_BASE64`
  - `ARIWALL_KEYSTORE_PASSWORD`
  - `ARIWALL_KEY_ALIAS`
  - `ARIWALL_KEY_PASSWORD`
- CI builds enforce release signing (`ARIWALL_REQUIRE_RELEASE_SIGNING=true`) and verify the APK certificate fingerprint before uploading assets.
- For local release builds, copy `keystore.properties.example` to git-ignored `keystore.properties` and fill in your local keystore path & credentials (or export the `ARIWALL_*` env vars).

## Architecture & Permissions

Clean MVVM + Use Cases under `com.dipti.ariwall` (`data/`, `domain/`, `ui/`, `di/`), Room v3 DB with `MIGRATION_1_2` and `MIGRATION_2_3`.

Minimal Scoped Storage manifest (`minSdk = 29`, `targetSdk = 35`):
- `android.permission.INTERNET`
- `android.permission.SET_WALLPAPER`

Zero legacy storage permissions required. Sharing uses `androidx.core.content.FileProvider` (`${applicationId}.fileprovider`).

## Building

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
```
