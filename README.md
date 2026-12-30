# ytclipper

A local-first YouTube segment clipper for Windows and Mac, by Appcules
(XonaDallas Inc.). Paste a video link, set start and end times, and get a
small MP4 (or MP3) saved on your own machine — ready to share on WhatsApp.

**No uploads, no account, no server.** The download and the cut happen
entirely on your device. The only network traffic is yt-dlp talking to
YouTube and the app loading the video thumbnail.

## Guides

- [Quick Start](docs/QUICK-START.md)
- [User Guide](docs/USER-GUIDE.md)

Both are also summarized in-app behind the **Help** button.

## Why it exists

YouTube removed its Clips feature, watch links support a start time (`t=`)
but no end/duration, and embed links (`start=`/`end=`) fail on videos with
embedding disabled (Error 153) and are ignored by the YouTube mobile app.
Sharing "just these 30 seconds" therefore means downloading and trimming
locally. ytclipper makes that one paste and one click.

## Features (MVP 0.1.0)

- Paste a YouTube URL → title, thumbnail, uploader, duration (yt-dlp `--dump-json`)
- Start/end inputs accepting seconds (`90`), `mm:ss` (`1:30`), or `hh:mm:ss`
- Quality: best / 720p / 480p (default, WhatsApp-friendly) / 360p / audio-only MP3
- Output folder picker (defaults to Downloads)
- Clip via yt-dlp `--download-sections "*start-end"` with
  `--force-keyframes-at-cuts` (ffmpeg re-encodes at the cuts, so the segment
  starts/ends exactly where you asked, at the cost of some seconds)
- Live progress log, "Open folder" button
- One-click **Update yt-dlp** (`yt-dlp --update`) — YouTube changes things
  often; when clipping breaks, this button is the fix, not a new release

## Distribution — read this first

ytclipper is distributed **directly from appcules.com only**. It will never
go to Google Play or the Apple App Store: both prohibit apps that facilitate
downloading YouTube content, and putting this feature in a store app (e.g.
ToolCrate) would risk the whole app and the developer account. ytclipper is
therefore a separate app with a zero blast radius. An Android direct-APK
build may follow later if the desktop version proves out; it would likewise
never go through Play.

## Honest ToS note

Downloading YouTube videos generally violates YouTube's Terms of Service,
and copyright in the videos belongs to their owners. ytclipper is a neutral
local tool (like yt-dlp and ffmpeg themselves); only clip videos you have
the right to download — your own uploads, Creative Commons / public-domain
material, or content the creator allows saving. You are responsible for how
you use it. Appcules does not host, proxy, or see any video data.

## How it works / sidecars

Tauri 2 shell + vanilla JS frontend (`src/`), Rust commands in
`src-tauri/src/lib.rs` shelling out to three bundled sidecar binaries
(Tauri `externalBin`, target-triple suffixed, in `src-tauri/binaries/`):

| Sidecar | Role | Source |
|---|---|---|
| `yt-dlp` | metadata + section download; self-updates via `--update` | github.com/yt-dlp/yt-dlp releases |
| `ffmpeg` | keyframe-accurate cutting/merging, MP3 extraction | static builds (BtbN FFmpeg-Builds) |
| `deno` | JS runtime yt-dlp needs for full YouTube format access | github.com/denoland/deno releases |

The Rust side resolves sidecars next to the app executable first, then the
resource dir, then PATH (dev machines). Binaries are gitignored; fetch them
per platform before building.

## Build

Prerequisites: Rust (stable), Node 18+, and Tauri 2 platform deps
(WebView2 on Windows — the installer bootstraps it; Xcode CLT on Mac).

```sh
npm install

# 1. Fetch sidecars for your platform
./scripts/fetch-sidecars.sh        # macOS / Linux
# or on Windows (PowerShell):
#   .\scripts\fetch-sidecars.ps1

# 2. Run / build
npm run dev                        # tauri dev
npm run build                      # tauri build → NSIS/MSI (Windows) or .app/.dmg (Mac)
```

Notes:
- `src-tauri/icons/icon.icns` is not committed yet; generate the full icon
  set from `src-tauri/icons/icon.png` with `npm run tauri icon <png>` on a
  Mac before the first Mac build (the config already references it).
- Sidecars are pinned to exact upstream releases and SHA-256 verified in
  the fetch scripts (yt-dlp 2026.12.12, deno v2.9.10, ffmpeg BtbN
  autobuild-2026-12-29-12-42 / ffmpeg-static b6.1.1 on macOS). Bump the
  pins in both scripts and `.gitlab-ci.yml` together. ffmpeg is a GPL
  build; its license text ships in the app bundle.
- **Signing/notarization is not set up yet.** Windows installers will show
  SmartScreen warnings until signed with the Appcules code-signing cert;
  Mac builds need Developer ID signing + notarization or Gatekeeper will
  block them. That is the main remaining work before public download.

## Test evidence (2026-12-29, Linux VM)

Pipeline proven end-to-end with the exact commands the app runs
(yt-dlp 2026.12.12 + system ffmpeg 9.1; `--no-check-certificate` was needed
only because this VM's egress proxy MITMs TLS — the app does not use it, and
`--js-runtimes node:` stood in for the bundled deno):

- Video: *Big Buck Bunny* (Blender Foundation, CC-BY) — `YE7VzlLtp-4`, 597s
- Metadata: `--dump-json` returned title/duration correctly
- Clip: `--download-sections "*30-40" --force-keyframes-at-cuts -f
  "bv*[height<=480][ext=mp4]+ba[ext=m4a]/…"` → `clip-test.mp4`
- ffprobe: **duration 10.000s exactly**, 854×480 video + audio, **1,421,847 bytes**
- Kept locally as `test-clip-big-buck-bunny-30-40s.mp4` (gitignored)

The Tauri app itself was not compiled on this VM (no Rust toolchain);
JS/JSON/shell syntax checks pass. First real compile happens on
Windows/Mac per the build steps above.

## Roadmap

1. Compile + smoke-test on Windows and Mac; fix what breaks
2. Code signing (Windows) + signing/notarization (Mac)
3. Download page on appcules.com (direct distribution only)
4. Maybe: Android direct APK, batch clips, waveform/timeline picker
