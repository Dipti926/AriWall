<p align="center">
  <a href="https://github.com/Dipti926/AriWall/releases/latest">
    <img src="docs/assets/banner.png" alt="AriWall — Material 3 Expressive Android Wallpaper Client" width="100%" />
  </a>
</p>

<h1 align="center">AriWall</h1>

<p align="center">
  <strong>A calm, ad-free, True OLED native Android wallpaper client built with Kotlin, Jetpack Compose &amp; Material 3 Expressive.</strong><br />
  Sync uncompressed original-quality (<code>=s0</code>) wallpapers directly from curated public Google Photos albums.
</p>

<p align="center">
  <a href="https://dipti926.github.io/AriWall/">
    <img src="https://img.shields.io/badge/Landing_Page-Live_Site-F0A8D8?style=for-the-badge&logo=githubpages&logoColor=0C0C0F&labelColor=111116" alt="Live Landing Page" />
  </a>
  <a href="https://github.com/Dipti926/AriWall/releases/latest">
    <img src="https://img.shields.io/github/v/release/Dipti926/AriWall?style=for-the-badge&logo=github&color=7EE8FA&labelColor=111116" alt="Latest Release" />
  </a>
  <a href="https://github.com/Dipti926/AriWall/actions/workflows/release.yml">
    <img src="https://github.com/Dipti926/AriWall/actions/workflows/release.yml/badge.svg?style=for-the-badge" alt="Release CI Status" />
  </a>
  <img src="https://img.shields.io/badge/Android-10%2B%20(API%2029--35)-3DDC84?style=for-the-badge&logo=android&logoColor=white&labelColor=111116" alt="Android 10+" />
  <img src="https://img.shields.io/badge/Kotlin-2.1.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white&labelColor=111116" alt="Kotlin 2.1.21" />
  <img src="https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white&labelColor=111116" alt="Jetpack Compose Material 3" />
</p>

<p align="center">
  <a href="https://dipti926.github.io/AriWall/"><strong>Live Landing Page</strong></a> •
  <a href="#-purpose--vision">Purpose</a> •
  <a href="#-screenshots">Screenshots</a> •
  <a href="#-key-features">Features</a> •
  <a href="#-download--installation">Download</a> •
  <a href="#-architecture--tech-stack">Architecture</a> •
  <a href="#-credits--source-attribution">Credits</a> •
  <a href="#-fair-usage-policy--disclaimer">Fair Usage</a> •
  <a href="#-contributor">Contributor</a>
</p>

---

## 🎯 Purpose & Vision

Wallpaper apps are often bloated with full-screen ads, forced sign-ins, compressed images, and constant background polling. **AriWall** was built as a **personal-use, privacy-first alternative** that keeps things direct and respectful:

- **Zero clutter, zero ads, zero tracking** — just a focused gallery designed around Material 3 Expressive motion and True OLED black (`#000000`).
- **Direct from curated albums** — reads publicly shared Google Photos album links directly, loading lightweight `=w600` thumbnails for fast browsing and fetching untouched `=s0` originals only when you preview, download, apply, or share.
- **Battery-respectful by design** — no permanent background services and no hidden polling. Albums sync when you refresh or while AriWall is open; the only background work is the optional auto-rotation, and only if you switch it on.
- **Local-first & offline-ready** — Room caches album metadata and your Favorites locally, so the app opens instantaneously every time.

---

## 📸 Screenshots

<table align="center">
  <tr>
    <td align="center" width="33%">
      <img src="docs/assets/screenshots/explore-home.jpg" alt="AriWall Explore Feed showing staggered wallpaper grid, source switcher, and resolution filters" width="240" />
      <br /><br />
      <strong>Explore Feed</strong><br />
      <sub>True OLED 2-column staggered grid, persistent source switcher, resolution filter chips (<code>4K+</code>, <code>2K / QHD</code>, <code>Full HD</code>), and floating 4-tab navigation pill.</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/assets/screenshots/categories.jpg" alt="AriWall Smart Categories screen showing AMOLED & Dark, 4K & Ultra HD, Portrait, Widescreen, and General groups" width="240" />
      <br /><br />
      <strong>Smart Categories</strong><br />
      <sub>On-device grouping across <code>AMOLED &amp; Dark</code>, <code>4K &amp; Ultra HD</code>, <code>Portrait</code>, <code>Widescreen &amp; Landscape</code>, and curated collection views.</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/assets/screenshots/settings-albums.jpg" alt="AriWall Settings and Albums Manager showing three active Google Photos albums and sync controls" width="240" />
      <br /><br />
      <strong>Albums &amp; Settings</strong><br />
      <sub>Manage all three preconfigured Google Photos albums, toggle visibility, rename or add custom links, sync concurrently, and tune Foreground Auto-Sync.</sub>
    </td>
  </tr>
