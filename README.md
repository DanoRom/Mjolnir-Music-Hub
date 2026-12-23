# Mjolnir Music Player

A music player for your own files, on Android and Windows, from one Kotlin
codebase, plus a web version in a single HTML file. Jet black, midnight blue,
Ferrari red and burgundy, with Thor's hammer.

## What it does

- **Library**: songs, albums, artists, genres and playlists, with instant
  search, five sort orders, favorites, and a Home screen with what you played
  recently and most.
- **Playback**: play next, queue editing, shuffle, repeat and a sleep timer. It
  continues where you left off, and on Android in the background with
  notification, lock-screen and headset controls.
- **Equalizer**: 10 bands of +-15 dB, preamp and bass boost with the resulting
  curve, 11 presets plus your own, and a limiter against clipping. It is the
  same software equalizer on every device.
- **Your way**: highlight color, cover size, compact lists, live spectrum, and
  which tabs are shown in what order. Wide windows get a side bar and a
  permanent player.
- **Cover art**: from the files, otherwise looked up on MusicBrainz and the
  Cover Art Archive. That sends artist and album names to MusicBrainz and can be
  turned off in Settings.

On the desktop, Space plays or pauses, Ctrl with an arrow key skips, and Escape
goes back. Not there yet: M4A/AAC playback on Windows (Android plays them).

## Install

- **Android**: [Mjolnir.apk](https://github.com/DanoRom/Mjolnir-Music-Hub/releases/latest/download/Mjolnir.apk)
- **Windows**: [Mjolnir.msi](https://github.com/DanoRom/Mjolnir-Music-Hub/releases/latest/download/Mjolnir.msi)
- **Browser**: [Mjolnir.html](https://github.com/DanoRom/Mjolnir-Music-Hub/releases/latest/download/Mjolnir.html), nothing to install

Download and open. Android and Windows warn about apps from outside their stores.

### The web version

[`web/mjolnir.html`](web/mjolnir.html) is the whole thing: open it and pick your
music folder. The files are played straight from your device, and the page is not
allowed to use the internet at all. It has the same equalizer, presets, genres
and look, and also plays M4A wherever the browser does.

- Chrome and Edge can remember the folder. Other browsers ask for it each time,
  but keep favorites, playlists, presets and the queue.
- It does not look up missing covers online, and it does not share its library
  with the installed apps.
- `node web/test.mjs` tests it (needs `npm install --no-save playwright-core` and
  Chrome: `PLAYWRIGHT=playwright-core CHANNEL=chrome`).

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
