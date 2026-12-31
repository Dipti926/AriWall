# Changelog

All notable changes to **AriWall** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [2.0.1] - 2026-12-31

### Changed
- **Single Universal Signed Release APK (No Debug Builds)**
  - Updated the GitHub Actions release workflow (`.github/workflows/release.yml`) to build, verify, and attach **only one universal signed release APK** (`AriWall-<tag>.apk`) per release, removing separate debug APK builds and uploads.
  - Kept ABI-universal packaging (no architecture splits), `applicationId = com.dipti.ariwall`, and the permanent common release keystore (`CN=AriWall`), so every release installs directly over previous versions (`v1.3.0+` / `v2.0.0`) preserving all Favorites, albums, and settings.
  - Unit tests (`testDebugUnitTest`) continue to run in CI before packaging and uploading the signed APK.

## [2.0.0] - 2026-12-29

### Added
- **Refined Wallwidgy-Inspired Material 3 Expressive UI**
  - Updated matte tonal dark surfaces (`#000000` pure AMOLED black option + `#121216` elevated cards) with crisp `1dp` hairline borders (`outlineVariant` at `0.25f` alpha) and generous `24dp`–`28dp` corner radii.
  - Upgraded **Explore**, **Category Detail**, and **Favorites** masonry grids to responsive `LazyVerticalStaggeredGrid` (2 columns on phones, 3–4 columns on tablets/landscape) while preserving true aspect ratios and hardware bitmaps.
  - Replaced inline search with a sleek full-width **`SearchTriggerPill`** opening an **Interactive Search Modal** with debounced search across albums, filenames/captions, categories, moods/darkness, and resolution tags (`4K`, `2K`, `FHD`, `AMOLED`).
  - Added live orientation result count pills (**`Mobile / Portrait (X)`** and **`Desktop / Landscape (Y)`**) plus quick Source Album, Resolution, and mood filter chips inside the search modal.
- **Studio Wallpaper Editor (Live Preview & Hold-to-Compare)**
  - Added an **Edit** button directly inside the Fullscreen Preview floating action bar.
  - Real-time hardware-accelerated **Brightness**, **Contrast**, and **Saturation** color grading via `ColorMatrix`.
  - Resolution-independent optical effects selector: `None`, `Atmosphere` (soft blur), `Waves`, `Pixelate`, `Hexagons`, `Grid`, and `Dot Grid` with intensity slider — powered by Android `RenderEffect` / AGSL `RuntimeShader` (API 33+) with lightweight Canvas/Bitmap fallback for older Android versions.
  - Pinch-to-zoom / pan framing preview, **Tap** to hide/show editor chrome, and **Press & Hold** to instantly compare against the unedited original with an `"Original"` pill badge.
  - Full-resolution OOM-safe export on `Dispatchers.Default` with **Apply Wallpaper** (Home / Lock / Both), **Download** to `Pictures/AlbumWalls`, and **Share** via `FileProvider`.
- **Battery-Friendly Automatic Wallpaper Rotation (WorkManager)**
  - Added **Auto-Rotate Wallpaper** section in Settings powered by `WorkManager` (`PeriodicWorkRequest`, no foreground services or wake locks).
  - Configurable interval (`6h`, `12h`, `24h`, `48h`, or custom `1–168h`), target (`Home`, `Lock`, or `Both`), and source (`Favorites`, `All Albums`, specific album, or specific category).
  - Defaults to `NetworkType.UNMETERED` (Wi-Fi only, with optional mobile data toggle) and `requiresBatteryNotLow = true`.
  - Includes **Rotate Now** button and last rotated timestamp display.
- **Network Resilience (Optional DoH) & In-App GitHub Updater**
  - Added runtime-toggleable **Use 1.1.1.1 / 8.8.8.8 DoH** setting using `okhttp-dnsoverhttps` (Cloudflare primary, Google secondary, system DNS fallback) shared across album scraping, Coil image loading, and original `=s0` downloads.
  - Added **Check for Updates** in Settings querying GitHub Releases API (`Dipti926/AriWall`), comparing semantic versions, displaying release notes, and downloading/installing APKs via `DownloadManager` + `FileProvider` (`REQUEST_INSTALL_PACKAGES`).

