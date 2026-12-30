# ytclipper for Android

Direct-distribution APK only. **Never Google Play** — Play policy prohibits
apps that facilitate downloading YouTube content, and this must never
endanger ToolCrate or the Appcules developer account. Download from
[GitHub Releases](https://github.com/appcules/ytclipper/releases) and
sideload (allow installs from your browser/file manager when prompted).

## Why a separate native app (not Tauri)

Desktop ytclipper bundles yt-dlp + ffmpeg + deno sidecars. That model does
not transfer to Android: yt-dlp is Python (the standalone binary is a
PyInstaller build with no Android target), and Tauri Android cannot bundle
a Python interpreter as a sidecar. Options evaluated 2026-12-29:

| Approach | Verdict |
|---|---|
| Tauri + native sidecar binaries | No Android yt-dlp binary exists; would mean shipping CPython ourselves. Dead end. |
| Chaquopy embedded Python + yt-dlp as library | Workable but we would own Python/ffmpeg packaging and JS-challenge solving. |
| NewPipeExtractor + ffmpeg muxing | Native extraction, but SABR/cipher workarounds are a moving target and segment cutting/muxing is all custom code. |
| **youtubedl-android (chosen)** | Bundles Python + yt-dlp + QuickJS (JS challenge solver, the deno role) + ffmpeg, same yt-dlp options as desktop (`--download-sections`, `--force-keyframes-at-cuts`, `after_move:filepath`), built-in yt-dlp updater. Proven by Seal/dvd. |

## Licensing

ytclipper is GPL-3.0 (see ../LICENSE). youtubedl-android is also **GPL-3.0**;
publishing this source alongside the APK satisfies the source-offer
obligation. yt-dlp itself is Unlicense, ffmpeg is LGPL/GPL depending on
build. See ../THIRD-PARTY-NOTICES.md.

## Build

CI: GitHub Actions `build-android` workflow (version tags + manual
dispatch) produces a signed arm64 release APK.

Local: JDK 17 + Android SDK 35, then `./gradlew assembleRelease`.
Release signing reads `keystore.properties` (written by CI from GitHub
Actions secrets; never committed). Without it the APK is debug-signed.

## MVP scope / limits

- Paste or share-in a YouTube link (all desktop URL forms normalized,
  `t=` prefills start), start/end (seconds, mm:ss, hh:mm:ss), quality
  best/720/480/360/audio-MP3, clip to `Downloads/ytclipper`, share sheet.
- arm64-v8a only, minSdk 26.
- First launch unpacks the Python payload; give it a few seconds.
- Bot checks / age-restricted / members-only videos fail with a plain
  message; "Update yt-dlp" is the fix when YouTube changes things.
- No fetch-info thumbnail yet; title + duration only.
