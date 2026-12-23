# SONORA

<img src="art/sonora-icon-round.png" width="128" alt="SONORA icon: a sun of sound bars around a glass core">

A premium, offline-first Android music player built around the feeling of
physical records. Kotlin + Jetpack Compose. No accounts, no network, no
tracking.

## Milestones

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

## Build

Requirements: JDK 17, Android SDK with platform 34 and build-tools 34.0.0.

```sh
./gradlew assembleDebug
```

Install on a connected device or emulator:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Release build (R8-minified, about 3 MB, signed with the debug key):

```sh
./gradlew assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

Run unit tests:

```sh
./gradlew testDebugUnitTest
```

## Project layout

- `app/src/main/java/com/sonora/theme/` — M0 design system.
- `app/src/main/java/com/sonora/data/` — models, mock + MediaStore libraries, artwork pipeline, prefs.
- `app/src/main/java/com/sonora/detail/` — album detail.
- `app/src/main/java/com/sonora/nowplaying/` — Obsidian glass Now Playing, queue sheet, options sheet, liked songs, transport state.
- `app/src/main/java/com/sonora/playback/` — M6 background service, controller bridge, orchestrator, crossfade, formats.
- `app/src/main/java/com/sonora/liquid/` — Liquid visualizer, presets, mock + real spectrum.
- `app/src/main/java/com/sonora/studio/` — Audio Studio config, screen, M5 effects bridge.
- `app/src/main/java/com/sonora/gesture/` — three-finger state machine, layer and config.
- `app/src/main/java/com/sonora/browse/` — compact list/grid browsing, library gate.
- `app/src/main/java/com/sonora/components/` — shared composables; `Kit.kt` holds the headers, search field, tabs, buttons and empty states every screen uses.
- `app/src/main/java/com/sonora/settings/` — Settings sheet.
