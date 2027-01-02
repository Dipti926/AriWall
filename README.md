<p align="center">
  <a href="https://dipti926.github.io/AriWall/">
    <img src="docs/assets/banner.png" alt="AriWall: wallpapers that learn your taste. Three phones show the Explore feed, the Set as wallpaper sheet and the Auto-Rotate settings." width="100%" />
  </a>
</p>

<p align="center">
  <strong>A free, ad-free Android wallpaper app with full-resolution albums, a glass interface<br />and automatic changes that learn what you like.</strong>
</p>

<p align="center">
  <a href="https://github.com/Dipti926/AriWall/releases/latest"><img src="https://img.shields.io/github/v/release/Dipti926/AriWall?style=for-the-badge&label=Download&logo=android&logoColor=white&color=C8B6FF&labelColor=1A1A20" alt="Download the latest release" /></a>
  <a href="https://dipti926.github.io/AriWall/"><img src="https://img.shields.io/badge/Website-Open-7EE8FA?style=for-the-badge&logo=githubpages&logoColor=white&labelColor=1A1A20" alt="Website" /></a>
  <a href="https://github.com/Dipti926/AriWall/actions/workflows/release.yml"><img src="https://img.shields.io/github/actions/workflow/status/Dipti926/AriWall/release.yml?style=for-the-badge&label=Build&labelColor=1A1A20" alt="Release build status" /></a>
  <img src="https://img.shields.io/badge/Android-10%2B-FFB3D9?style=for-the-badge&labelColor=1A1A20" alt="Android 10 or newer" />
</p>

<p align="center">
  <a href="#features">Features</a> ·
  <a href="#install">Install</a> ·
  <a href="#sources-and-credits">Sources</a> ·
  <a href="#development">Development</a> ·
  <a href="#fair-use">Fair use</a> ·
  <a href="CHANGELOG.md">Changelog</a>
</p>

## Screenshots

<table>
  <tr>
    <td width="25%"><img src="docs/assets/screenshots/explore.jpg" alt="Explore feed beneath a blurred glass title bar" /></td>
    <td width="25%"><img src="docs/assets/screenshots/categories.jpg" alt="Categories such as AMOLED and Dark, Nature and Portrait" /></td>
    <td width="25%"><img src="docs/assets/screenshots/studio.jpg" alt="Studio editor with optical effects" /></td>
    <td width="25%"><img src="docs/assets/screenshots/auto-rotate.jpg" alt="Auto-Rotate settings with interval and Learn My Taste" /></td>
  </tr>
  <tr>
    <td align="center"><strong>Explore</strong></td>
    <td align="center"><strong>Categories</strong></td>
    <td align="center"><strong>Studio</strong></td>
    <td align="center"><strong>Auto-Rotate</strong></td>
  </tr>
</table>

## Features

### Browse
- **Complete albums.** Shared Google Photos albums load in full: about 6,900 wallpapers in the three that are included, plus any public album you add by link.
- **Portrait first.** Explore, search and categories lead with tall images and nudge dark, AMOLED-friendly ones forward. Landscape stays one tap away.
- **Search and filters.** By mood, caption, album, orientation and resolution up to 4K.
- **Categories.** Sorted on the phone by brightness, resolution, shape and caption.

### Set and save
- **Original quality.** Previews, downloads and wallpapers use the untouched original file.
- **Home, lock or both**, or hand the picture to your gallery, launcher or another wallpaper app.
- **Studio editor.** Brightness, contrast, saturation, optical effects, zoom and framing. Hold to compare with the original.

### Automatic changes
- **On a schedule** from 15 minutes to 7 days. Upcoming wallpapers are downloaded ahead of time, so changes also work offline, and missed ones are caught up after a restart. Android may shift a change slightly to save battery.
- **Learns your taste** from what you set, favorite, save and skip. This stays on the phone and can be switched off or reset.
- **Your choice of source:** favorites, all albums, one album or one category. Wi-Fi only unless you allow mobile data.

### Look, feel and privacy
- **Glass interface** with live blur (Android 12+), spring motion and distinct haptics.
- **True black** for AMOLED screens, with a softer dark theme and Material You colors as options.
- **No ads, account or tracking.** Optional API keys are encrypted with Android Keystore.
- **Built-in updates** from GitHub Releases.

## Install

