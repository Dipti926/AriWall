# AriWall

A personal-use native Android wallpaper app built with **Kotlin**, **Jetpack Compose**, and **Material 3 Expressive** design principles. AriWall syncs wallpapers concurrently from multiple shared Google Photos albums, caches them locally for instant launch, lets you search by keywords & resolution, and supports favorites, original-quality apply, download, and sharing.

## Features

- **Multi-Album Google Photos Sync (`data/`)**
  - Preconfigured with two public shared Google Photos albums (both editable in Settings):
    - **Visual Vibes:** `https://photos.app.goo.gl/gQRQUw3ctSGZKsLP8`
    - **D O M Â:** `https://goo.gl/photos/eL5Fqb7Q5LhEk3eR9`
  - Follows all HTTP redirects (including legacy `goo.gl/photos/...` links and HTML meta-refresh fallbacks) with a desktop browser `User-Agent` header via OkHttp on `Dispatchers.IO`.
  - Parses `AF_initDataCallback` blocks with a bracket-balanced JSON extractor (plus `<script>` regex and `<img alt>` fallback) to extract clean `lh3.googleusercontent.com/pw/...` URLs, dimensions, computed resolution labels (`4K`, `2K / QHD`, `FHD`, `HD`), timestamps, captions, and album titles while filtering out avatars, icons, and duplicates.
  - Fetches enabled albums **concurrently** (`async`/`awaitAll`) with partial-failure isolation: if one album fails, other albums update normally and cached wallpapers remain intact.
  - Deduplicates wallpapers by clean `baseUrl` across all albums.
  - Room v2 persistence (`wallpapers` + `wallpaper_albums` tables) with favorite-preserving `MIGRATION_1_2` from `v1.0.0`.
  - Automatic debounced album re-fetch on HTTP `403`/`404` (expired Google Photos URLs).

- **Instant Keyword Search & Resolution Filtering**
  - Pill-shaped Material 3 Expressive **Search Bar** with debounced local filtering and animated clear (`X`) action.
  - Matches album name, extracted title/caption/filename (including `Content-Disposition` filename fallback once previewed), dimension strings (`2160x3840`), orientation tags (`portrait`, `vertical`, `landscape`, `wide`, `square`), and resolution tags (`4k`, `uhd`, `2k`, `qhd`, `1440p`, `fhd`, `1080p`, `hd`).
  - Horizontally scrollable **Album Filter Chips** (`All Albums` + each enabled album with editable name and count).
  - Horizontally scrollable **Resolution Filter Chips** (`All`, `4K+`, `2K / QHD`, `Full HD`, `Portrait Only`).
  - All filters combine seamlessly with **AND logic**, plus a quick newest-first sort toggle in the top bar.

- **Material 3 Expressive Dark-First UI & Adaptive Icon (`ui/`)**
  - Obsidian dark background (`#0C0C0F`), elevated tonal surface containers, luminous periwinkle/cyan/rose accents, and an optional **Dynamic Color (Material You)** toggle on Android 12+.
  - `24dp`–`28dp` rounded wallpaper cards with translucent resolution micro-badges (`4K`, `2K`, `FHD`), shimmer placeholders, spring press/scale animations, shared-element transitions into preview, and haptic feedback.
  - Crisp Android **Adaptive + Monochrome** launcher icon (`ic_launcher`, `ic_launcher_round`, Android 13+ themed icon layer) featuring a geometric stylized **"A"** mountain emblem with glowing moon/sun orb on a navy-to-violet gradient.
  - Floating bottom navigation pill across **Wallpapers**, **Favorites**, and **Settings**.

- **Fullscreen Preview & Media Actions**
  - Loads full-resolution `=s0` images with progress ring, LRU cache cap, `403`/`404` auto-retry, and `4096 × 4096` display decode cap to prevent OpenGL texture crashes while keeping raw bytes untouched on disk.
  - Persists missing image dimensions and optional `Content-Disposition` filename back into Room on load.
  - Pinch-to-zoom (`1x–5x`), bounded panning, double-tap zoom toggle, and single-tap chrome/system-bar toggle.
  - Floating Expressive Action Bar:
    1. **Set Wallpaper** — modal bottom sheet for **Home Screen**, **Lock Screen**, or **Both** using OOM-safe `WallpaperManager` stream/downsampled bitmap handling on `Dispatchers.IO`.
    2. **Download** — saves raw `=s0` bytes (no re-compression) via `MediaStore.Images.Media` to `Pictures/AlbumWalls`.
    3. **Share** — copies raw `=s0` file to cache and shares via `FileProvider` `content://` URI (`ACTION_SEND`, `FLAG_GRANT_READ_URI_PERMISSION`).
    4. **Favorite** — toggles saved state in Room with spring bounce feedback.

- **Settings — Albums Manager**
  - View all albums with item count, sync timestamp, and error indicators.
  - Toggle albums on/off, rename or edit URLs, add new shared album links, and remove custom albums.
  - Single **Refresh All Albums** button showing live multi-album sync results.
  - Dynamic Color (Material You) switch, `Pictures/AlbumWalls` folder display, and **Clear Cache** with live disk cache readout.

## Architecture

Clean MVVM + Use Cases structure under `com.dipti.ariwall`:

- `data/` — OkHttp multi-album scraper & HTML parser, Room v2 DB (`MIGRATION_1_2`), DataStore preferences, dual Coil 3 image loaders, raw original cache, `MediaStoreSaver`, `WallpaperShareHelper`, `WallpaperApplier`.
- `domain/` — Immutable models (`Wallpaper`, `WallpaperAlbum`, `ResolutionFilter`, `WallpaperFilter`, `WallpaperTarget`, `AlbumSyncResult`, `MultiAlbumSyncResult`, `OriginalImageInfo`, `UserSettings`), repository contract, and use cases.
- `ui/` — Material 3 theme, expressive search/filter/card components, floating nav pill, `Home`, `Favorites`, `Preview`, and `Settings` screens & ViewModels.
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
