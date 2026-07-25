# Mjolnir — Audiophile Music Player

> A high-performance, audiophile-grade music player inspired by Poweramp — for
> **Android and Windows (desktop) from one shared codebase**. Built for
> professional music lovers with a deeply modular UI, a multi-band DSP
> equalizer, and a library engine that scales to **100,000+ local tracks**.

<p align="center"><b>Jet Black · Midnight Blue · Ferrari Red · Burgundy Red</b></p>

---

## Cross-platform architecture

Mjolnir is a **Kotlin Multiplatform + Compose Multiplatform** project. The UI,
library schema, presets, and domain logic are written once in `commonMain` and
compiled for both targets. Only the pieces that genuinely differ per OS sit
behind `expect`/`actual` boundaries.

| Concern | `commonMain` (shared) | Android `actual` | Windows / desktop `actual` |
| --- | --- | --- | --- |
| UI (theme, EQ, faders, presets) | ✅ Compose Multiplatform | hosts in an Activity | hosts in a `Window` |
| Library schema (Room) | ✅ entities · DAOs · FTS | `Context` DB builder | file-path DB builder |
| EQ presets + genre classifier | ✅ | — | — |
| **Audio DSP** | `AudioEqualizer` interface | native `audiofx` Equalizer + BassBoost | **software biquad filter bank** |
| Tag reading | `AudioTagReader` interface | `MediaMetadataRetriever` | jaudiotagger |
| File scanning | `LibraryScanner` (batching/interning) | `MediaStore` | filesystem walk |
| Cover-art fetch | `MusicBrainzClient` (Ktor) | OkHttp engine | CIO engine |

The **same** `EqualizerScreen` composable you see runs on both platforms; the
only difference is which `AudioEqualizer` gets injected.

---

## Design language

| Role | Color | Hex |
| --- | --- | --- |
| Backgrounds | Jet Black | `#0A0A0B` |
| Primary surfaces / panels | Midnight Blue | `#0F1A2E` |
| Active states / highlights | Ferrari Red | `#FF2800` |
| Secondary accents / borders | Burgundy Red | `#7B1E2B` |

