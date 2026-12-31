# ytclipper

A free, open-source, local-first YouTube segment clipper for Windows, Mac,
and Android, by Appcules (XonaDallas Inc.). Paste a video link, set start
and end times, and get a small MP4 saved on your own device (or an MP3, for audio
you have the right to save).

**No uploads, no account, no server.** The download and the cut happen
entirely on your device. The only network traffic is yt-dlp talking to
YouTube and the app loading the video thumbnail.

ytclipper is community service: free forever, source open under GPL-3.0.

## Download

Get installers from
[GitHub Releases](https://github.com/appcules/ytclipper/releases):

| Platform | File | Notes |
|---|---|---|
| Windows | `ytclipper_<version>_x64-setup.exe` | Normal users |
| Windows MSI | `ytclipper_<version>_x64_en-US.msi` | Corporate IT / managed installs |
| Mac (Apple silicon) | `ytclipper_<version>_aarch64.dmg` | Intel Macs not built yet |
| Android (arm64) | `ytclipper_<version>_android-arm64.apk` | Direct APK, never Google Play |

**Unsigned warnings — expected, read before installing.** These builds are
not code-signed or notarized yet:

- **Windows:** SmartScreen may warn. Click **More info → Run anyway**.
- **Mac:** Gatekeeper will block first launch. **Right-click the app →
  Open**, then confirm.
- **Android:** installing the APK requires allowing installs from your
  browser/file manager ("unknown apps"). Only do this for APKs you
  downloaded from this repo's Releases page.

If that makes you uncomfortable, build from source instead (below) — that
is exactly why the source is open.

## Guides

- [Quick Start](docs/QUICK-START.md)
- [User Guide](docs/USER-GUIDE.md)

Both are also summarized in-app behind the **Help** button.

## Why it exists

YouTube removed its Clips feature, watch links support a start time (`t=`)
but no end/duration, and embed links (`start=`/`end=`) don't always work.
For most videos an embed is enough; when embed doesn't work for some
reason, or you need an actual file of a video you have the right to save,
"just these 30 seconds" means downloading and trimming locally. ytclipper
makes that one paste and one click.

## Features

- Paste a YouTube URL → title, thumbnail, uploader, duration
- Start/end inputs accepting seconds (`90`), `mm:ss` (`1:30`), or `hh:mm:ss`;
  a timestamp in the link pre-fills Start
- Quality: best / 720p / 480p (default, small files) / 360p / audio-only MP3
- Frame-accurate cuts (ffmpeg re-encodes at the cut points)
- Live progress log, "Open folder" button (desktop)
- One-click **Update yt-dlp** — keeps the bundled downloader current
  without waiting for a new release
- Android: share a link into ytclipper from the YouTube app, clip to
  `Downloads/ytclipper`

## Distribution — never in app stores

ytclipper will never go to Google Play, the Apple App Store, or the
Microsoft Store: store policies prohibit apps that facilitate downloading
YouTube content. It is distributed directly as installers/APK from GitHub
Releases. That separation is deliberate — it keeps the blast radius at zero
for other Appcules apps.

## Honest ToS / rights note

Downloading YouTube videos generally violates YouTube's Terms of Service,
and copyright in the videos belongs to their owners. ytclipper is a neutral
local tool (like yt-dlp and ffmpeg themselves); **only clip videos you have
the right to download** — your own uploads, Creative Commons / public-domain
material, or content the creator allows saving. You are responsible for how
you use it. Appcules does not host, proxy, or see any video data.

## How it works

Desktop: Tauri 2 shell + vanilla JS frontend (`src/`), Rust commands in
`src-tauri/src/lib.rs` shelling out to three bundled sidecar binaries
(Tauri `externalBin`, target-triple suffixed, in `src-tauri/binaries/`):

| Sidecar | Role | Source |
|---|---|---|
| `yt-dlp` | metadata + section download; self-updates via `--update` | github.com/yt-dlp/yt-dlp releases |
| `ffmpeg` | keyframe-accurate cutting/merging, MP3 extraction | static builds (BtbN FFmpeg-Builds; ffmpeg-static on macOS) |
| `deno` | JS runtime yt-dlp needs for full YouTube format access | github.com/denoland/deno releases |

Android: native Kotlin app in `android-app/` using youtubedl-android
(bundles Python + yt-dlp + QuickJS + ffmpeg), same yt-dlp options as
desktop. See [android-app/README.md](android-app/README.md).

Sidecars are pinned to exact upstream releases and SHA-256 verified in
the fetch scripts. Bump the pins in both scripts together.

## Build from source

Desktop prerequisites: Rust (stable), Node 18+, and Tauri 2 platform deps
(WebView2 on Windows — the installer bootstraps it; Xcode CLT on Mac).

```sh
npm install
./scripts/fetch-sidecars.sh        # macOS / Linux
# or on Windows (PowerShell):  .\scripts\fetch-sidecars.ps1
npm run dev                        # run in dev mode
npm run build                      # installers: NSIS/MSI (Windows) or .app/.dmg (Mac)
```

Android: JDK 17 + Android SDK 35, then:

```sh
cd android-app && ./gradlew assembleRelease
```

Without `android-app/keystore.properties` the APK is debug-signed, which
is fine for your own use.

CI builds all three platforms on GitHub Actions
(`.github/workflows/`), on version tags and manual dispatch.

## License

GPL-3.0 — see [LICENSE](LICENSE). Bundled third-party components and
their licenses: [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).
