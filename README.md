<div align="center">

<img src="art/readme/banner.gif" alt="Spindle: the app icon assembles itself, a black record with an orange label spinning into place on a bone tile, beside the SPINDLE wordmark">

<br><br>

**An offline music player for Android, pressed like a record.**

<sub>Your files. Your covers. No accounts, no tracking. The only thing that goes online is a lyrics lookup you can turn off.</sub>

<br>

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white) ![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white) ![Media3](https://img.shields.io/badge/Media3%20ExoPlayer-141414?style=flat-square) ![Android 8+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white) ![Offline](https://img.shields.io/badge/offline-first-E4572E?style=flat-square)

<br>

<img src="art/readme/hero.jpg" alt="Spindle on a phone: Home continuing TOOL's Schism, the Lateralus album page with its record sliding out of the sleeve, and Now Playing on Schism">

</div>

<br>

Spindle plays the music already on your phone and dresses it like a record. The palette comes from the app icon: warm black, bone paper, and one label orange that marks only what is playing. Glass panels blur the cover behind them. Album pages read like the back of a sleeve, with the record sliding out of the cover and the songs split into side A and side B. The whole interface moves on springs, so it follows your thumb instead of snapping between states.

<br>

## In motion

<p align="center">
  <img src="art/readme/flight.gif" width="23%" alt="Tapping Lateralus on Home: the cover flies into the album page, which scrolls under a glass title bar and flies back">
  &nbsp;
  <img src="art/readme/record.gif" width="23%" alt="The Lateralus album page while Disposition plays: the record turns beside the cover, stops when paused and starts again on play">
  &nbsp;
  <img src="art/readme/player.gif" width="23%" alt="Opening Now Playing on Disposition, swiping the cover to skip to Parabol and back, then pulling the player down">
  &nbsp;
  <img src="art/readme/viz.gif" width="23%" alt="The visualizer moving from waves to radial bars to a scope">
</p>

<p align="center"><sub><b>Cover flight</b>: the art becomes the page &nbsp;·&nbsp; <b>The record turns</b> while it plays &nbsp;·&nbsp; <b>Swipe to skip</b>: the cover is the control &nbsp;·&nbsp; <b>Visualizer</b>: swipe between shows</sub></p>

<br>

## Side A · Listen

<img src="art/readme/row-listen.jpg" alt="Now Playing on TOOL's Schism with the orange play button, the queue for Lateralus, and the radial bars visualizer">

- **Now Playing** puts the cover full screen with a bare glass transport on top; the play button is the one orange control. Swipe the cover to skip and long-press it for the visualizer.
- **The visualizer** draws from the decoded audio itself, in sync with playback. It has several shows, including waves, radial bars, a scope and a particle storm; swipe to change.
- **Shuffle** plays every song once before any repeats and keeps the same artist apart. Liked songs come up a little sooner, and Previous goes back to the song you actually heard. Shuffle by album plays whole albums in a random order; pick it from the shuffle toggle in the player's options.
- **The live queue** takes Play next and Add to queue from any song. Drag rows to reorder and swipe left to remove, all without interrupting the song that is playing.
- **Lyrics** come from `.lrc` files in a folder you pick, from tags embedded in MP3, FLAC, Ogg/Opus and M4A files, or are found automatically on [LRCLIB](https://lrclib.net) in the background: the playing song and the next ones on any connection, the rest of the library slowly on Wi-Fi. Every answer is kept on the phone, including "none found" (asked again after two weeks) and "instrumental", and the lyrics page says which it is. Synced lyrics highlight in time; tap a line to jump there. Settings → Find lyrics online turns it off.

## Side B · Browse

<img src="art/readme/row-browse.jpg" alt="Home with Continue listening on Schism and recent metal albums, the Lateralus album page with side A, and the TOOL artist page">

- **Home** picks up where you left off: the record slides out of the cover on the Continue listening card and turns while it plays.
- **Album pages** are laid out like a sleeve. The record slides out of the cover, the songs are split into side A and side B (A1, A2… B1…), a second disc gets sides C and D, and the playing song swaps its number for a small turning record.
- **Artist and playlist pages** follow the same style, with orange section labels. An artist's page also lists the records they are a guest on. Covers fly in from the tile you tapped and the title bar comes in as you scroll.
- **Search** groups songs, albums and artists as you type. Every song row has a ⋯ menu and a long-press.

## Side C · Your library

<img src="art/readme/row-library.jpg" alt="Library search showing TOOL's albums, the tool playlist with a record sliding out of its cover, and Home in the light theme">

- **The library** has songs, albums, artists, playlists and folders, with sorting and a fast scroller. Music you copy to the phone shows up by itself. Folders follow the phone's own folders, handy when tags are a mess, and play everything inside them as one queue. Wherever the playing song shows up in a list, a record turns on its cover.
- **Playlists** keep your order, take a description and can be shuffled or played whole. They also move in and out as `.m3u` files: import one from the Playlists tab, or save one from its page for other players and computers.
- **The home-screen widget** shows the cover with the record slid out (further while it plays), the song, and play and skip buttons. With nothing loaded it shows the last session, and Play carries on from there.
- **Speaks your language:** English, German, Spanish and Albanian, following the phone or Android 13's per-app language setting (Settings → Language).
- **Speed and pitch** sit in the player's options: speeds from 0.75× to 1.5× and pitch in semitones, each without changing the other. The sleep timer can also stop **at the end of the album**.
- **Edit details** fixes a song's title, artist or album from its menu, for one song or the whole album. Tidy up strips "(Official Video)", "- Topic" and "VEVO" and splits "Artist - Title". Spindle keeps the changes itself, so your files are never rewritten and every edit can be undone.
- **Your year in music** counts hours and plays and picks your top artists and songs, the album of the year, your longest streak and your busiest day. Share it as a picture with the record sliding out of the cover. It's all counted on the phone.
- **Back up and restore** puts likes, playlists, history, listening stats and settings in one file. Songs are matched again by their tags, so a backup still works after a rescan or on a new phone.
- **The light theme** swaps warm black for bone paper and ink and keeps the same glass.

## Side D · Tune

<img src="art/readme/row-tune.jpg" alt="Audio Studio with a bass boost curve, the sleep timer sheet, and Settings in the light theme">

- **Audio Studio** has a 10-band equalizer with presets, a preamp, ReplayGain volume normalization, gapless playback, crossfade, and a vinyl scratch (songs start and end with a DJ scratch and slow down like a record, albums only at the end of each side), and shows the format of the playing file.
- **The sleep timer** stops after a set time or at the end of the current song, easing the volume down first.
- **Crash reports** are written on the phone and stay there until you choose to share one from Settings.
- **Three-finger gestures**: hold anywhere for the visualizer, or swipe up in the player for Audio Studio. Reduce motion calms the visualizer and animations.

## In the car

- **Android Auto** shows Spindle on the car's screen with Recent, Albums, Artists and Playlists tabs. Liked songs come first under Playlists, every artist has a Shuffle row, and albums show as a grid of covers.
- **Voice**, in the car or on the phone: "play Lateralus on Spindle", "play Schism by TOOL", "play Gojira", "play my liked songs", or just "play music on Spindle" to shuffle everything. Spindle uses the Assistant's hints to tell the album Lateralus from the song, and matching happens on the phone with no internet connection.
- **Play when connected**: pick your car or speaker once in Settings, and Spindle carries on where you left off when it connects. It waits until sound is actually going out over Bluetooth, so a car that only connects for calls stays silent, and it never talks over music that is already playing.
- **Driving mode** shows the song in big type with three huge buttons, and a swipe anywhere skips. It's always dark and keeps the screen on, with a landscape layout for dashboard mounts. Open it from the player's options or from Settings, In the car.
- **Calls and directions**: music pauses for a call and comes back when it ends, and drops under spoken directions instead of stopping. This also works in the middle of a crossfade.
- **Play with nothing loaded** picks up the last session where it stopped. The car drives the same queue as the phone, so skipping, likes and history stay in step.

<br>

## Under the hood

| Layer | Built with |
|:--|:--|
| **UI** | Jetpack Compose and Material 3, Haze blur, Barlow type, shared-element cover flights, Android 14 predictive back |
| **Playback** | Media3 ExoPlayer in a foreground service with notification and lock-screen controls; a media library session for Android Auto |
| **Library** | MediaStore scan with an in-memory index; works with a built-in demo library before you grant access |
| **Artwork** | Sized, cached covers; colours picked from the art; backdrops pre-blurred off the main thread |
| **Audio** | Custom EQ and preamp chain, ReplayGain parsing (ID3, Vorbis comments, M4A), crossfade engine |
| **Your data** | Backups as one JSON file with songs matched by tags; crash reports kept on the device |
| **Privacy** | The only network use is the lyrics lookup (artist, title, album and length to LRCLIB), and Settings turns it off |

<br>

## Build

Requires JDK 17 and the Android SDK (platform 36, build-tools 34.0.0).

```sh
./gradlew assembleDebug                 # debug APK
./gradlew installDebug                  # build and install on a connected device
./gradlew testDebugUnitTest             # unit tests
./gradlew assembleRelease               # R8-minified release build
```

`assembleRelease` signs with your own key when `sonora.storeFile`, `sonora.storePassword`, `sonora.keyAlias` and `sonora.keyPassword` are set in `~/.gradle/gradle.properties`; without them it falls back to the debug key.

<details>
<summary><b>Project layout</b></summary>
<br>

| Package | What lives there |
|:--|:--|
| `theme/` | Colours, type, shapes, motion and theme modes |
| `components/` | The glass kit: panels, sheets, sliders, switches, the EQ, cover art and the shared UI pieces in `Kit.kt` |
| `home/` | Home and the floating glass chrome (tabs, mini-player, search) |
| `browse/` | Library, Liked, artist and playlist pages, song rows and menus, the welcome screen |
| `detail/` | Album pages and the shared art-page header |
| `nowplaying/` | The player, mini-player, queue, lyrics, sleep timer, likes, history and stats |
| `liquid/` | The visualizer engine and its shows |
| `studio/` | Audio Studio, effects, ReplayGain and output routes |
| `playback/` | The playback service, orchestrator, crossfade and format detection |
| `gesture/` | The three-finger gesture state machine |
| `data/` | Models, the MediaStore and demo libraries, artwork pipeline and preferences |
| `settings/` | The Settings sheet |

</details>

<details>
<summary><b>Milestones</b></summary>
<br>

- M0 — Brand and design system. (done)
- M1 — Shelf prototype (mock library, perspective stack, album detail). (done)
- M2 — Now Playing: clean player (artwork, shuffle/repeat, transport). (done)
- M3 — Liquid visualizer (AGSL shader + Canvas fallback, presets, touch-to-exit). (done)
- M4 — Audio Studio (10-band EQ, presets, ReplayGain, gapless/crossfade, output info) + three-finger gesture system. (done)
- M5 — Real local music: MediaStore scan, ExoPlayer engine, embedded art, real EQ/preamp/gapless, real visualizer FFT, saved prefs, demo fallback. (done)
- M6 — Background service, notification/lock-screen controls, ReplayGain parsing, crossfade, format details. (done)
- M7 — Polish: M4A ReplayGain, ID3 unsync, sticky resume after process death, self-calibrating visualizer. (done)
- M8 — Obsidian glass Now Playing (blurred-art backdrop, glass transport, queue sheet, liked songs); Shelf retired, Browse is home. (done)
- M9 — Edge-to-edge player, math visualizer show (Mandelbrot, ribbons, polar scope, star with crossfades and swipe), Obsidian Disc icon. (done)
- M10 — WMP-style signal visualizer (Waves, Bars, Scope, Storm on live waveform+spectrum), self-healing analyzer, signal readout. (done)
- M11 — Home tab (continue, liked rail, recents), Liked tab, floating mini-player, app-scoped demo clock, play history. (done)
- M12 — Songs/artists/playlists library, virtual cross-album queues, save panel, lifetime listening stats. (done)
- M13 — Polish: serif display face, hero transitions, backdrop fade, shimmer covers, haptics, splash, wide adaptivity. (done)
- M14 — Performance: pre-blurred cached backdrops, scoped ticker reads, installable release build. (done)
- M15 — Light theme, marquee titles, fast scroller, scrub bubble, swipe-to-like, pull-to-rescan, skip toast, entrances, tinted glass. (done)
- M16 — Cover-driven colour: vibrant accent from the art tints backdrop, glass, glow, seek bar and mini-player; lavender light theme; contrast pass. (done)
- M17 — Library: case-insensitive sorting, sortable Tracks and Artists, Play all, scroller bubble follows the sort. (done)
- M18 — Now Playing: swipe the cover to skip (tilt, fade, glide-in), with TalkBack actions. (done)
- M19 — Now Playing redesign: shuffle/repeat on the transport, labelled glass dock, "playing from" header, app-wide sleep timer, seek-bar accessibility, rest-scale cover and breathing play glow. (done)
- M20 — Redesign and speed: shared UI kit, rebuilt Home/Library/Liked and album, artist and playlist pages, Settings sheet, new mini-player and queue; 10 Hz clock kept out of composition, sized and cached artwork, library index, saved per-screen state, faster transitions, R8 release build; fixes for resume position, reattaching to live playback and daily stats. (done)
- M21 — Liquid glass: floating blurred mini-player, tab capsule and search circle that fold into one row on scroll; full-bleed cover player with bare transport and a volume slider; album, artist and playlist pages on their own cover with ⋯ song menus; bold sans titles throughout. (done)
- M22 — Sound sun icon: a ring of waveform bars around a glass core on violet, as adaptive, themed (monochrome), splash and notification icons; generated from `art/make_icon.py`. (done)
- M23 — UX pass: shuffle/repeat back on the transport, ⋯ song menu everywhere (album, artist, playlists, like), grouped search, Recently added, accent tokens by role; liquid motion: sliding stretchy tab and segment indicators, springy press, glass sheen, mini-player progress and track transitions, card-style player dismiss, long-press cover for the visualizer. (done)
- M24 — Fluid navigation: spring-driven page, tab and Library pane transitions (interruptible, leaving page on top when going back), Android 14 predictive back (the page shrinks and leans under the thumb), list rows glide on sort, filter and remove, the tab bar floats back with a soft landing, hearts pop on like. (done)
- M25 — Cover flights and living headers: album covers fly from grid tiles, list thumbs, Home and artist shelves into the album page's hero and back (spring bounds, shared element); album, artist and playlist heroes drift at half scroll speed, blur and fade as they leave, titles rise out ahead of them, and the top bar comes in tied to the scroll. (done)
- M26 — Live queue: Play next and Add to queue in every song menu (queued songs play in order, even shuffling), drag to reorder and swipe to remove in the queue sheet, all applied in the service without interrupting the playing song; glass press highlight on song rows, long-press menu on Liked tiles, playlist titles fade ahead of the cover, scrolling titles stay still with animations off. (done)
- M27 — First impressions and late nights: a liquid-glass app icon (glass lens over violet, magenta and ember light, themed-icon layer), an animated splash that melts into the app, a glass welcome screen, designed empty states and a library loading screen; karaoke lyrics from .lrc files in a chosen folder or tags embedded in MP3, FLAC, Ogg/Opus and M4A files (tap a line to jump there); sleep timer adds end of song and a fade-out. (done)
- M28 — Your data: backup and restore of likes, playlists, history, stats and settings with songs matched again by their tags; on-device crash reports shared from Settings; release builds signed with a key kept outside the repo. (done)
- M29 — Pressing 02: a new icon (a black record with an orange label sliding off a bone tile) with a splash that spins it into place; the icon's palette and Barlow type across the app; record sleeves on Home, album and playlist pages; albums listed by side (A1, B1); a turning record on the playing song in every list; orange play button. (done)
- M30 — Ready to publish: renamed Spindle (app ID `app.spindle.player`), version 1.0.0, backups from the SONORA days still restore. (done)
- M31 — Android Auto: browse, search and voice play from the car through the same queue as the phone. (done)
- M32 — Voice play on the phone and in the car, using the Assistant's artist, album, song and playlist hints; plays from the car count toward history and stats. (done)
- M33 — Play when connected: Companion Device Manager wakes Spindle when a chosen car or speaker connects; headless playback keeps the saved Audio Studio settings. (done)
- M34 — Crossfade keeps playing: only the audible player holds audio focus, so calls and directions are handled and the fade is never cut. (done)
- M35 — Driving mode: glanceable screen with huge controls and swipe-to-skip. (done)
- M36 — Home-screen widget with the sliding record, live play state and resume. (done)
- M37 — Folders tab: browse the phone's folders and play or shuffle a whole folder. (done)
- M38 — Smarter shuffle: planned order, artists spread out, liked songs sooner, real Previous, and shuffle by album. (done)
- M39 — Playlist files: import and export `.m3u`, matched by path, file name or tags. (done)
- M40 — Your year in music: per-year counters, a recap screen and a shareable card. (done)
- M41 — Edit details: corrections laid over the scan, tidy-up suggestions, carried in backups. (done)
- M42 — Speed and pitch on both players, and sleep at the end of the album. (done)
- M43 — Release prep: targets Android 16, signed bundle, store graphics and listing, [privacy policy](PRIVACY.md). (done)
- M44 — Test pass: lint clean at API 36 (fixed a crash on Android 14 and older), a way out after refusing audio access for good, and device checks for TalkBack labels and 2x fonts. (done)
- M45 — Translations: German, Spanish and Albanian, with real plurals, per-app language and a completeness test. (done)

</details>

<br>

## Licence

All rights reserved. The code is here to read; using, copying or redistributing any of it needs written permission. Feedback is welcome in the issues. See [LICENSE](LICENSE).

<br>

<div align="center">
<sub>Screenshots: TOOL, Gojira, Opeth, Metallica and System Of A Down, playing on a Galaxy A17.</sub>
</div>
