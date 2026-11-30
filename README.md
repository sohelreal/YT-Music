# MusicFlow v2.0 — Zero-API Universal Music & Video Player for Android

MusicFlow v2.0 is a freshly rebuilt, lightweight, zero-API-key Android music and video player powered by **NewPipeExtractor (`v0.27.1`)** and native **Android Media3 ExoPlayer (`MediaSessionService`)**.

## Highlights
- **No YouTube API key required:** Zero Google Cloud setup, zero GitHub Secrets, zero quota errors, zero login.
- **True Screen-Off Background Playback:** Both online YouTube streams and offline local audio files play natively through Android Media3 ExoPlayer inside a foreground `MediaSessionService` with lock-screen, notification, and Bluetooth headset controls.
- **Fast Audio & Video Switching:** Switch between fast Audio Mode and native Video Mode (with landscape Fullscreen) at the exact timestamp.
- **World Latest Hits + Local Offline Music:** Browse global, Bengali, Bollywood/Hindi, English, Punjabi, K-Pop, Arabic, and Islamic charts—or play offline MP3/M4A/AAC/FLAC/WAV files from your phone.
- **Persistent Mini-Player:** Pressing Back minimizes the player to the bottom bar while audio continues playing smoothly until you select another song or tap **Stop**.

## Build Your APK on GitHub Actions
1. Extract `MusicFlow-NoAPI-Fresh.zip` and open the `MusicFlow/` folder.
2. Upload everything inside `MusicFlow/` (including `.github/workflows/build-apk.yml`) to the root of a **fresh GitHub repository** (or delete all old files in your repo first so no stale v1 files remain).
3. Push to `main` (or open **Actions → Build MusicFlow Android APK → Run workflow**).
4. Once green, open the completed workflow run → **Artifacts** → download **MusicFlow-NoAPI-APK** (`app-debug.apk`).
5. Install `app-debug.apk` on your Android 8.0+ (API 26+) phone and enjoy immediately.
