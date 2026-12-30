# Fetch yt-dlp + ffmpeg + deno sidecars for Windows x64 into
# src-tauri/binaries/ with Tauri's target-triple suffixes.
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..\src-tauri\binaries")
$triple = "x86_64-pc-windows-msvc"

Write-Host "Fetching sidecars for $triple ..."
Invoke-WebRequest -Uri "https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp.exe" `
  -OutFile "yt-dlp-$triple.exe"

# Static ffmpeg build (BtbN). Pin/checksum before a public release.
$ffmpegZip = "ffmpeg.zip"
Invoke-WebRequest -Uri "https://github.com/BtbN/FFmpeg-Builds/releases/download/latest/ffmpeg-master-latest-win64-gpl.zip" `
  -OutFile $ffmpegZip
Expand-Archive -Path $ffmpegZip -DestinationPath ffmpeg-extract -Force
Copy-Item (Get-ChildItem -Recurse ffmpeg-extract -Filter ffmpeg.exe | Select-Object -First 1).FullName `
  "ffmpeg-$triple.exe"
Remove-Item $ffmpegZip, ffmpeg-extract -Recurse -Force

# deno: JS runtime yt-dlp needs for full YouTube format access.
Invoke-WebRequest -Uri "https://github.com/denoland/deno/releases/latest/download/deno-x86_64-pc-windows-msvc.zip" `
  -OutFile deno.zip
Expand-Archive -Path deno.zip -DestinationPath . -Force
Move-Item deno.exe "deno-$triple.exe" -Force
Remove-Item deno.zip -Force

Get-ChildItem
& ".\yt-dlp-$triple.exe" --version
