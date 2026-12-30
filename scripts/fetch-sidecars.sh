#!/usr/bin/env bash
# Fetch yt-dlp + ffmpeg + deno sidecars for the current platform into
# src-tauri/binaries/ with Tauri's target-triple suffixes.
# macOS (Apple Silicon / Intel) and Linux. For Windows use fetch-sidecars.ps1.
#
# Sidecars are PINNED to exact upstream releases and SHA-256 verified
# before use. To bump: update the version + every hash below (hashes are
# the GitHub release-asset digests), and the matching pins in
# fetch-sidecars.ps1 and .gitlab-ci.yml (cache marker).
#
# ffmpeg is a GPL build (BtbN on Linux, eugeneware/ffmpeg-static on
# macOS); its license text is saved as binaries/ffmpeg-LICENSE.txt and
# bundled with the app (see "resources" in tauri.conf.json).
set -euo pipefail
cd "$(dirname "$0")/../src-tauri/binaries"

YTDLP_VERSION=2026.12.12
DENO_VERSION=v2.9.10
FFMPEG_BTBN_TAG=autobuild-2026-12-29-12-42   # Linux only
FFMPEG_BTBN_BUILD=ffmpeg-N-131092-gd54a7f7220
FFMPEG_STATIC_VERSION=b6.1.1                 # macOS only

case "$(uname -s)-$(uname -m)" in
  Darwin-arm64)
    TRIPLE=aarch64-apple-darwin; YTDLP=yt-dlp_macos
    YTDLP_SHA256=1f5896e8d8f6a29c97ce1b9831923284cbe852d086a52b9d7286065e5bbed619
    DENO=deno-aarch64-apple-darwin
    DENO_SHA256=ca251cc3a3e5372d6e3e45fe897f618b85b810996d23397d5c07c2581e7d0b85
    FFMPEG_ASSET=ffmpeg-darwin-arm64
    FFMPEG_SHA256=a90e3db6a3fd35f6074b013f948b1aa45b31c6375489d39e572bea3f18336584
    FFMPEG_LICENSE_ASSET=darwin-arm64.LICENSE
    FFMPEG_LICENSE_SHA256=cb48bf09a11f5fb576cddb0431c8f5ed0a60157a9ec942adffc13907cbe083f2
    ;;
  Darwin-x86_64)
    TRIPLE=x86_64-apple-darwin; YTDLP=yt-dlp_macos
    YTDLP_SHA256=1f5896e8d8f6a29c97ce1b9831923284cbe852d086a52b9d7286065e5bbed619
    DENO=deno-x86_64-apple-darwin
    DENO_SHA256=23cf3f22b41bed39eb3b417f75420125241a6813f82d2e13c582b3d7da54f26c
    FFMPEG_ASSET=ffmpeg-darwin-x64
    FFMPEG_SHA256=ebdddc936f61e14049a2d4b549a412b8a40deeff6540e58a9f2a2da9e6b18894
    FFMPEG_LICENSE_ASSET=darwin-x64.LICENSE
    FFMPEG_LICENSE_SHA256=2e1d16c72fd74e12063776371da757322f8b77589386532f4fd8634bde7de1af
    ;;
  Linux-x86_64)
    TRIPLE=x86_64-unknown-linux-gnu; YTDLP=yt-dlp_linux
    YTDLP_SHA256=57fb976d662123be366065e364f0f4a8924007c2988c7b1ca3b309201333cc7a
    DENO=deno-x86_64-unknown-linux-gnu
    DENO_SHA256=8ce63c0f2940d01c56d01c24669876398f2308ace98791f0648e882e09cb2b63
    FFMPEG_ASSET="$FFMPEG_BTBN_BUILD-linux64-gpl.tar.xz"
    FFMPEG_SHA256=ff049ec81f3e142ef51dd0f7d3ee7d5ea1a98be3661f25cf4980dc0735963e2d
    ;;
  Linux-aarch64)
    TRIPLE=aarch64-unknown-linux-gnu; YTDLP=yt-dlp_linux_aarch64
    YTDLP_SHA256=13bfe554bc33a4c476a57f95484ddc3003a67d57381002ce2193005b84cbb81a
    DENO=deno-aarch64-unknown-linux-gnu
    DENO_SHA256=1bd35139f9c0834e9b79d251584109cbe645954262f6378de313dae527d98e2c
    FFMPEG_ASSET="$FFMPEG_BTBN_BUILD-linuxarm64-gpl.tar.xz"
    FFMPEG_SHA256=1e88c4078f700d59980dbcaa648c54890d8d88a58fd0c1c36d3b39b4ea58e9d2
    ;;
  *) echo "Unsupported platform: $(uname -s)-$(uname -m)"; exit 1 ;;
