# ytclipper — Quick Start

Clip just the part of a YouTube video you have the right to save.
Everything happens on your own device — no uploads, no account.

## Install

Download from [GitHub Releases](https://github.com/appcules/ytclipper/releases).

- **Windows:** run `ytclipper_<version>_x64-setup.exe` (MSI also available
  for corporate IT). The installer is not code-signed yet, so SmartScreen
  may warn: click **More info → Run anyway**.
- **Mac (Apple silicon):** open the `.dmg`, drag ytclipper to Applications.
  Not notarized yet, so first launch: **right-click the app → Open**.
- **Android (arm64):** install the `.apk` from the same Releases page.
  Android will ask you to allow installs from your browser/file manager
  ("unknown apps") — expected for direct APKs, never Google Play.

## Clip in 4 steps

1. **Paste the video link.** Almost any form works: a normal watch link,
   `youtu.be/…`, a Shorts or embed link, even just the 11-character video ID.
   If the link has a timestamp (`&t=1m30s`), Start is filled in for you.
2. **Fetch info** (optional) to confirm title and duration.
3. **Set Start and End.** Seconds (`90`), `mm:ss` (`1:30`), or `hh:mm:ss`
   all work. Segment length is shown below. **480p** is the default —
   small files (a 30-second clip is roughly 1–3 MB).
4. **Clip segment.** The MP4 lands in your Downloads folder (or the folder
   you chose). **Open folder** takes you straight to it.

## Keeping yt-dlp current

Click **Update yt-dlp** in the app to keep the bundled downloader up to
date without a new ytclipper release.

Full details: [User Guide](USER-GUIDE.md). Only clip videos you have the
right to download; downloading may violate YouTube's Terms of Service.
