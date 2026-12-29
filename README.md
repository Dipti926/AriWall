# AriWall

A personal-use native Android wallpaper app built with **Kotlin**, **Jetpack Compose**, and **Material 3 Expressive** design principles. AriWall syncs wallpapers directly from any public shared Google Photos album link, caches them locally for instant launch, and lets you preview, favorite, apply, download in original quality, and share cleanly.

## Features

- **Google Photos Shared Album Sync (`data/`)**
  - Preconfigured with default shared album `https://photos.app.goo.gl/gQRQUw3ctSGZKsLP8` (editable in Settings).
  - Follows HTTP redirects with a desktop browser `User-Agent` header via OkHttp on `Dispatchers.IO`.
  - Parses `AF_initDataCallback` blocks with a bracket-balanced JSON extractor (plus `<script>` regex fallback) to extract clean `lh3.googleusercontent.com/pw/...` URLs, dimensions, timestamps, and album titles while filtering out avatars, icons, and duplicates.
  - Derives `=w600` thumbnails for fast scrolling and `=s0` originals for full-resolution preview, download, apply, and share.
  - Local Room persistence opens instantly with cached items and preserves favorites across re-syncs.
  - Automatic debounced album re-fetch on HTTP `403`/`404` (expired Google Photos URLs).

- **Material 3 Expressive Dark-First UI (`ui/`)**
  - Obsidian dark background (`#0C0C0F`), elevated tonal surface containers, luminous periwinkle/cyan/rose accents, and an optional **Dynamic Color (Material You)** toggle on Android 12+.
  - `24dp`–`28dp` rounded wallpaper cards, pill buttons, floating bottom action bars, spring press/scale animations, shared-element navigation transitions, and haptic feedback.
  - Collapsing `LargeTopAppBar` with total wallpaper count pill and quick sync button.
  - 2-column vertical staggered grid with `PullToRefreshBox`, shimmer loading placeholders, subtle bottom gradients, floating Favorite hearts, and `All` | `Portrait` | `Recent` filter pills.
  - Floating bottom navigation pill across **Wallpapers**, **Favorites**, and **Settings**.

- **Fullscreen Preview & Actions**
  - Loads full-resolution `=s0` images with progress ring, pinch-to-zoom (`1x–5x`), bounded panning, double-tap zoom toggle, and single-tap chrome/system-bar toggle.
  - Displays a compact **resolution & file size pill** (e.g., `2160 × 3840 • 4.2 MB`) once loaded.
  - Floating Expressive Action Bar:
    1. **Set Wallpaper** — modal bottom sheet for **Home Screen**, **Lock Screen**, or **Both** using OOM-safe `WallpaperManager` stream/downsampled bitmap handling on `Dispatchers.IO`.
    2. **Download** — saves raw `=s0` bytes (no re-compression) via `MediaStore.Images.Media` to `Pictures/AlbumWalls`.
    3. **Share** — copies raw `=s0` file to cache and shares via `FileProvider` `content://` URI (`ACTION_SEND`, `FLAG_GRANT_READ_URI_PERMISSION`).
    4. **Favorite** — toggles saved state in Room with spring bounce feedback.

- **Settings**
  - Edit shared Google Photos album URL with **Test & Sync Album** status, count, and last synced timestamp (plus **Default** reset).
  - Toggle **Dynamic Color (Material You)** vs. Default Dark Expressive palette.
  - Displays gallery download directory (`Pictures/AlbumWalls`).
  - **Clear Cache** action with live disk cache readout.

## Architecture

Clean MVVM + Use Cases structure under `com.dipti.ariwall`:

- `data/` — OkHttp scraper & HTML parser, Room DB, DataStore preferences, dual Coil 3 image loaders, raw original cache, `MediaStoreSaver`, `WallpaperShareHelper`, `WallpaperApplier`.
- `domain/` — Immutable models (`Wallpaper`, `WallpaperFilter`, `WallpaperTarget`, `AlbumSyncResult`, `OriginalImageInfo`, `UserSettings`), repository contract, and use cases.
- `ui/` — Material 3 Expressive theme, shared components, floating nav pill, `Home`, `Favorites`, `Preview`, and `Settings` screens & ViewModels.
- `di/` — Lightweight `AppContainer` wired from `AriWallApplication`.

## Permissions

Minimal Scoped Storage manifest (`minSdk = 29`, `targetSdk = 35`):
- `android.permission.INTERNET`
- `android.permission.SET_WALLPAPER`

Zero legacy storage permissions required. Sharing uses `androidx.core.content.FileProvider` (`${applicationId}.fileprovider`).

## Building

Requires **JDK 17+** (tested with OpenJDK 21) and **Android SDK 35**.

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build R8-optimized release APK
./gradlew assembleRelease
```

### Custom Release Signing (Optional)

By default, `assembleRelease` falls back to debug signing so personal APKs remain immediately sideloadable without committing private keys. To sign with your own keystore, export:

```bash
export ARIWALL_KEYSTORE_PATH=/path/to/release.keystore
export ARIWALL_KEYSTORE_PASSWORD=...
export ARIWALL_KEY_ALIAS=...
export ARIWALL_KEY_PASSWORD=...
./gradlew assembleRelease
```

Or define `storeFile`, `storePassword`, `keyAlias`, and `keyPassword` in a local git-ignored `keystore.properties` file.