</table>

> **Fullscreen Preview:** Tap any wallpaper to inspect the full `=s0` original with pinch-to-zoom (`1×–5×`), double-tap zoom, single-tap chrome/system bar toggle, live resolution &amp; file size readout, OOM-safe **Home / Lock / Both** apply, raw `MediaStore` download to `Pictures/AlbumWalls`, and `FileProvider` sharing.

---

## ✨ Key Features

| | Feature | Highlights |
| :---: | :--- | :--- |
| 🗂️ | **Multi-Album Concurrent Sync** | Ships with **3 preconfigured Google Photos albums** (~6,900 wallpapers), each read in full. Follows HTTP redirects (including legacy `goo.gl/photos/...` links), syncs concurrently with `async`/`awaitAll`, isolates per-album failures, and deduplicates across sources by clean `baseUrl`. |
| 🔀 | **Persistent Source Switcher** | Pill-shaped **Source Switcher** (`All Sources` or any individual album) remembered via DataStore across launches and synchronized across Explore, Categories, and Category Detail. |
| 🧠 | **Smart On-Device Categorization** | Automatically groups wallpapers locally using captions/metadata, dimensions, aspect ratio, resolution, and throttled cached-thumbnail luminance analysis (`AMOLED & Dark`, `4K & Ultra HD`, `Minimal & Abstract`, `Nature & Landscapes`, `Architecture & Urban`, `Space & Sci-Fi`, `Portrait`, `Widescreen & Landscape`, and `General Collection`). |
| 🔎 | **Instant Search & Resolution Filters** | `150ms` debounced local search across album names, captions, categories, dimensions (`WxH`), orientations, and tags (`4k`, `uhd`, `qhd`, `1440p`, `fhd`, `1080p`, `hd`), combined with resolution chips (`All`, `4K+`, `2K / QHD`, `Full HD`, `Portrait Only`) using AND logic. |
| 🖼️ | **Original-Quality (`=s0`) Actions** | Apply directly to **Home Screen**, **Lock Screen**, or **Both** with memory-safe `WallpaperManager` decoding, or hand over to another app; download untouched original bytes via `MediaStore` to `Pictures/AlbumWalls`; share safely via `FileProvider` (`content://` URI). |
| ⚡ | **Foreground-Only Auto-Sync** | Driven by `ForegroundAutoSyncController` inside `repeatOnLifecycle(Lifecycle.State.STARTED)`. Checks enabled albums on a configurable interval (`Off` \| `5m` \| `15m` \| `30m` \| `60m`) **only while AriWall is open** and cancels immediately on `ON_STOP`. |
| 🔋 | **True OLED & Battery Engineering** | Defaults to pure black (`#000000`) with optional Obsidian (`#0C0C0F`) and Android 12+ Dynamic Color (Material You). Uses GPU hardware bitmaps (`allowHardware(true)`), `=w600` grid thumbnails, fast-scroll shimmer throttling, and `Semaphore(2)` disk-cache-only palette checks. |
| 🔁 | **Auto-Rotation That Learns** | Changes the wallpaper every 15 minutes to 7 days, on time even in Doze and offline thanks to wallpapers downloaded in advance. Learns your taste from what you set, favorite, save and skip — stored only on your phone, and resettable any time. |
| 🧊 | **Glass Interface & Haptics** | Live backdrop blur (Android 12+), spring-based motion and distinct haptic feedback across the app. |
| 📱 | **Portrait First** | Feed, search and categories lead with tall, AMOLED-friendly wallpapers; landscape stays one chip away. |
| 🛡️ | **Expressive Identity & Launcher Icon** | Adaptive Android launcher icon with transparent-exterior Android 13+ monochrome themed layer featuring the stylized geometric **"A"** mountain emblem and glowing horizon orb. |

---

## 📦 Download & Installation

