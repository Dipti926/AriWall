# Changelog

All notable changes to **AriWall** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.1.0] - 2026-12-29

### Added
- **Multi-Album Integration**
  - Integrated second shared Google Photos album (`https://goo.gl/photos/eL5Fqb7Q5LhEk3eR9` — **D O M Â**) alongside the existing album (`https://photos.app.goo.gl/gQRQUw3ctSGZKsLP8` — **Visual Vibes**), giving ~600 unique wallpapers out of the box.
  - Added Room `wallpaper_albums` entity/table (`WallpaperAlbumEntity`, `WallpaperAlbumDao`) and extended `wallpapers` with `album_id`, `album_name`, `title`, and `resolution_label`.
  - Added favorite-preserving Room **`MIGRATION_1_2`** upgrading existing v1.0.0 installs cleanly while seeding both default albums and backfilling `resolution_label` from cached dimensions.
  - Implemented concurrent multi-album sync (`coroutineScope { async { ... }.awaitAll() }`) with partial-failure isolation so a failing album keeps its cached items intact.
  - Added robust redirect handling for legacy `goo.gl/photos/...` links including HTML `<meta http-equiv="refresh">` fallback.
  - Deduplicates wallpapers across albums by clean `baseUrl`.
- **Instant Keyword Search & Resolution Filter Chips**
  - Added pill-shaped Material 3 Expressive **Search Bar** on the Wallpapers screen with debounced (`150ms`) local filtering and animated clear (`X`) button.
  - Searches across album name, extracted captions/filenames/alt-text, dimensions (`WxH`), orientation tags (`portrait`, `vertical`, `landscape`, `wide`, `square`), and resolution tags (`4k`, `uhd`, `2k`, `qhd`, `1440p`, `fhd`, `1080p`, `hd`).
  - Added horizontally scrollable **Album Source Filter Chips** (`All Albums` + enabled albums with live counts) and **Resolution Filter Chips** (`All`, `4K+`, `2K / QHD`, `Full HD`, `Portrait Only`), combined with **AND logic**.
  - Added top-left translucent resolution badge micro-pills (`4K`, `2K`, `FHD`) on wallpaper cards and a newest-first sort toggle button in the top bar.
  - Enriches missing dimensions and optional `Content-Disposition` filename titles back into Room when loaded in fullscreen preview.
- **Settings — Albums Manager**
  - Replaced single album URL input with a full **Albums Manager** supporting per-album status/count readouts, enable/disable switches, rename/edit dialog, adding new shared albums, removing custom albums, and a single **Refresh All Albums** button.
- **Adaptive & Monochrome App Icon**
  - Redesigned `ic_launcher_background.xml` with a rich deep navy/indigo-to-violet gradient, subtle diagonal sheen, and soft ambient glow.
  - Redesigned `ic_launcher_foreground.xml` with a crisp geometric stylized **"A"** mountain emblem and glowing moon/sun orb centered inside the `66dp` safe zone (removed opaque square background that clipped inside circular/themed launchers).
  - Added dedicated single-color `ic_launcher_monochrome.xml` silhouette layer with transparent negative-space valley cutout for Android 13+ Material You themed icons.

### Fixed
- Resolved launcher icon clipping as a blank square on Android 13+ themed icon launchers by adding a dedicated transparent-background monochrome layer.
- Replaced deprecated `TopAppBarDefaults.largeTopAppBarColors` call with `TopAppBarDefaults.topAppBarColors` in `ExpressiveTopBar`.

## [1.0.0] - 2026-12-29

### Added
- Initial release of AriWall with Google Photos shared album scraping, Room caching, DataStore preferences, Material 3 Expressive dark-first UI, staggered grid with pull-to-refresh, Favorites, fullscreen zoomable preview, OOM-safe WallpaperManager apply (Home/Lock/Both), raw `=s0` MediaStore downloads (`Pictures/AlbumWalls`), `FileProvider` sharing, and Settings cache management.
