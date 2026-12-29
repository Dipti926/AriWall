# Changelog

All notable changes to **AriWall** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] - 2026-12-29

### Added
- **Google Photos Album Scraper & Persistence**
  - Implemented `AlbumScraperRepository` using OkHttp + Kotlin Coroutines (`Dispatchers.IO`) following HTTP redirects with a desktop User-Agent header.
  - Added `GooglePhotosHtmlParser` with bracket-balanced `AF_initDataCallback` JSON parsing (extracting media IDs, dimensions, timestamps, and album title) plus `<script>` regex fallback, avatar/icon filtering, deduplication, and trailing `=...` parameter stripping.
  - Derives `=w600` thumbnails and `=s0` original-resolution URLs per wallpaper.
  - Preconfigured default shared album: `https://photos.app.goo.gl/gQRQUw3ctSGZKsLP8` (editable in Settings).
  - Added Room database caching for instant cold start with favorite preservation across re-syncs.
  - Added debounced automatic re-fetch on HTTP `403`/`404` expired image URLs.
- **Material 3 Expressive Design System**
  - Obsidian dark-first theme (`#0C0C0F` background, elevated tonal surface containers, luminous periwinkle/cyan/rose accents) with optional Android 12+ Material You Dynamic Color toggle.
  - `24dp`–`28dp` rounded corners, spring press/scale feedback, shared-element transitions into fullscreen preview, and haptic feedback on primary interactions.
  - Collapsing `LargeTopAppBar` with total wallpaper count pill and quick sync button.
  - Floating bottom navigation pill across **Wallpapers**, **Favorites**, and **Settings**.
- **Home & Favorites Grids**
  - 2-column vertical staggered grid with aspect-ratio-matched cards, `PullToRefreshBox`, shimmer loading placeholders, bottom gradient overlays, and floating favorite toggle buttons.
  - Compact horizontal pill filter bar: `All`, `Portrait`, and `Recent`.
  - Dedicated **Favorites** tab with live saved count badge and empty state.
- **Fullscreen Preview & Media Actions**
  - Downloads raw `=s0` original images via `OriginalImageCache` with progress ring (determinate/indeterminate), LRU cache cap, and automatic `403`/`404` retry.
  - Hardware-safe display decode cap (`4096 × 4096`) to prevent OpenGL texture crashes while preserving full raw bytes on disk.
  - Pinch-to-zoom (`1x–5x`), bounded panning, double-tap zoom toggle, and single-tap chrome/system bar toggle.
  - Resolution and file size pill shown once the full-resolution image loads.
  - Floating bottom **Expressive Action Bar**:
    - **Set Wallpaper** bottom sheet (**Home Screen**, **Lock Screen**, **Both**) using OOM-safe `WallpaperManager` stream/downsampled bitmap application on `Dispatchers.IO`.
    - **Download** raw `=s0` image bytes (no re-compression) via `MediaStore.Images.Media` to `Pictures/AlbumWalls` with "Open" snackbar action.
    - **Share** raw `=s0` file via `FileProvider` `content://` URI (`ACTION_SEND`, `FLAG_GRANT_READ_URI_PERMISSION`).
    - **Favorite** toggle synced with Room.
- **Settings**
  - Editable Google Photos album URL with **Test & Sync Album** button, status readout, total count, last synced time, and reset-to-default action.
  - Dynamic Color (Material You) switch.
  - Gallery download folder readout (`Pictures/AlbumWalls`).
  - Live disk cache size display with **Clear Cache** action covering both Coil image loaders, raw originals, and shared files.
- **Caching, Security & Build Readiness**
  - Dual Coil 3 `ImageLoader` instances separating memory/disk caches for thumbnails vs. full-resolution previews.
  - Minimal Scoped Storage permissions (`INTERNET` and `SET_WALLPAPER` only) and `FileProvider` (`res/xml/file_paths.xml`) configuration.
  - R8 minification and resource shrinking enabled for release builds.
  - Added JVM unit tests for `GooglePhotosHtmlParser`, `AlbumScraperRepository` (via `MockWebServer`), and wallpaper filters.