<p align="left">
  <a href="https://github.com/Dipti926/AriWall/releases/download/v2.2.0/AriWall-v2.2.0.apk">
    <img src="https://img.shields.io/badge/Download_APK-v2.2.0-7EE8FA?style=for-the-badge&logo=android&logoColor=0C0C0F&labelColor=16161D" alt="Download AriWall v2.2.0 APK" />
  </a>
  <a href="https://github.com/Dipti926/AriWall/releases">
    <img src="https://img.shields.io/badge/All_Releases-Changelog-F4F4F6?style=for-the-badge&logo=github&logoColor=white&labelColor=16161D" alt="All Releases" />
  </a>
</p>

See [`CHANGELOG.md`](CHANGELOG.md) for the full release history.

### Seamless In-Place Upgrades (Common Release Keystore)

Starting with **`v1.3.0`**, every official GitHub Actions release APK is signed with the same persistent PKCS12 release keystore (`CN=AriWall, OU=Personal, O=Dipti926, L=India, C=IN`, valid until May 2054):

- **Upgrading from `<= v1.2.0`:** perform a one-time uninstall before installing `v1.3.0` (earlier builds were debug-signed).
- **Upgrading from `>= v1.3.0`:** installs directly **over** your existing copy while keeping all Favorites, custom albums, and settings intact.
- **Certificate SHA-256:**
  ```text
  6B:56:4C:C5:AE:B4:0B:DF:F4:57:85:F1:BC:F9:C7:C6:E0:AA:F6:28:26:A6:4A:A7:FC:BD:03:F2:D4:A3:8B:63
  ```

### Minimal Permissions

AriWall targets modern Scoped Storage (`minSdk = 29`, `targetSdk = 35`) and requests **no legacy storage permissions**:

| Permission | Why It Is Needed |
| :--- | :--- |
| `android.permission.INTERNET` | Fetch shared Google Photos album pages and stream wallpaper images directly. |
| `android.permission.SET_WALLPAPER` | Apply chosen wallpapers to Home Screen, Lock Screen, or Both via `WallpaperManager`. |
| `android.permission.RECEIVE_BOOT_COMPLETED` | Resume auto-rotation after a restart. |
| `android.permission.ACCESS_NETWORK_STATE` | Respect the Wi-Fi-only setting for auto-rotation downloads. |
| `android.permission.REQUEST_INSTALL_PACKAGES` | Install updates you start from Settings. |

Sharing uses `androidx.core.content.FileProvider` (`${applicationId}.fileprovider`) with temporary read grants — never exposing raw `file://` URIs.

---

## 🏗️ Architecture & Tech Stack

AriWall follows a clean **MVVM + Use Cases** structure under `com.dipti.ariwall` (`data/`, `domain/`, `ui/`, `di/`) backed by **Room** (schema v5, with migrations from every earlier version), **DataStore Preferences**, and dedicated thumbnail/original **Coil 3** caching policies.