## [1.3.0] - 2026-12-29

### Added
- **Common Release Keystore (Seamless In-Place Upgrades)**
  - Generated a permanent PKCS12 release keystore (`CN=AriWall, OU=Personal, O=Dipti926, L=India, C=IN`, valid until May 2054, SHA-256 `6B:56:4C:C5:AE:B4:0B:DF:F4:57:85:F1:BC:F9:C7:C6:E0:AA:F6:28:26:A6:4A:A7:FC:BD:03:F2:D4:A3:8B:63`).
  - Configured GitHub Actions Repository Secrets (`ARIWALL_KEYSTORE_BASE64`, `ARIWALL_KEYSTORE_PASSWORD`, `ARIWALL_KEY_ALIAS`, `ARIWALL_KEY_PASSWORD`) so every future GitHub Release APK is signed identically without committing secrets to the repository.
  - Updated `app/build.gradle.kts` to support signing via `ARIWALL_KEYSTORE_PATH`, `ARIWALL_KEYSTORE_BASE64`, or local git-ignored `keystore.properties`, and fail CI release builds cleanly if signing credentials are missing.
  - Added certificate fingerprint verification and temp keystore cleanup in `.github/workflows/release.yml`, plus tracked `keystore.properties.example`.
- **Foreground-Only Periodic Wallpaper Auto-Sync**
  - Added `ForegroundAutoSyncController` launched inside `MainActivity`'s `repeatOnLifecycle(Lifecycle.State.STARTED)` so AriWall periodically checks enabled albums for newly added wallpapers **only while open in the foreground** and immediately cancels when moved to the background (`ON_STOP`).
  - Added `getOldestEnabledAlbumSyncTimeMs()` and `syncIfDue()` returning `AutoSyncOutcome` (with newly added wallpaper delta count) in `AlbumScraperRepository`.
  - Added **Foreground Auto-Sync** interval selector card in **Settings** (`Off` | `5m` | `15m` default | `30m` | `60m`) persisted in DataStore.
  - Added non-intrusive Snackbar notification on the **Explore** screen whenever auto-sync discovers new wallpapers (`"Synced • X new wallpaper(s) added"`).
  - Includes clean offline backoff so failed checks wait the full configured interval instead of spinning.
  - Added `ForegroundAutoSyncControllerTest` verifying immediate initial check, periodic interval execution, instant `ON_STOP` cancellation, `Off` mode, and offline backoff.

### Important Upgrade Note
- Versions `<= v1.2.0` were signed with an ephemeral Android debug key. Please uninstall `v1.2.0` (or earlier) once before installing **`v1.3.0`**. Every future version (`>= v1.3.0`) will install directly over `v1.3.0` preserving all Favorites and settings.

## [1.2.0] - 2026-12-29

### Added
- Integrated 3rd Google Photos album (**Wallpaper Zone**), persistent **Source Switcher** pill, Room `MIGRATION_2_3`, **Categories** view with on-device `WallpaperCategorizer`, **True OLED Dark Mode** (`#000000` default), 4-tab floating navigation pill, 24h `syncIfStale()` throttling, GPU hardware bitmaps, fast-scroll throttling, and throttled disk-cache-only `ThumbnailPaletteAnalyzer`.

### Fixed
- Resolved final `Icons.Rounded.Sort` deprecation warning (`Icons.AutoMirrored.Rounded.Sort`).

## [1.1.0] - 2026-12-29

### Added
- Integrated second shared Google Photos album (**D O M Â**), concurrent multi-album sync with partial-failure isolation, cross-album `baseUrl` deduplication, Room `MIGRATION_1_2`, debounced Keyword & Resolution Search, Album & Resolution filter chips, Settings **Albums Manager**, and redesigned Adaptive + Monochrome stylized **"A"** mountain launcher icon.

## [1.0.0] - 2026-12-29

### Added
- Initial release of AriWall with Google Photos shared album scraping, Room caching, DataStore preferences, Material 3 Expressive UI, staggered grid with pull-to-refresh, Favorites, fullscreen zoomable preview, OOM-safe WallpaperManager apply, raw `=s0` MediaStore downloads (`Pictures/AlbumWalls`), `FileProvider` sharing, and Settings cache management.
