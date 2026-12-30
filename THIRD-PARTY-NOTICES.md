# Third-party notices

ytclipper itself is licensed under the GNU General Public License v3.0
(see [LICENSE](LICENSE)). It bundles or links the following third-party
components, which remain under their own licenses:

| Component | Role | License | Source |
|---|---|---|---|
| yt-dlp | Metadata + section download (desktop sidecar; Android via youtubedl-android) | The Unlicense (public domain) | https://github.com/yt-dlp/yt-dlp |
| ffmpeg | Cutting/merging, MP3 extraction (desktop sidecar; Android via youtubedl-android) | GPL-3.0 for the bundled builds (BtbN GPL build on Windows/Linux, ffmpeg-static on macOS); ffmpeg itself is LGPL-2.1-or-later, GPL when built with GPL components | https://ffmpeg.org, https://github.com/BtbN/FFmpeg-Builds, https://github.com/eugeneware/ffmpeg-static |
| deno | JavaScript runtime yt-dlp needs for full YouTube format access (desktop sidecar) | MIT | https://github.com/denoland/deno |
| youtubedl-android | Android engine: bundles Python + yt-dlp + QuickJS + ffmpeg | GPL-3.0 | https://github.com/yausername/youtubedl-android |
| Tauri | Desktop app shell | MIT / Apache-2.0 | https://github.com/tauri-apps/tauri |

The ffmpeg GPL license text is also bundled inside the desktop app.
Corresponding source for the GPL components is available from the
upstream projects above; ytclipper's own source is this repository.
