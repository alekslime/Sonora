<div align="center">

<img src="art/readme/icon.png" width="112" alt="SONORA icon: a glass lens with sound bars over violet, magenta and ember light">

# SONORA

**An offline music player for Android, made of liquid glass.**

<sub>Your files. Your covers. No accounts, no network, no tracking.</sub>

<br>

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white) ![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white) ![Media3](https://img.shields.io/badge/Media3%20ExoPlayer-1a1625?style=flat-square) ![Android 8+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white) ![Offline](https://img.shields.io/badge/offline-always-E2489C?style=flat-square)

<br>

<img src="art/readme/hero.jpg" alt="SONORA on a phone: Home with recent TOOL, Gojira and Opeth albums, Now Playing on Lateralus, and the TOOL artist page">

</div>

<br>

SONORA plays the music already on your phone and makes it look like it deserves to. Every screen takes its colour from the cover that is playing. Glass panels blur the art behind them. The whole interface moves on springs, so it follows your thumb instead of snapping between states.

<br>

## In motion

<p align="center">
  <img src="art/readme/flight.gif" width="30%" alt="Tapping Lateralus on Home: the cover flies into the album page, which scrolls under a glass title bar and flies back">
  &nbsp;
  <img src="art/readme/player.gif" width="30%" alt="Opening Now Playing on TOOL's Schism, swiping the cover to skip to The Grudge and back, then pulling the player down">
  &nbsp;
  <img src="art/readme/viz.gif" width="30%" alt="The visualizer crossfading from waves to radial bars to a scope and a particle storm">
</p>

<p align="center"><sub><b>Cover flight</b>: the album art becomes the page &nbsp;·&nbsp; <b>Swipe to skip</b>: the cover is the control &nbsp;·&nbsp; <b>Visualizer</b>: swipe between shows</sub></p>

<br>

## Listen

<img src="art/readme/row-listen.jpg" alt="Now Playing on TOOL's Schism, the radial bars visualizer, and the queue for Lateralus">

- **Now Playing** puts the cover full screen with a bare glass transport on top. Swipe the cover to skip and long-press it for the visualizer.
- **The visualizer** draws from the decoded audio itself, in sync with playback. It has several shows, including waves, radial bars, a scope and a particle storm; swipe to change.
- **The live queue** takes Play next and Add to queue from any song. Drag rows to reorder and swipe left to remove, all without interrupting the song that is playing.
- **Lyrics** come from `.lrc` files in a folder you pick, or from tags embedded in MP3, FLAC, Ogg/Opus and M4A files. Synced lyrics highlight in time; tap a line to jump there.

## Browse

<img src="art/readme/row-library.jpg" alt="Home with recent metal albums, the Lateralus album page, and the TOOL artist page">

- **Home** brings back what you played late last night, with Liked songs one tap away.
- **Album, artist and playlist pages** sit on their own cover. The art flies in from the tile you tapped, drifts as you scroll, and gives way to a glass title bar.
- **Search** groups songs, albums and artists as you type. Every song row has a ⋯ menu and a long-press.
- **Covers** that came from video frames have their black letterbox bars trimmed off.

## Tune

<img src="art/readme/row-tune.jpg" alt="Audio Studio with a bass boost curve, the sleep timer sheet, and Home in the light theme">

- **Audio Studio** has a 10-band equalizer with presets, a preamp, ReplayGain volume normalization, gapless playback and crossfade, and shows the format of the playing file.
- **The sleep timer** stops after a set time or at the end of the current song, easing the volume down first.
- **Light and dark themes** use the same glass. Reduce motion calms the visualizer and animations for anyone who wants less movement.
- **Three-finger gestures**: hold anywhere for the visualizer, or swipe up in the player for Audio Studio.

<br>

## Under the hood

| Layer | Built with |
|:--|:--|
| **UI** | Jetpack Compose and Material 3, Haze blur, shared-element cover flights, Android 14 predictive back |
| **Playback** | Media3 ExoPlayer in a foreground service with notification and lock-screen controls |
| **Library** | MediaStore scan with an in-memory index; works with a built-in demo library before you grant access |
| **Artwork** | Sized, cached covers; colours picked from the art; backdrops pre-blurred off the main thread |
| **Audio** | Custom EQ and preamp chain, ReplayGain parsing (ID3, Vorbis comments, M4A), crossfade engine |
| **Privacy** | The app declares no internet permission, so nothing can leave the device |

<br>

## Build

Requires JDK 17 and the Android SDK (platform 34, build-tools 34.0.0).

```sh
./gradlew assembleDebug                 # debug APK
./gradlew installDebug                  # build and install on a connected device
./gradlew testDebugUnitTest             # unit tests
./gradlew assembleRelease               # R8-minified release build
```

The release build is signed with the debug key for now.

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

</details>

<br>

<div align="center">
<sub>Screenshots: TOOL, Gojira, Opeth and System Of A Down, playing on a Galaxy A17.</sub>
</div>
