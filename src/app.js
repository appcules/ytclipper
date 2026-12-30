const { invoke } = window.__TAURI__.core;
const { listen } = window.__TAURI__.event;
const $ = (id) => document.getElementById(id);
const log = (line) => { const el = $("log"); el.textContent += line + "\n"; el.scrollTop = el.scrollHeight; };

// Accept "90", "1:30", "1:02:30" (also "1m30s" style is NOT accepted here).
function parseTime(s) {
  s = String(s).trim();
  if (!s) return null;
  if (/^\d+(\.\d+)?$/.test(s)) return parseFloat(s);
  const parts = s.split(":");
  if (parts.length > 3 || parts.some((p) => !/^\d+(\.\d+)?$/.test(p))) return null;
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

listen("ytclipper-progress", (e) => log(e.payload));

let lastOutputDir = null;

$("fetch").addEventListener("click", async () => {
  const url = $("url").value.trim();
  if (!url) return log("Paste a video URL first.");
  $("fetch").disabled = true;
  try {
    const info = await invoke("fetch_info", { url });
    $("thumb").src = info.thumbnail || "";
    $("title").textContent = info.title;
    $("meta").textContent = `${info.uploader || ""} · duration ${fmt(info.duration || 0)}`;
    $("info").hidden = false;
    log(`Fetched: ${info.title} (${fmt(info.duration || 0)})`);
  } catch (err) { log("Fetch failed: " + err); }
  $("fetch").disabled = false;
});

$("pick").addEventListener("click", async () => {
  const dir = await invoke("pick_folder");
  if (dir) $("outdir").value = dir;
});

$("clip").addEventListener("click", async () => {
  const url = $("url").value.trim();
  const start = parseTime($("start").value), end = parseTime($("end").value);
  if (!url) return log("Paste a video URL first.");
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
  } catch (err) { log("Clip failed: " + err); }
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
