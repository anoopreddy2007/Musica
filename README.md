# Musica

An ad-free, open-source Android music streaming client built with Jetpack Compose and Media3, powered by YouTube Music extraction.

[![Download Latest APK](https://img.shields.io/github/v/release/anoopreddy2007/Musica?label=Download%20APK&style=for-the-badge)](https://github.com/anoopreddy2007/Musica/releases/latest)

## Features

- **Ad-Free Streaming & Background Playback** — Powered by AndroidX Media3 (`ExoPlayer`) with full background playback, lock-screen media controls, and crisp 1:1 square notification artwork.
- **Dynamic Album-Art Theming** — Extracts dominant colors from track artwork in real time to adapt gradients, surfaces, and accents across Now Playing, Artist, Album, and navigation screens.
- **Unified Search & Discovery** — Search across Songs, Artists, and Albums with instant filters, mood-based Explore chips, Speed Dial quick access, and Daily Discover mixes.
- **Artist & Album Pages** — Dedicated artist profiles (top tracks, discography, full catalog) and full album tracklists with one-tap Play, Shuffle, and Save to Library.
- **Synced Lyrics & Interactive Queue** — Real-time synced lyrics view, drag-to-reorder queue management, shuffle-in-place, and repeat modes.
- **Local Library & Listening Stats** — Offline Room database for Liked Songs, custom playlists (with CSV import), playback history, and listening statistics.
- **Offline Search Cache & Deep Links** — Caches recent searches for offline browsing and supports opening `youtu.be` / `youtube.com` track links directly in Musica.

## Installation

1. Download the latest APK from [**Releases**](https://github.com/anoopreddy2007/Musica/releases/latest).
2. Open the downloaded `.apk` file on your Android device and allow **Install from unknown sources** if prompted.

## Building from Source

```bash
git clone [https://github.com/anoopreddy2007/Musica.git](https://github.com/anoopreddy2007/Musica.git)
cd Musica/android
./gradlew assembleRelease
