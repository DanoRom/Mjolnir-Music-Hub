# Mjölnir — Audiophile Music Player

> A high-performance, audiophile-grade music player for Android, inspired by
> Poweramp. Built for professional music lovers with a deeply modular UI, a
> multi-band DSP equalizer, and a library engine that scales to **100,000+
> local tracks** without UI lag.

<p align="center"><b>Jet Black · Midnight Blue · Ferrari Red · Burgundy Red</b></p>

---

## Design language

| Role | Color | Hex |
| --- | --- | --- |
| Backgrounds | Jet Black | `#0A0A0B` |
| Primary surfaces / panels | Midnight Blue | `#0F1A2E` |
| Active states / highlights | Ferrari Red | `#FF2800` |
| Secondary accents / borders | Burgundy Red | `#7B1E2B` |

The **Mjölnir (Thor's Hammer)** motif is the app icon and recurs as the header
mark throughout the interface. The palette is defined once in
[`ui/theme/Color.kt`](app/src/main/java/com/mjolnir/musicplayer/ui/theme/Color.kt)
and flows into the Compose `MaterialTheme` and the XML resources.

---

## Tech stack

- **Kotlin + Jetpack Compose** — Material 3, fully custom-themed.
- **Room** (+ Paging 3, FTS4) — the scalable library index.
- **Media3 / ExoPlayer** — gapless playback + `MediaSession`.
- **`android.media.audiofx`** — native `Equalizer` and `BassBoost` DSP.
- **WorkManager** — background cover-art fetch pipeline.
- **Retrofit / OkHttp / Moshi** — MusicBrainz + Cover Art Archive.
- **Hilt** — dependency injection.

---

## Project structure

```
app/src/main/java/com/mjolnir/musicplayer/
├── MjolnirApp.kt                 # Application, Hilt + WorkManager config
├── MainActivity.kt               # Single-activity host → Equalizer surface
├── audio/                        # === CORE AUDIO ENGINE ===
│   ├── EqualizerController.kt     #   multi-band EQ + bass boost (native DSP)
│   └── EqPresets.kt               #   curated genre-optimized presets
├── data/
│   ├── db/                       # === LIBRARY DATABASE (metadata engine) ===
│   │   ├── MjolnirDatabase.kt
│   │   ├── entity/                #   Track, Album, Artist, Genre, Playlist, EqPreset, TrackFts
│   │   ├── dao/                   #   paged + FTS queries
│   │   └── relation/              #   narrow list projections
│   ├── metadata/                 # === METADATA PIPELINE ===
│   │   ├── MetadataParser.kt      #   reads tags + technical properties
│   │   ├── GenreClassifier.kt     #   strict genre bucketing
│   │   └── LibraryScanner.kt      #   incremental, batched indexing
│   └── albumart/                 # === ALBUM-ART WORKER ===
│       ├── AlbumArtWorker.kt      #   WorkManager background fetch
│       ├── CoverArtApi.kt         #   MusicBrainz + Cover Art Archive
│       └── ArtCache.kt            #   private on-disk art cache
├── di/                           # Hilt modules (data, network)
├── playback/                     # Media3 playback service (DSP-bound)
└── ui/
    ├── theme/                    # Palette, Theme, Typography
    └── equalizer/                # === EQUALIZER UI COMPONENT ===
        ├── EqualizerScreen.kt     #   full themed surface
        ├── VerticalFader.kt       #   custom per-band fader
        ├── EqualizerViewModel.kt
        └── EqualizerState.kt
```

---

## Library database schema (metadata engine)

Designed so a 100k+ track library renders instantly and re-scans cheaply.

```mermaid
erDiagram
    ARTIST ||--o{ ALBUM  : "releases"
    ARTIST ||--o{ TRACK  : "performs"
    ALBUM  ||--o{ TRACK  : "contains"
    GENRE  ||--o{ TRACK  : "buckets"
    PLAYLIST ||--o{ PLAYLIST_TRACK : "orders"
    TRACK    ||--o{ PLAYLIST_TRACK : "member of"
    TRACK  ||--|| TRACK_FTS : "indexed by"

    ARTIST {
        long id PK
        string name UK
        string sort_name
        string mbid
    }
    ALBUM {
        long id PK
        string title
        long artist_id FK
        int year
        string art_uri
        string release_group_mbid
        int art_state
    }
    GENRE {
        long id PK
        string canonical_name UK
        int sort_order
    }
    TRACK {
        long id PK
        string content_uri UK
        long date_modified
        string title
        string title_key
        long album_id FK
        long artist_id FK
        long genre_id FK
        long duration_ms
        int bitrate_kbps
        int sample_rate_hz
        int bit_depth
        string codec
        bool is_lossless
    }
    TRACK_FTS {
        string title
        string title_key
    }
    PLAYLIST {
        long id PK
        string name
    }
    PLAYLIST_TRACK {
        long playlist_id FK
        long track_id FK
        double position
    }
```

**What makes it scale**

| Concern | Mechanism |
| --- | --- |
| 100k rows, zero list lag | Room `PagingSource` + narrow `TrackListItem` projections — only the visible window is materialized. |
| Instant global search | External-content **FTS4** table (`tracks_fts`) instead of `LIKE '%q%'`. |
| Cheap re-scans | `content_uri` UNIQUE + `date_modified` incremental key; unchanged files are skipped. |
| Fast browsing joins | Composite indices on `(album_id, disc_no, track_no)`, `artist_id`, `genre_id`, `title_key`. |
| Concurrent read/write during scan | WAL journal mode; inserts happen in 500-row batches. |
| Clean genre browser | `GenreClassifier` normalizes free-form tags into strict canonical buckets. |

---

## Core audio engine

- **`EqualizerController`** wraps the native `Equalizer` (multi-band graphic EQ)
  and `BassBoost` effects, binding them to the ExoPlayer audio-session id so all
  processing runs in the system audio server. Gains are exchanged with the UI in
  **decibels** and converted to the effects' **millibel** unit internally.
- **`EqPresets`** ships curated, genre-optimized curves (Rock, Hard Rock, Metal,
  Blues, Jazz, Classic Rock, Pop, Electronic, Classical, plus a dedicated Bass
  Boost). Each fixed 10-band curve is resampled to the device's actual band
  count at apply-time.
- **Bass Boost** is a first-class control with its own `0–100%` slider, distinct
  from the low EQ bands.

---

## Equalizer UI component

[`EqualizerScreen`](app/src/main/java/com/mjolnir/musicplayer/ui/equalizer/EqualizerScreen.kt)
is the showcase surface built entirely from the palette:

- Jet-black canvas with midnight-blue, burgundy-bordered panels.
- A horizontally-scrolling bank of custom **`VerticalFader`** controls — each
  with a burgundy rail, a Ferrari-red active fill from the 0 dB reference, a live
  gain read-out, and drag/tap gesture handling.
- A dedicated Ferrari-red **Bass Boost** slider.
- Genre **preset chips** that highlight in Ferrari Red when active.
- A **DSP master toggle** in the Mjölnir-branded header.

---

## Building

Requires Android Studio (Koala+) and JDK 17.

```bash
./gradlew :app:assembleDebug
```

Grant the audio-library permission on first launch; the scanner indexes the
device's music, the metadata pipeline buckets it by genre, and the album-art
worker backfills missing covers.

> **Note:** this repository is the initial project scaffold — the library
> index, metadata pipeline, audio engine, and equalizer UI are implemented;
> full browse/queue navigation is layered on top of this foundation.
