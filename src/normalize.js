// Normalize whatever the user pasted into a canonical YouTube watch URL.
// Handles: bare 11-char ID, youtube.com/<id> (missing watch?v= — yt-dlp
// treats that as a channel/tab and 404s), youtu.be/<id>, /shorts/<id>,
// /embed/<id>, /live/<id>, /v/<id>, watch URLs with extra params.
// Returns { url, id, start } where start is seconds from t=/start= or null,
// or null if no video ID could be found (caller must reject the input;
// raw text must never reach yt-dlp, where it could parse as an option).
(function (root) {
  const ID_RE = /^[A-Za-z0-9_-]{11}$/;

  function parseTimestamp(t) {
    if (!t) return null;
    t = String(t).trim();
    if (/^\d+$/.test(t)) return parseInt(t, 10);
    const m = t.match(/^(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s)?$/);
    if (m && (m[1] || m[2] || m[3]))
      return (+(m[1] || 0)) * 3600 + (+(m[2] || 0)) * 60 + (+(m[3] || 0));
    return null;
  }

  function normalizeUrl(input) {
    let s = String(input || "").trim();
    if (!s) return null;
    if (ID_RE.test(s)) return done(s, null);
    if (!/^https?:\/\//i.test(s)) s = "https://" + s;
    let u;
    try { u = new URL(s); } catch { return null; }
    const host = u.hostname.replace(/^(www\.|m\.|music\.)/, "");
    const parts = u.pathname.split("/").filter(Boolean);
    const t = parseTimestamp(u.searchParams.get("t") || u.searchParams.get("start"));
    if (host === "youtu.be") {
      return ID_RE.test(parts[0] || "") ? done(parts[0], t) : null;
    }
    if (host !== "youtube.com" && host !== "youtube-nocookie.com") return null;
    if (parts[0] === "watch") {
      const v = u.searchParams.get("v");
      return ID_RE.test(v || "") ? done(v, t) : null;
    }
    if (["shorts", "embed", "live", "v"].includes(parts[0])) {
      return ID_RE.test(parts[1] || "") ? done(parts[1], t) : null;
    }
    // youtube.com/<id> — the missing-watch?v= case.
    if (parts.length === 1 && ID_RE.test(parts[0])) return done(parts[0], t);
    return null;
  }

  function done(id, start) {
    return { id, start, url: "https://www.youtube.com/watch?v=" + id };
  }

  // Map common yt-dlp failures to plain language; raw log stays visible.
  function friendlyError(err) {
    const s = String(err || "");
    if (/HTTP Error 404|Unable to download API page/i.test(s))
      return "YouTube returned 404 — the link may be wrong, or the video was removed. Check the URL.";
    if (/Private video|This video is private/i.test(s))
      return "This video is private, so it can't be clipped.";
    if (/Sign in to confirm your age|age-restricted|inappropriate for some users/i.test(s))
      return "This video is age-restricted; ytclipper can't download it without a signed-in account.";
    if (/members-only|Join this channel/i.test(s))
      return "This video is members-only.";
    if (/Video unavailable|has been removed|no longer available/i.test(s))
      return "This video is unavailable (removed or blocked in your region).";
    if (/Sign in to confirm you.re not a bot|HTTP Error 403/i.test(s))
      return "YouTube is bot-checking downloads right now. Try “Update yt-dlp”, then retry.";
    if (/Requested format is not available/i.test(s))
      return "That quality isn't available for this video. Try a different quality.";
    return null;
  }

  const api = { normalizeUrl, parseTimestamp, friendlyError };
  if (typeof module !== "undefined" && module.exports) module.exports = api;
  root.ytclipperNormalize = api;
})(typeof window !== "undefined" ? window : globalThis);
