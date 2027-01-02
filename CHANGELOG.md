# Changelog

All notable changes to **AriWall** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [2.2.0] - 2027-01-01

### Added
- **Complete Google Photos albums**
  - Albums now load in full instead of stopping at the first ~300 photos. The three built-in albums went from about 900 to about 6,900 wallpapers.
  - The first photos appear right away while the rest load in the background. If loading is interrupted, everything already stored is kept.
- **Portrait first**
  - Explore, search and categories list tall portrait wallpapers first, with dark AMOLED-friendly ones moved slightly forward. Landscape wallpapers stay available further down or through the `Landscape` chip.
  - Wallhaven, Unsplash and Pexels are asked for portrait images directly.
- **Set wallpaper with another app**
  - The Set sheet (preview and Studio Editor) has a new `Use another app` option that opens your gallery, launcher or wallpaper app.
- **Auto-rotation that learns your taste**
  - Learns from the wallpapers you set, favorite, download, share, skip or replace, looking at tone, colour, category, album, author and title words. Older choices gradually count for less, and some picks stay random so you keep discovering new styles.
  - `Settings → Auto-Rotate` shows what it has learned, with a switch to turn learning off and a button to forget everything. This data never leaves the phone.
- **New rotation intervals:** 15 min, 30 min, 1 h and 3 h, in addition to 6, 12, 24, 48 h and custom.

### Changed
- **Glass interface**
  - Navigation bar, title bars, sheets, dialogs and preview controls are now frosted glass with a live blur of whatever is behind them (Android 12+; older versions get a translucent look).
- **Animations**
  - Spring-based motion throughout: cards grow into the preview, the navigation highlight glides between tabs, tabs and detail screens slide in the direction of travel, and controls respond to touch.
  - Preview: double-tap zooms smoothly into the tapped spot, and a vertical swipe closes it.
- **Haptics**
  - Distinct feedback for taps, selections, switches, sliders, pull-to-refresh, success and errors, adapted to what each Android version supports.
- Pull-to-refresh and periodic sync only check for new photos, which takes a few seconds. Whole albums are re-read once a day, or any time with `Settings → Refresh All Albums`.

### Fixed
- **Auto-rotation not starting at the chosen interval.** It used to wait until Wi-Fi, battery level and Android's background scheduler all lined up. Now:
  - an alarm triggers the change even while the phone is dozing, with a second periodic check as a safety net. To save battery, Android may still run it somewhat later than the exact minute;
  - upcoming wallpapers are downloaded in advance, so the change itself works offline;
  - missed changes are caught up after a reboot, app update or force-stop;
  - setting a wallpaper yourself restarts the interval.
  - Settings shows the next planned change and warns if Android's battery optimisation is holding the app back.
- The album switcher and `Sort by newest` on Explore had no effect on the feed.
- Possible crash while scrolling when a source returned the same wallpaper twice.
- Every filter change after a manual refresh downloaded all albums again.
- Images reloaded each time scrolling started or stopped.

### Packaging
- Single universal signed APK (`AriWall-v2.2.0.apk`, `versionCode = 8`). Installs directly over `v1.3.0` and later; favorites, albums and settings are kept (Room schema v5).

## [2.1.0] - 2026-12-31

### Added
- **Unified Multi-Source Wallpaper Architecture (8 Active Sources)**
  - Added `WallpaperSource` enum, source-prefixed `Wallpaper.id` (`WallpaperItem` alias) to prevent Room/LazyGrid collisions, and `WallpaperProvider` interface implemented across **all 8 sources**:
    1. **Google Photos** (all 3 configured albums preserved intact)
    2. **Wallhaven** (`wallhaven.cc/api/v1/search`, works out-of-the-box without an API key for SFW, optional `X-API-Key`, supports `atleast=3840x2160` 4K & portrait/landscape ratios)
    3. **Unsplash** (`api.unsplash.com`, optional Access Key in Settings, author attribution pill, silent background `download_location` GET on download/apply)
    4. **Pexels** (`api.pexels.com/v1`, optional API Key in Settings, photographer attribution pill & `avg_color`)
    5. **backiee** (`BackieeProvider`, curated 4K/5K/8K public listings with isolated error handling)
    6. **dharmx/walls** (`GitHubRepoProvider` with Git Trees API, 24h Room cache, folder-derived categories)
    7. **makccr/wallpapers** (`GitHubRepoProvider` with Git Trees API & 24h Room cache)
    8. **MilesCorporate/The-Wallpaper-Collection** (`GitHubRepoProvider` with Git Trees API & 24h Room cache)
- **Paging 3, Concurrent Fetch & Failure Isolation**
  - Added `UnifiedWallpaperRepository` and `UnifiedWallpaperPagingSource` (Paging 3) with **Single-Source Mode** and **All Sources Mode** (concurrent `coroutineScope` + `async` + `awaitAll`, round-robin interleaving, and non-blocking warning banner for failed/unconfigured sources).
- **Room v4 Schema Migration & Encrypted API Keys**
  - Added `MIGRATION_3_4` extending `wallpapers` with `source`, `author_name`, `author_url`, `download_trigger_url`, `dominant_color_hex`, and `folder_category`, plus new `github_repo_tree_cache` table — preserving all existing Favorites and Google Photos albums.
  - Added `SecureKeyStore` (Android Keystore AES-256-GCM) to encrypt optional API keys (Unsplash, Pexels, Wallhaven, GitHub Token) at rest in DataStore.
- **UI, Categories, Search & Settings Integration**
  - Added `SourceSelectorChipRow` at the top of Home feed (`All` + all 8 sources + `4K Only`, `Portrait`, `Landscape` chips).
  - Updated **Categories** and **Interactive Search Modal** to index all cached multi-source wallpapers, GitHub folder categories, and author/source tags.
  - Added clickable **`"Photo by [Author] on [Source]"`** attribution pill in Fullscreen Preview.
  - Added **Settings → Sources & API Keys** with individual toggles, live `Active / Needs API Key / Disabled` status indicators, and encrypted key inputs.

### Packaging
- Published as a **single universal signed APK** (`AriWall-v2.1.0.apk`, `versionCode = 7`) using the permanent `CN=AriWall` release keystore — installs directly over `v2.0.1` / `v2.0.0` / `v1.3.0+`.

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
