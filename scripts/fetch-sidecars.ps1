# Fetch yt-dlp + ffmpeg + deno sidecars for Windows x64 into
# src-tauri/binaries/ with Tauri's target-triple suffixes.
#
# Sidecars are PINNED to exact upstream releases and SHA-256 verified
# before use. To bump: update the version + hashes below (hashes are the
# GitHub release-asset digests), and the matching pins in
# fetch-sidecars.sh and .gitlab-ci.yml (cache marker).
#
# ffmpeg is a BtbN GPL build; its license text is saved as
# binaries/ffmpeg-LICENSE.txt and bundled with the app (see "resources"
# in tauri.conf.json).
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..\src-tauri\binaries")
$triple = "x86_64-pc-windows-msvc"

$ytDlpVersion = "2026.12.12"
$ytDlpSha256 = "4ecf269cf8d492df9a1e5c8b52658a2b531bb18cb7739045229707fa3d8c76b6"
$denoVersion = "v2.9.10"
$denoSha256 = "a450f28de01bcad49005eb4a1963883e871c19a0a1f642292882e5d079f3482d"
$ffmpegTag = "autobuild-2026-12-29-12-42"
$ffmpegAsset = "ffmpeg-N-131092-gd54a7f7220-win64-gpl.zip"
$ffmpegSha256 = "99a79bd29b4d06eae56e630cac3f12c4674ec9130723bd8b6ecb80a90e93ae6b"

function Assert-Sha256([string]$File, [string]$Expected) {
  $actual = (Get-FileHash -Algorithm SHA256 $File).Hash.ToLowerInvariant()
  if ($actual -ne $Expected) {
    throw "SHA-256 mismatch for $File`n  expected $Expected`n  actual   $actual"
  }
  Write-Host "verified $File (sha256 ok)"
}

Write-Host "Fetching pinned sidecars for $triple (yt-dlp $ytDlpVersion, deno $denoVersion) ..."
Invoke-WebRequest -Uri "https://github.com/yt-dlp/yt-dlp/releases/download/$ytDlpVersion/yt-dlp.exe" `
  -OutFile "yt-dlp-$triple.exe"
Assert-Sha256 "yt-dlp-$triple.exe" $ytDlpSha256

# Static ffmpeg build (BtbN GPL), pinned autobuild.
$ffmpegZip = "ffmpeg.zip"
Invoke-WebRequest -Uri "https://github.com/BtbN/FFmpeg-Builds/releases/download/$ffmpegTag/$ffmpegAsset" `
  -OutFile $ffmpegZip
Assert-Sha256 $ffmpegZip $ffmpegSha256
Expand-Archive -Path $ffmpegZip -DestinationPath ffmpeg-extract -Force
Copy-Item (Get-ChildItem -Recurse ffmpeg-extract -Filter ffmpeg.exe | Select-Object -First 1).FullName `
  "ffmpeg-$triple.exe"
Copy-Item (Get-ChildItem -Recurse ffmpeg-extract -Filter LICENSE.txt | Select-Object -First 1).FullName `
  "ffmpeg-LICENSE.txt"
Remove-Item $ffmpegZip, ffmpeg-extract -Recurse -Force

# deno: JS runtime yt-dlp needs for full YouTube format access.
Invoke-WebRequest -Uri "https://github.com/denoland/deno/releases/download/$denoVersion/deno-x86_64-pc-windows-msvc.zip" `
  -OutFile deno.zip
Assert-Sha256 "deno.zip" $denoSha256
Expand-Archive -Path deno.zip -DestinationPath . -Force
Move-Item deno.exe "deno-$triple.exe" -Force
Remove-Item deno.zip -Force

# Marker so CI caches can tell pinned sidecars from stale unpinned ones.
"yt-dlp=$ytDlpVersion deno=$denoVersion ffmpeg-btbn=$ffmpegTag" |
  Out-File -Encoding ascii .pinned-versions.txt

Get-ChildItem
& ".\yt-dlp-$triple.exe" --version