esac

verify_sha256() { # file expected
  local actual
  if command -v sha256sum >/dev/null 2>&1; then
    actual=$(sha256sum "$1" | awk '{print $1}')
  else
    actual=$(shasum -a 256 "$1" | awk '{print $1}')
  fi
  if [ "$actual" != "$2" ]; then
    echo "SHA-256 mismatch for $1" >&2
    echo "  expected $2" >&2
    echo "  actual   $actual" >&2
    exit 1
  fi
  echo "verified $1 (sha256 ok)"
}

echo "Fetching pinned sidecars for $TRIPLE (yt-dlp $YTDLP_VERSION, deno $DENO_VERSION) …"

curl -fsSL -o "yt-dlp-$TRIPLE" \
  "https://github.com/yt-dlp/yt-dlp/releases/download/$YTDLP_VERSION/$YTDLP"
verify_sha256 "yt-dlp-$TRIPLE" "$YTDLP_SHA256"

# Static ffmpeg. BtbN has no macOS builds, so Darwin uses
# eugeneware/ffmpeg-static; Linux uses a pinned BtbN autobuild.
case "$(uname -s)" in
  Darwin)
    curl -fsSL -o "ffmpeg-$TRIPLE" \
      "https://github.com/eugeneware/ffmpeg-static/releases/download/$FFMPEG_STATIC_VERSION/$FFMPEG_ASSET"
    verify_sha256 "ffmpeg-$TRIPLE" "$FFMPEG_SHA256"
    curl -fsSL -o ffmpeg-LICENSE.txt \
      "https://github.com/eugeneware/ffmpeg-static/releases/download/$FFMPEG_STATIC_VERSION/$FFMPEG_LICENSE_ASSET"
    verify_sha256 ffmpeg-LICENSE.txt "$FFMPEG_LICENSE_SHA256"
    ;;
  Linux)
    curl -fsSL -o ffmpeg.tar.xz \
      "https://github.com/BtbN/FFmpeg-Builds/releases/download/$FFMPEG_BTBN_TAG/$FFMPEG_ASSET"
    verify_sha256 ffmpeg.tar.xz "$FFMPEG_SHA256"
    tar -xJ --wildcards --strip-components=2 -O "*/bin/ffmpeg" < ffmpeg.tar.xz > "ffmpeg-$TRIPLE"
    tar -xJ --wildcards --strip-components=1 -O "*/LICENSE.txt" < ffmpeg.tar.xz > ffmpeg-LICENSE.txt
    rm ffmpeg.tar.xz
    ;;
esac

# deno: JS runtime yt-dlp needs for full YouTube format access.
curl -fsSL -o deno.zip \
  "https://github.com/denoland/deno/releases/download/$DENO_VERSION/$DENO.zip"
verify_sha256 deno.zip "$DENO_SHA256"
unzip -o -q deno.zip && mv deno "deno-$TRIPLE" && rm deno.zip

# Marker so CI caches can tell pinned sidecars from stale unpinned ones.
printf 'yt-dlp=%s deno=%s ffmpeg-btbn=%s ffmpeg-static=%s\n' \
  "$YTDLP_VERSION" "$DENO_VERSION" "$FFMPEG_BTBN_TAG" "$FFMPEG_STATIC_VERSION" \
  > .pinned-versions.txt

chmod +x "yt-dlp-$TRIPLE" "ffmpeg-$TRIPLE" "deno-$TRIPLE"
ls -lh
"./yt-dlp-$TRIPLE" --version
