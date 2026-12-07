# ASTRAL ECLIPSE X ULTRA — build & validation report

Derived from Martinikaws/Astral (GPL-3.0, LICENSE and THIRD_PARTY_NOTICES.md unchanged). Source of this fork must remain GPL-3.0 and be published with any APK you distribute.

## What was actually changed
1. `base/app/src/main/java/com/music/spotui/ui/components/EclipseSeekBar.kt` (new): glowing purple→cyan waveform seek bar, springy glowing thumb, haptic tick every 2.5% while scrubbing, loudness-reactive breathing via `TrackAudioSync.peekMotion` (only when Astral already holds analysis for the track), animation off in Astral's battery saver, redraw clock via the app's own `rememberFrameClock` (respects its energy policy). Same contract and accessibility semantics as before.
2. `ui/screens/PlayerScreen.kt`: `SpotifySeekBar` now delegates to `EclipseSeekBar`. It is used by the Classic-family player, the music-video player and the podcast player, so those get the new bar.
3. `base/app/build.gradle.kts`: application ids moved to `app.astral.eclipsex[.beta|.overdev|.automixlab]` (installs next to original Astral), label "Eclipse X", APK name `AstralEclipseX`, and the in-app updater repo default set to empty (updater off, so the fork never offers the original's APKs).
4. `.github/workflows/build-eclipsex.yml` (new): JDK 21 + Android SDK 37 → ARM64 release APK → uploaded artifact.

## NOT done (the full redesign requested was not implemented)
Home/Search/Library/Settings/Playlist/Album/Artist screens, mini player, nav bar, lyrics, icons, typography, dialogs, new visual styles, album-color extraction and glass effects were NOT redesigned. Astral already ships these via its Looks (Glassify, LiquidMusic, Squared, etc., Haze-based); I did not add a new Look because 78+ exhaustive `when` sites would need editing without a compiler to catch mistakes. The Squared look keeps its own existing waveform bar (`GlassProgressBar`, `ScrollingWaveformSeekBar`); I did not replace it.

## Not validated
- Nothing was compiled or run: no Android SDK/Gradle/network here. The new file was checked by reading the APIs it uses in the source (TrackAudioSync, EnergySettings, rememberFrameClock, MusicVideoController, R.string), not by a compiler. Expect possible compile errors on first CI run; the log will say where.
- The workflow itself has never run. Platform/build-tools availability, R8 memory on the runner, and the release build task are untested.
- No screenshots, no 120 Hz/battery/GPU measurements.
- Spotify sign-in with the new package id: not tested. Sign-in is in-app, but sessions don't carry over from the original, and I did not audit every use of the package name.
- Wear OS companion (`base/wear`) still targets the original `app.astral` id and is not built here; it won't pair with this build.
- Unit tests (e.g. UpdateCheckerTest) were not run or adjusted.
