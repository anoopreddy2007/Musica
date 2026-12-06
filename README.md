# Musica

**Musica** is a privacy-first, login-free native Android music streaming application built with Kotlin, Jetpack Compose, Media3 ExoPlayer, Room, and NewPipeExtractor.

---

## Features

### Search & Discovery
- **YouTube Music Search:** Fast track search with artist, album, duration, and high-resolution thumbnail metadata.
- **Curated Explore & Home Feeds:** Browse trending tracks and mood/genre categories with local caching and infinite pagination.
- **Direct Link Playback:** Play any track directly by YouTube video ID or link.

### On-Device Audio Extraction & Playback
- **Pure Audio Streaming:** Extracts direct audio-only streams on-device via `NewPipeExtractor` and plays them through AndroidX Media3 (`ExoPlayer` + `MediaSessionService`).
- **Stream Quality Control:** Switch between **Auto** (~128 kbps balanced), **Low** (data saver), and **High** (maximum available bitrate).
- **Resilient Background Playback:** Supports background audio playback, lock-screen & notification media controls, audio focus handling, automatic stream URL expiration recovery, and related-track autoplay.

### Queue Management
- **Instant Queue Startup:** Starts playing the first track immediately while resolving upcoming tracks just-in-time and preloading the next song in the background.
- **Non-Interrupting In-Queue Shuffle:** Randomizes all remaining tracks in the queue while keeping the active song playing uninterrupted at the top.
- **Drag-and-Drop Reordering:** Long-press to reorder tracks in the queue with edge auto-scroll, plus **Play Next**, **Add to Queue**, **Remove**, and **Clear Queue**.
- **Session Persistence:** Automatically saves and restores your queue and playback position across app restarts.

### Library, Playlists & Stats
- **Playlist Management:** Create, rename, delete, and manage up to 100 local playlists (500 tracks per playlist).
- **Playlist Link Importer:** Paste any public **YouTube**, **YouTube Music**, or **Spotify** playlist URL to automatically extract tracks and match them on-device.
- **CSV & JSON Backup:** Import and export individual playlists as CSV files, or export/restore your entire library (playlists, liked songs, and history) as JSON.
- **Liked Songs, History & Listening Stats:** Local favorites, playback history, listening analytics, and an auto-generated **My Top 50 Songs** playlist.

### Privacy-First Architecture
- No Google sign-in, no OAuth tokens, and no third-party analytics or tracking SDKs.
- All playlists, liked songs, listening history, and settings are stored locally on your device using Room and `SharedPreferences`.

---

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material 3
- **Media Engine:** AndroidX Media3 (`ExoPlayer`, `MediaSessionService`, `MediaController`)
- **On-Device Extraction:** NewPipeExtractor, OkHttp
- **Local Storage:** AndroidX Room (SQLite), SharedPreferences
- **Networking & Image Loading:** Retrofit, Coil
- **Minimum SDK:** Android 8.0 (API 26)

---

## Project Structure

```text
musica/
├── android/
│   └── app/src/main/java/com/musica/app/
│       ├── data/
│       │   ├── extractor/     # On-device audio stream & playlist URL extraction
│       │   ├── local/         # Room database, DAOs, CSV/JSON backup, AppSettings
│       │   ├── model/         # Domain models (Song, Playlist, etc.)
│       │   ├── remote/        # Retrofit API client
│       │   └── repository/    # Library & Search repositories
│       ├── navigation/        # Compose navigation graph
│       ├── player/            # MediaSessionService, PlaybackViewModel, NowPlayingScreen
│       └── ui/                # Home, Explore, Search, Library, Playlist, History, Stats, Settings
└── backend/                   # Lightweight FastAPI metadata/search service