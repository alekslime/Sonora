# Roadmap

Next up after the M20 redesign. Visual polish of the browsing screens comes first; these follow.

## Features

- [ ] **Real queue editing**: Play next, Add to queue, drag to reorder, swipe to remove, all changing actual playback (the old reorder/remove only edited a local copy and was removed in M20).
- [ ] **Song long-press menu**: Play next, Add to queue, Add to playlist, Go to album, Go to artist.
- [ ] **Recently added**: a Home section and a Library sort for newly copied music.
- [ ] **Grouped search**: songs, albums and artists as you type, not just a filter on the current tab.

## Fixes and performance

- [ ] **Baseline profile**: profileinstaller is in, but no profile is generated yet; precompile startup and scrolling.
- [ ] **Visualizer retry loop**: when the system visualizer is unavailable it retries every 2 s forever; back off and stop.
- [ ] **Cold-start covers**: prefetch the first screen's artwork during the splash.

## Release

- [ ] **Release signing key**: release builds are signed with the debug key; needed for the Play Store and safe updates.
- [ ] **Android Auto and a home-screen widget** on top of the existing playback service.
- [ ] **Test on a real device**: emulator frame stats can't judge smoothness (software rendering).
