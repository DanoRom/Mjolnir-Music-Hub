# Mjolnir Music Player

A music player for your own files, on Android and Windows, from one Kotlin
codebase. Jet black, midnight blue, Ferrari red and burgundy, with Thor's hammer.

## What it does

- **Library**: songs, albums, artists and genres, with instant search. Tags are
  sorted into fixed genres (Rock, Hard Rock, Metal, Blues, Jazz, ...).
- **Playback**: queue, seek, shuffle, repeat. On Android it continues in the
  background, with notification, lock-screen and headset controls.
- **Equalizer**: 10 bands of ±15 dB, bass boost and 11 presets, with a limiter
  against clipping. It is the same software equalizer on every device.
- **Cover art**: from the files, otherwise looked up on MusicBrainz and the
  Cover Art Archive. For that lookup, artist and album names are sent to
  MusicBrainz.

Not there yet: playlists, custom equalizer presets, a customizable interface,
and M4A/AAC playback on Windows (Android plays them).

## Install

Every push is built by GitHub. Open the latest green run under **Actions** and
download from its **Artifacts**:

- `mjolnir-debug-apk`: unzip on the phone and open the `.apk`.
- `mjolnir-windows-installer`: unzip on the PC and run the `.msi`.

## Build it yourself

Needs JDK 17, plus the Android SDK for the phone app.

```bash
./gradlew :composeApp:run              # start on the desktop
./gradlew :composeApp:desktopTest      # tests
./gradlew :composeApp:assembleDebug    # Android APK
./gradlew :composeApp:packageMsi       # Windows installer, on Windows
```

## How it is put together

Everything is in `composeApp/src`:

| Part | `commonMain` (shared) | `androidMain` | `desktopMain` |
| --- | --- | --- | --- |
| Interface | `ui/` | `MainActivity` | `main.kt` |
| Playback | `player/PlayerEngine` | Media3 ExoPlayer in `playback/MjolnirPlaybackService` | `player/DesktopPlayer` on Java Sound |
| Equalizer | `audio/BiquadEqualizer` | plugged in by `audio/EqAudioProcessor` | plugged in by `player/PcmDecoder` |
| Finding music | `data/metadata/LibraryScanner` | MediaStore | folder walk, jaudiotagger |
| Database | `data/db/` (Room, SQLite FTS4 for search) | | |
| Cover art | `data/albumart/ArtWorker` | | |

Track lists are read from the database a page at a time and a queue holds at
most 1,000 songs, so the size of the library does not affect the interface.
`LibraryTest` checks this with 100,000 tracks.
