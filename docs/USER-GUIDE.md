# ytclipper — User Guide

ytclipper saves a segment of a YouTube video you have the right to save
as a small MP4 on your own machine (or an MP3, for audio you have the
right to save). For most videos an embed link with start/end times is
enough; ytclipper is for when embed doesn't work for some reason, or you
need an actual file.

**Local-first:** the download and the cut happen entirely on your device.
No uploads, no account, no server. The only network traffic is yt-dlp
talking to YouTube and the app loading the video thumbnail.

## Install

- **Windows:** `ytclipper_<version>_x64-setup.exe`. Unsigned for now —
  SmartScreen: **More info → Run anyway**.
- **Mac (Apple silicon):** `.dmg`, drag to Applications. Unnotarized for
  now — first launch **right-click → Open** (or
  `xattr -dr com.apple.quarantine /Applications/ytclipper.app`).
- **Android (arm64):** `.apk` from the same Releases page; allow installs
  from your browser/file manager ("unknown apps") when prompted.
- Download only from
  [GitHub Releases](https://github.com/appcules/ytclipper/releases).
  ytclipper is never distributed through the Microsoft Store / Mac App
  Store / Google Play.

## Links it accepts

All of these are normalized to the same video before downloading:

- `https://www.youtube.com/watch?v=VIDEOID` (extra parameters are fine)
- `https://youtu.be/VIDEOID`
- `https://www.youtube.com/shorts/VIDEOID`
- `https://www.youtube.com/embed/VIDEOID`
- `https://www.youtube.com/VIDEOID` (missing `watch?v=` — fixed automatically)
- Just the bare 11-character video ID

A timestamp in the link (`&t=9900`, `&t=2h45m0s`, `?start=90`) pre-fills
the Start field if you haven't changed it.

Only YouTube video links are accepted (since 0.1.3): anything else is
rejected with a message instead of being handed to the downloader.

## Start, End, Quality

- Times accept seconds (`90`), `mm:ss` (`1:30`), or `hh:mm:ss` (`2:45:00`).
  End must be after Start; the segment length is shown live.
- Quality: **Best / 720p / 480p / 360p / Audio only (MP3)**.
  480p (default) keeps files small: a 30-second clip is roughly 1–3 MB.
  Best quality can be 5–10× larger for little visible gain on a phone.
  Audio-only is handy for dialogue in videos you have the right to save.
- Cuts are frame-accurate (ffmpeg re-encodes at the cut points), so the
  clip starts and ends exactly where you asked. Longer/higher-quality
  clips take a little longer.

## Output

- Default folder: your **Downloads**. **Choose…** picks another folder.
- Filename: `<title> [<video-id>] <start>-<end> clip.mp4` (`.mp3` for audio). Re-clipping the same segment overwrites the previous clip of that segment.
- **Open folder** opens the output folder after a successful clip.

## Update yt-dlp button

ytclipper bundles yt-dlp (the downloader), ffmpeg (the cutter), and deno
(a JavaScript runtime yt-dlp needs). Click **Update yt-dlp** to keep the
bundled downloader current — it self-updates in place, no reinstall
needed.

## Troubleshooting

- **404 / "link may be wrong":** check the URL; the video may be removed.
- **Private / members-only video:** can't be clipped.
- **Age-restricted:** can't be downloaded without a signed-in account;
  ytclipper has no sign-in, by design.
- **Bot-check / 403:** YouTube is rate-limiting downloads. Click
  **Update yt-dlp**, wait a bit, retry. Downloading a lot in a short time
  makes this more likely.
- **"Output file missing":** fixed in 0.1.2 (segment times in filenames,
  re-clips overwrite, and the app verifies against the actual folder
  listing). If it ever recurs, the error now lists candidate files found.
  Since 0.1.3 the app also never reports an older clip as the new one.
- **Timed out:** since 0.1.3, a stuck download is stopped automatically
  (Fetch info after 60 seconds, clipping after 60 minutes) instead of
  hanging. Check your connection and retry, or use a shorter segment /
  lower quality.
- **No audio or wrong quality:** try a different quality setting; some
  videos don't offer every format.

## Rights and Terms

Downloading YouTube videos generally violates YouTube's Terms of Service,
and copyright belongs to the video owners. ytclipper is a neutral local
tool, like yt-dlp and ffmpeg themselves. Only clip videos you have the
right to download — your own uploads, Creative Commons / public-domain
material, or content the creator allows saving. You are responsible for
how you use it. Appcules does not host, proxy, or see any video data.