1. Download the APK from the [latest release](https://github.com/Dipti926/AriWall/releases/latest).
2. Open it, and allow your browser to install apps if Android asks.

| Updating from | What to do |
| :--- | :--- |
| 1.3.0 or later | Install over the existing app. Favorites, albums and settings are kept. |
| 1.2.0 or earlier | Uninstall first. Those builds were signed with a different key. |

<details>
<summary><strong>Verify the signing certificate</strong></summary>

Every release since 1.3.0 is signed as `CN=AriWall, OU=Personal, O=Dipti926, L=India, C=IN`, and CI checks this before publishing. SHA-256:

```text
6B:56:4C:C5:AE:B4:0B:DF:F4:57:85:F1:BC:F9:C7:C6:E0:AA:F6:28:26:A6:4A:A7:FC:BD:03:F2:D4:A3:8B:63
```

</details>

<details>
<summary><strong>Permissions</strong></summary>

| Permission | Why it is needed |
| :--- | :--- |
| `INTERNET` | Load albums and images. |
| `ACCESS_NETWORK_STATE` | Respect the Wi-Fi only setting. |
| `SET_WALLPAPER` | Set the home and lock screen wallpaper. |
| `RECEIVE_BOOT_COMPLETED` | Resume automatic changes after a restart. |
| `REQUEST_INSTALL_PACKAGES` | Install updates you start from Settings. |

AriWall does not ask for access to your files or photos. Its background work library, WorkManager, adds a few standard permissions of its own.

</details>

## Sources and credits

The included albums exist thanks to the people who curate them:

| Album | Curator |
| :--- | :--- |
| [Visual Vibes](https://photos.app.goo.gl/gQRQUw3ctSGZKsLP8) | Devansh Saini (Telegram: `@here_dev07`) |
| [D O M Â](https://goo.gl/photos/eL5Fqb7Q5LhEk3eR9) | Don Hasy |
| [Wallpaper Zone](https://photos.app.goo.gl/1rM89NyrsVxUTjCv2) | Sai Darshan |

More sources can be switched on or off in Settings: [Wallhaven](https://wallhaven.cc), [Unsplash](https://unsplash.com) and [Pexels](https://www.pexels.com) (the last two need your own free API key), [backiee](https://backiee.com), [dharmx/walls](https://github.com/dharmx/walls), [makccr/wallpapers](https://github.com/makccr/wallpapers) and [MilesCorporate](https://github.com/MilesCorporate/The-Wallpaper-Collection). Availability depends on each service.

## Development

Kotlin and Jetpack Compose, structured as MVVM with use cases under `com.dipti.ariwall` (`data`, `domain`, `ui`, `di`).

| Area | Library |
| :--- | :--- |
| Interface | Jetpack Compose with Material 3, [Haze](https://github.com/chrisbanes/haze) for backdrop blur |
| Storage | Room, DataStore |
| Network and images | OkHttp, Coil 3, Paging 3 |
| Background work | AlarmManager, WorkManager |
| Concurrency | Kotlin Coroutines |

Versions are listed in [`gradle/libs.versions.toml`](gradle/libs.versions.toml). Building needs JDK 21 and Android SDK 35.

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK (installs alongside release as com.dipti.ariwall.debug)
./gradlew assembleDebug

# Build minified release APK
./gradlew assembleRelease
```

<details>
<summary><strong>Release signing</strong></summary>

Publishing a GitHub release starts a workflow that runs the tests, builds the APK, checks its signature and attaches it. The keystore is never committed; the workflow reads these repository secrets:

- `ARIWALL_KEYSTORE_BASE64`
- `ARIWALL_KEYSTORE_PASSWORD`
- `ARIWALL_KEY_ALIAS`
- `ARIWALL_KEY_PASSWORD`

To sign locally, copy `keystore.properties.example` to `keystore.properties` (ignored by git) and fill in your own keystore.

</details>

## Fair use

- **Personal use only.** Please don't repackage, sell or redistribute artwork fetched through the app.
- **Creators keep their rights.** AriWall does not host, mirror or claim any image. Wallpapers belong to their creators and the curators of the linked albums.
- **Light on servers.** Browsing uses small thumbnails. Originals are fetched when you open one, or a few at a time if automatic changes are on. Albums are never polled in the background.
- **Independent.** AriWall is not affiliated with, endorsed by or sponsored by Google LLC or Google Photos.
- **Credit or removal.** Artists and curators can ask for changes by [opening an issue](https://github.com/Dipti926/AriWall/issues).

---

<p align="center">Made by <a href="https://github.com/Dipti926">Dipti926</a></p>