The **Mjolnir (Thor's Hammer)** mark is drawn in Compose code (`ui/components/
MjolnirMark.kt`) so it renders identically on every platform, and appears as the
Android adaptive launcher icon.

---

## Module layout

```
composeApp/
├── build.gradle.kts                 # KMP: androidTarget + jvm("desktop")
└── src/
    ├── commonMain/kotlin/com/mjolnir/musicplayer/
    │   ├── ui/                       # === SHARED UI ===
    │   │   ├── App.kt                #   root composable (both platforms)
    │   │   ├── theme/                #   Mjolnir palette · theme · type
    │   │   ├── components/MjolnirMark.kt
    │   │   └── equalizer/            #   EqualizerScreen · VerticalFader · VM
    │   ├── audio/                    # === AUDIO ENGINE ===
    │   │   ├── AudioEqualizer.kt      #   platform-agnostic DSP contract
    │   │   ├── EqPresets.kt           #   curated genre presets
    │   │   └── InMemoryEqualizer.kt   #   backend-free default/fallback
    │   ├── data/
    │   │   ├── db/                    # === LIBRARY DATABASE (Room KMP) ===
    │   │   │   ├── MjolnirDatabase.kt  #   @ConstructedBy KMP database
    │   │   │   ├── entity/ · dao/ · relation/
    │   │   │   └── DatabaseFactory.kt  #   shared build step (bundled SQLite)
    │   │   ├── metadata/              # === METADATA PIPELINE ===
    │   │   │   ├── GenreClassifier.kt  #   strict genre bucketing
    │   │   │   ├── LibraryScanner.kt   #   incremental, batched indexing
    │   │   │   └── ParsedTrack.kt      #   + AudioTagReader / MediaSource ifaces
    │   │   └── albumart/MusicBrainzClient.kt   # Ktor cover-art client
    │   └── platform/Platform.kt       # expect: platformName · rememberAudioEqualizer
    │
    ├── androidMain/kotlin/…           # === ANDROID BACKENDS ===
    │   ├── MainActivity.kt
    │   ├── audio/AudioFxEqualizer.kt   #   native audiofx DSP
    │   ├── data/metadata/Android{MediaSource,TagReader}.kt
    │   ├── data/db/DatabaseBuilder.android.kt
    │   └── playback/MjolnirPlaybackService.kt  # Media3
    │
    └── desktopMain/kotlin/…           # === WINDOWS / DESKTOP BACKENDS ===
        ├── main.kt                    #   Compose Window entry point
        ├── audio/Biquad.kt            #   RBJ biquad filter
        ├── audio/BiquadEqualizer.kt   #   real 10-band software EQ + bass shelf
        ├── data/metadata/Desktop{MediaSource}.kt · JAudioTaggerReader.kt
        └── data/db/DatabaseBuilder.desktop.kt
```

---

## Library database schema (metadata engine)

One schema, compiled for both platforms; engineered so a 100k+ track library
renders instantly and re-scans cheaply.

```mermaid
erDiagram
    ARTIST ||--o{ ALBUM  : "releases"
    ARTIST ||--o{ TRACK  : "performs"
    ALBUM  ||--o{ TRACK  : "contains"
    GENRE  ||--o{ TRACK  : "buckets"
    PLAYLIST ||--o{ PLAYLIST_TRACK : "orders"
    TRACK    ||--o{ PLAYLIST_TRACK : "member of"
    TRACK  ||--|| TRACK_FTS : "indexed by"

    ARTIST { long id PK  string name UK  string sort_name  string mbid }
    ALBUM  { long id PK  string title  long artist_id FK  int year  string art_uri  int art_state }
    GENRE  { long id PK  string canonical_name UK  int sort_order }
    TRACK  {
        long id PK  string content_uri UK  long date_modified
        string title  string title_key
        long album_id FK  long artist_id FK  long genre_id FK
        long duration_ms  int sample_rate_hz  int bit_depth
        string codec  bool is_lossless
    }
    TRACK_FTS { string title  string title_key }
    PLAYLIST { long id PK  string name }
    PLAYLIST_TRACK { long playlist_id FK  long track_id FK  double position }
```

**What makes it scale**

| Concern | Mechanism |
| --- | --- |
| 100k rows, no list lag | narrow `TrackListItem` projections + `LIMIT/OFFSET` windows (Android adds Paging 3). |
| Instant global search | external-content **FTS4** table (`tracks_fts`) instead of `LIKE '%q%'`. |
| Cheap re-scans | `content_uri` UNIQUE + `date_modified` incremental key; unchanged files skipped. |
| Fast browsing joins | composite indices on `(album_id, disc_no, track_no)`, `artist_id`, `genre_id`, `title_key`. |
| Clean genre browser | `GenreClassifier` normalizes free-form tags into strict canonical buckets. |

---

## Core audio engine

- **`AudioEqualizer`** — the shared contract the UI drives, always in dB.
- **Android** implements it over the native `Equalizer` + `BassBoost` effects,
  bound to the ExoPlayer session so processing runs in the system audio server.
- **Windows/desktop** has no OS graphic EQ, so Mjolnir does the DSP itself:
  `BiquadEqualizer` is a genuine cascade of 10 peaking biquad filters (RBJ
  cookbook coefficients) plus a dedicated low-shelf bass-boost stage, per
  channel — `processFrame(l, r)` is the audio-thread hot path.
- **Presets** (`EqPresets`) ship curated genre curves — Rock, Hard Rock, Metal,
  Blues, Jazz, Classic Rock, Pop, Electronic, Classical, plus a dedicated Bass
  Boost — resampled to each backend's band count.

---

## Building & running

Requires JDK 17.

```bash
# Windows / desktop
./gradlew :composeApp:run

# Android (device/emulator connected)
./gradlew :composeApp:installDebug

# Package a native Windows installer (.msi / .exe)
./gradlew :composeApp:packageMsi
```

> **Note:** on **Android**, playback is real: pick a local audio file with
> **Choose Song** and the native Equalizer/BassBoost is bound to that same
> ExoPlayer session, so the faders and presets are audible on whatever's
> playing. **Desktop** still only shows the standalone EQ demo — the biquad
> DSP exists but isn't yet wired to an actual audio output pipeline. Full
> library browsing/queueing is not built on either platform yet.
> Multiplatform library versions (Room KMP, Compose Multiplatform) are on the
> current alpha/stable train and may need alignment for your toolchain.
