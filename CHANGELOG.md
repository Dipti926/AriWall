# Changelog

All notable changes to **AriWall** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.2.0] - 2026-12-29

### Added
- **3rd Google Photos Album Source & In-App Source Switcher**
  - Integrated third shared album **Wallpaper Zone** (`https://photos.app.goo.gl/1rM89NyrsVxUTjCv2` — 300 items including portrait, widescreen/landscape, and square wallpapers) alongside **Visual Vibes** and **D O M Â** (~900 unique wallpapers total).
  - Added compact pill-shaped **Source Switcher** dropdown (`All Sources` + individual editable album names with counts) on **Explore**, **Categories**, and **Category Detail**.
  - Persisted last selected source album ID in DataStore so the preference survives app relaunches and stays synchronized across screens.
  - Room **`MIGRATION_2_3`** seeds Album 3 automatically on upgrade from `v1.1.0` while preserving existing Favorites and analyzed darkness scores.
- **Categories View & Smart On-Device Categorization**
  - Added dedicated **Categories** tab in the 4-tab floating bottom navigation pill (**Explore** | **Categories** | **Favorites** | **Settings**).
  - Designed large `28dp` rounded visual category cards with representative preview thumbnails, count badges, and an expressive hero card layout.
  - Implemented `WallpaperCategorizer` locally on-device classifying wallpapers into **AMOLED & Dark**, **4K & Ultra HD**, **Minimal & Abstract**, **Nature & Landscapes**, **Architecture & Urban**, **Space & Sci-Fi**, **Portrait**, **Widescreen & Landscape**, and **General Collection** fallback.
  - Added `CategoryDetailScreen` displaying filtered 2-column staggered grids with Source Switcher, keyword search, resolution filter chips, and newest-first sorting.
- **Material 3 Expressive UI Polish**
  - Added **True OLED Dark Mode** (`#000000` pure black default, toggleable to `#0C0C0F` Obsidian charcoal in Settings → Appearance) alongside Dynamic Color (Material You).
  - Upgraded `ExpressiveTopBar` with a quick expandable Search icon toggle and smooth animated `ExpressiveSearchBar` reveal.
  - Refined 4-tab `FloatingNavPill` spacing for crisp active-indicator capsule rendering on compact screens.
- **Battery-Friendly Optimizations**
  - Replaced unconditional launch syncing with 24-hour `syncIfStale()` throttling (network sync runs only on manual refresh, HTTP `403`/`404` expiry, unsynced/empty albums, or cached data >= 24h old).
  - Enabled GPU-backed hardware bitmaps (`allowHardware(true)`) on Coil's `thumbnailImageLoader` and disabled crossfade/shimmer overhead during fast grid scrolling (`gridState.isScrollInProgress`).
  - Added throttled `ThumbnailPaletteAnalyzer` (`Dispatchers.Default`, `Semaphore(2)`) reading tiny `24×24` software bitmaps strictly from already-cached disk thumbnails (zero re-downloads) and cancelling pending work on `Activity.onStop()`.
  - Removed full-screen gradient overdraw when True OLED Dark Mode is active.

### Fixed
- Resolved the last remaining Kotlin compiler warning (`Icons.Rounded.Sort` -> `Icons.AutoMirrored.Rounded.Sort` in `ExpressiveTopBar`), achieving zero Kotlin warnings across debug, release, and test builds.

## [1.1.0] - 2026-12-29

### Added
- Integrated second shared Google Photos album (**D O M Â**), concurrent multi-album sync with partial-failure isolation, cross-album `baseUrl` deduplication, and Room `MIGRATION_1_2`.
- Added debounced Keyword & Resolution Search, Album & Resolution filter chips, translucent resolution micro-badges on cards, newest-first sort toggle, and Settings **Albums Manager**.
- Redesigned Adaptive + Monochrome stylized **"A"** mountain launcher icon fixing blank clipped square rendering on Android 13+ themed icon launchers.

### Fixed
- Replaced deprecated `TopAppBarDefaults.largeTopAppBarColors` with `topAppBarColors`.

## [1.0.0] - 2026-12-29

### Added
- Initial release of AriWall with Google Photos shared album scraping, Room caching, DataStore preferences, Material 3 Expressive dark-first UI, staggered grid with pull-to-refresh, Favorites, fullscreen zoomable preview, OOM-safe WallpaperManager apply (Home/Lock/Both), raw `=s0` MediaStore downloads (`Pictures/AlbumWalls`), `FileProvider` sharing, and Settings cache management.
