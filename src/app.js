const { invoke } = window.__TAURI__.core;
const { listen } = window.__TAURI__.event;
const $ = (id) => document.getElementById(id);
const { normalizeUrl, friendlyError } = window.ytclipperNormalize;
const log = (line) => { const el = $("log"); el.textContent += line + "\n"; el.scrollTop = el.scrollHeight; };

// Accept "90", "1:30", "1:02:30" (also "1m30s" style is NOT accepted here).
function parseTime(s) {
  s = String(s).trim();
  if (!s) return null;
  if (/^\d+(\.\d+)?$/.test(s)) return parseFloat(s);
  const parts = s.split(":");
  if (parts.length > 3) return null;
  // Only the last component may be fractional; non-leading ones are < 60
  // (so "1:90" and "1.5:30" are rejected, not silently reinterpreted).
  for (let i = 0; i < parts.length; i++) {
    const last = i === parts.length - 1;
    if (!(last ? /^\d+(\.\d+)?$/ : /^\d+$/).test(parts[i])) return null;
    if (i > 0 && parseFloat(parts[i]) >= 60) return null;
  }
  return parts.reduce((acc, p) => acc * 60 + parseFloat(p), 0);
}
function fmt(sec) {
  sec = Math.round(sec);
  const h = Math.floor(sec / 3600), m = Math.floor((sec % 3600) / 60), s = sec % 60;
  return (h ? h + ":" + String(m).padStart(2, "0") : m) + ":" + String(s).padStart(2, "0");
}
function showDuration() {
  const a = parseTime($("start").value), b = parseTime($("end").value);
  $("duration").textContent =
    a != null && b != null && b > a ? `Segment length: ${fmt(b - a)} (${Math.round(b - a)}s)` :
    "Enter a valid start and end (end must be after start).";
}
$("start").addEventListener("input", showDuration);
$("end").addEventListener("input", showDuration);
showDuration();

// Normalize pasted URL; log if changed; prefill Start from t= when Start
// is still at its default/empty. Returns canonical URL, or null if the
// input is not a YouTube video link (never pass raw input to yt-dlp:
// a pasted "--exec=..." string would be parsed as a yt-dlp option).
function resolveUrl(raw) {
  const n = normalizeUrl(raw);
  if (!n) {
    log("That doesn't look like a YouTube link. Paste a youtube.com or youtu.be video URL.");
    return null;
  }
  if (n.url !== raw) log("Using URL: " + n.url);
  if (n.start != null && (!$("start").value.trim() || $("start").value.trim() === "0:30")) {
    $("start").value = fmt(n.start);
    showDuration();
    log("Start set from link timestamp: " + fmt(n.start));
  }
  return n.url;
}
function reportError(what, err) {
  const friendly = friendlyError(err);
  log(what + " failed: " + (friendly || err));
  if (friendly) log("Details: " + err);
}

listen("ytclipper-progress", (e) => log(e.payload));

let lastOutputDir = null;

$("fetch").addEventListener("click", async () => {
  const raw = $("url").value.trim();
  if (!raw) return log("Paste a video URL first.");
  const url = resolveUrl(raw);
  if (!url) return;
  $("fetch").disabled = true;
  try {
    const info = await invoke("fetch_info", { url });
    $("thumb").src = info.thumbnail || "";
    $("title").textContent = info.title;
    $("meta").textContent = `${info.uploader || ""} · duration ${fmt(info.duration || 0)}`;
    $("info").hidden = false;
    log(`Fetched: ${info.title} (${fmt(info.duration || 0)})`);
  } catch (err) { reportError("Fetch", err); }
  $("fetch").disabled = false;
});

$("pick").addEventListener("click", async () => {
  const dir = await invoke("pick_folder");
  if (dir) $("outdir").value = dir;
});

$("clip").addEventListener("click", async () => {
  const raw = $("url").value.trim();
  if (!raw) return log("Paste a video URL first.");
  const url = resolveUrl(raw);
  const start = parseTime($("start").value), end = parseTime($("end").value);
  if (!url) return;
  if (start == null || end == null || end <= start) return log("Invalid start/end times.");
  $("clip").disabled = true; $("open").disabled = true;
  log(`Clipping ${fmt(start)} → ${fmt(end)} …`);
  try {
    const result = await invoke("clip", {
      url, start, end,
      quality: $("quality").value,
      outDir: $("outdir").value || null,
    });
    lastOutputDir = result.dir;
    $("open").disabled = false;
    log("Done: " + result.path);
  } catch (err) { reportError("Clip", err); }
  $("clip").disabled = false;
});

$("open").addEventListener("click", async () => {
  if (lastOutputDir) await invoke("open_folder", { path: lastOutputDir });
});

$("update").addEventListener("click", async () => {
  $("update").disabled = true;
  log("Updating yt-dlp …");
  try { log(await invoke("update_ytdlp")); }
  catch (err) { log("Update failed: " + err); }
  $("update").disabled = false;
});

$("help").addEventListener("click", () => { const el = $("help-panel"); el.hidden = !el.hidden; });