| Layer | Technology | Version |
| :--- | :--- | :--- |
| **Language** | Kotlin | `2.1.21` |
| **UI Toolkit** | Jetpack Compose BOM (Material 3) | `2025.12.00` |
| **Navigation & Lifecycle** | Navigation Compose / Lifecycle | `2.9.0` |
| **Local Database** | Room + KSP | `2.7.1` / `2.1.21-2.0.1` |
| **Preferences** | AndroidX DataStore | `1.1.7` |
| **Networking** | OkHttp | `4.12.0` |
| **Image Loading** | Coil 3 (`coil-compose`, `coil-network-okhttp`) | `3.2.0` |
| **Backdrop Blur** | [Haze](https://github.com/chrisbanes/haze) | `1.6.10` |
| **Background Work** | WorkManager + AlarmManager | `2.10.1` |
| **Concurrency** | Kotlinx Coroutines Android | `1.10.2` |
| **Build Tooling** | Android Gradle Plugin | `8.9.2` |

<details>
<summary><strong>🛠️ Build From Source &amp; Signing Notes</strong></summary>

<br />

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK (installs alongside release as com.dipti.ariwall.debug)
./gradlew assembleDebug

# Build minified release APK
./gradlew assembleRelease
```

**Release signing:** Private keystores are **never committed** to this repository. GitHub Actions reads these repository secrets and verifies the APK signature via `apksigner` before publishing:
- `ARIWALL_KEYSTORE_BASE64`
- `ARIWALL_KEYSTORE_PASSWORD`
- `ARIWALL_KEY_ALIAS`
- `ARIWALL_KEY_PASSWORD`

For local signed release builds, copy `keystore.properties.example` to git-ignored `keystore.properties` and supply your own keystore details (or export the `ARIWALL_*` environment variables).

</details>

---

## 🙏 Credits & Source Attribution

AriWall owes its wallpaper catalog entirely to the curators who maintain publicly shared Google Photos albums and to the original photographers, digital artists, and illustrators behind every piece.

### Preconfigured Public Google Photos Album Sources

| Album Name | Curator / Source Attribution | Public Album Link |
| :--- | :--- | :--- |
| **Visual Vibes** (*Visual 🏞️ vibes*) | **Devansh Saini** (Telegram: `@here_dev07`) | [photos.app.goo.gl/gQRQUw3ctSGZKsLP8](https://photos.app.goo.gl/gQRQUw3ctSGZKsLP8) |
| **D O M Â** | **Don Hasy** | [goo.gl/photos/eL5Fqb7Q5LhEk3eR9](https://goo.gl/photos/eL5Fqb7Q5LhEk3eR9) |
| **Wallpaper Zone** | **Sai Darshan** | [photos.app.goo.gl/1rM89NyrsVxUTjCv2](https://photos.app.goo.gl/1rM89NyrsVxUTjCv2) |

### Platform & Open-Source Acknowledgments

- **Original Creators & Photographers:** Full copyright and creative credit belong to each wallpaper's respective artist, photographer, and designer.
- **Google Photos:** Album hosting and image delivery endpoints accessed directly on the user's device.
- **Open-Source Ecosystem:** Built with gratitude on [Kotlin](https://kotlinlang.org/), [Jetpack Compose & Material 3](https://developer.android.com/compose), [AndroidX Room](https://developer.android.com/training/data-storage/room), [DataStore](https://developer.android.com/topic/libraries/architecture/datastore), [Coil 3](https://coil-kt.github.io/coil/), [OkHttp](https://square.github.io/okhttp/), and [Kotlinx Coroutines](https://github.com/Kotlin/kotlinx.coroutines).

---

## ⚖️ Fair Usage Policy & Disclaimer

Please read and respect the following principles when using or contributing to AriWall:

1. **Personal, Non-Commercial Use Only:** AriWall is developed strictly as a personal-use utility for discovering and setting wallpapers on your own Android device. Do **not** redistribute, repackage, sell, or monetize artwork fetched through the app.
2. **Ownership & No Re-Hosting:** **AriWall does not host, mirror, upload, or claim ownership** of any image displayed inside the application. All wallpapers remain the intellectual property of their original creators and the curators of the linked publicly shared Google Photos albums. The app functions solely as a client-side viewer and loader.
3. **Responsible Sync & Bandwidth Etiquette:** To avoid placing unnecessary load on Google Photos endpoints, AriWall fetches compressed `=w600` thumbnails for browsing, downloads `=s0` originals only on explicit user action, caches results locally in Room/Coil, and never polls albums in the background. Auto-rotation, if enabled, downloads only the next few wallpapers.
4. **Independent Project / Trademarks:** AriWall is an independent personal project and is **not affiliated with, endorsed by, or sponsored by Google LLC** or Google Photos. All product names, logos, and trademarks belong to their respective owners.
5. **Attribution Updates & Removal Requests:** If you are an album curator or original artist and would like your credit updated, a link changed, or your album/content removed from AriWall's default preconfigured sources, please open an issue at **[github.com/Dipti926/AriWall/issues](https://github.com/Dipti926/AriWall/issues)** and it will be addressed promptly.

---

## 👤 Contributor

<p align="center">
  <a href="https://github.com/Dipti926">
    <img src="https://avatars.githubusercontent.com/u/251107619?v=4&s=120" width="96" height="96" alt="Dipti926 GitHub avatar" style="border-radius: 50%;" />
  </a>
  <br />
  <a href="https://github.com/Dipti926"><strong>Dipti926</strong></a><br />
  <sub>Creator &amp; Maintainer</sub>
  <br /><br />
  <a href="https://github.com/Dipti926">
    <img src="https://img.shields.io/badge/GitHub-Dipti926-7EE8FA?style=for-the-badge&logo=github&logoColor=0C0C0F&labelColor=16161D" alt="Dipti926 on GitHub" />
  </a>
</p>

---

<p align="center">
  <sub>Crafted with Kotlin, Jetpack Compose &amp; Material 3 Expressive • <a href="https://github.com/Dipti926/AriWall/releases/latest">Download v2.2.0</a> • <a href="CHANGELOG.md">Changelog</a></sub>
</p>
