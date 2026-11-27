# MeeTune

Unofficial music player. Audio is streamed from YouTube (via NewPipeExtractor). It is not affiliated with
YouTube or Google, it may break whenever YouTube changes its internals, and it may go against YouTube's terms
of service. Personal and educational use only. No ads, no analytics, no Firebase.

## Build
Push to GitHub: Actions > "Build debug APK" produces `app-debug.apk` (Artifacts).
Locally: `gradle :app:assembleDebug` (JDK 17, Android SDK 35).

## Status
Phase 1+2 written, not yet compiled: glass UI, Dynamic Island, search, playback, autoplay (related songs),
synced lyrics (LRCLIB, cached), Room (likes, playlists, history), offline downloads (WorkManager),
shuffle/repeat, sleep timer, 4x2 home-screen widget.
Not done: real backdrop blur, YouTube Music account sign-in, YouTube Music lyrics fallback, Inter font,
album/artist pages.
