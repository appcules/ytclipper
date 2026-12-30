#!/usr/bin/env bash
# Fetch yt-dlp + ffmpeg + deno sidecars for the current platform into
# src-tauri/binaries/ with Tauri's target-triple suffixes.
# macOS (Apple Silicon / Intel) and Linux. For Windows use fetch-sidecars.ps1.
set -euo pipefail
cd "$(dirname "$0")/../src-tauri/binaries"

case "$(uname -s)-$(uname -m)" in
  Darwin-arm64)  TRIPLE=aarch64-apple-darwin; YTDLP=yt-dlp_macos;        FFMPEG_ARCH=arm64; DENO=deno-aarch64-apple-darwin ;;
  Darwin-x86_64) TRIPLE=x86_64-apple-darwin;  YTDLP=yt-dlp_macos;        FFMPEG_ARCH=x64;   DENO=deno-x86_64-apple-darwin ;;
  Linux-x86_64)  TRIPLE=x86_64-unknown-linux-gnu; YTDLP=yt-dlp_linux;    FFMPEG_ARCH=x64;   DENO=deno-x86_64-unknown-linux-gnu ;;
  Linux-aarch64) TRIPLE=aarch64-unknown-linux-gnu; YTDLP=yt-dlp_linux_aarch64; FFMPEG_ARCH=arm64; DENO=deno-aarch64-unknown-linux-gnu ;;
  *) echo "Unsupported platform: $(uname -s)-$(uname -m)"; exit 1 ;;
esac

echo "Fetching sidecars for $TRIPLE …"

curl -fsSL -o "yt-dlp-$TRIPLE" \
  "https://github.com/yt-dlp/yt-dlp/releases/latest/download/$YTDLP"

# Static ffmpeg builds (BtbN). Pin/checksum before a public release.
case "$(uname -s)" in
  Darwin) FFMPEG_URL="https://github.com/BtbN/FFmpeg-Builds/releases/download/latest/ffmpeg-master-latest-macos${FFMPEG_ARCH}-gpl.tar.xz" ;;
  Linux)  FFMPEG_URL="https://github.com/BtbN/FFmpeg-Builds/releases/download/latest/ffmpeg-master-latest-linux${FFMPEG_ARCH}-gpl.tar.xz" ;;
esac
curl -fsSL "$FFMPEG_URL" | tar -xJ --strip-components=2 -O "*/bin/ffmpeg" > "ffmpeg-$TRIPLE" || {
  echo "ffmpeg fetch failed — download a static build manually and save as ffmpeg-$TRIPLE"; exit 1; }

# deno: JS runtime yt-dlp needs for full YouTube format access.
curl -fsSL -o deno.zip "https://github.com/denoland/deno/releases/latest/download/$DENO.zip"
unzip -o -q deno.zip && mv deno "deno-$TRIPLE" && rm deno.zip

chmod +x "yt-dlp-$TRIPLE" "ffmpeg-$TRIPLE" "deno-$TRIPLE"
ls -lh
"./yt-dlp-$TRIPLE" --version
