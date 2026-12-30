use serde::Serialize;
use std::io::{BufRead, BufReader};
use std::path::{Path, PathBuf};
use std::process::{Command, Stdio};
use tauri::{AppHandle, Emitter, Manager};
use tauri_plugin_dialog::DialogExt;

/// Locate a bundled sidecar binary (yt-dlp / ffmpeg / deno).
/// Search order: next to the app executable (Tauri externalBin layout),
/// app resource dir, then PATH (dev machines).
fn sidecar(app: &AppHandle, name: &str) -> PathBuf {
    let exe_name = if cfg!(windows) {
        format!("{name}.exe")
    } else {
        name.to_string()
    };
    if let Ok(exe) = std::env::current_exe() {
        if let Some(dir) = exe.parent() {
            let p = dir.join(&exe_name);
            if p.exists() {
                return p;
            }
        }
    }
    if let Ok(res) = app.path().resource_dir() {
        let p = res.join(&exe_name);
        if p.exists() {
            return p;
        }
    }
    PathBuf::from(exe_name) // fall back to PATH
}

fn base_cmd(app: &AppHandle) -> Command {
    let mut cmd = Command::new(sidecar(app, "yt-dlp"));
    // yt-dlp needs a JS runtime for full YouTube format access; use the
    // bundled deno sidecar when present.
    let deno = sidecar(app, "deno");
    if deno.exists() {
        cmd.arg("--js-runtimes").arg(format!("deno:{}", deno.display()));
    }
    // Point yt-dlp at the bundled ffmpeg when present.
    let ffmpeg = sidecar(app, "ffmpeg");
    if ffmpeg.exists() {
        if let Some(dir) = ffmpeg.parent() {
            cmd.arg("--ffmpeg-location").arg(dir);
        }
    }
    cmd.arg("--no-playlist");
    cmd
}

#[derive(Serialize)]
struct VideoInfo {
    title: String,
    uploader: Option<String>,
    duration: Option<f64>,
    thumbnail: Option<String>,
}

#[tauri::command]
async fn fetch_info(app: AppHandle, url: String) -> Result<VideoInfo, String> {
    let output = base_cmd(&app)
        .args(["--dump-json", "--no-warnings", &url])
        .output()
        .map_err(|e| format!("could not run yt-dlp: {e}"))?;
    if !output.status.success() {
        return Err(String::from_utf8_lossy(&output.stderr)
            .lines()
            .last()
            .unwrap_or("yt-dlp failed")
            .to_string());
    }
    let v: serde_json::Value =
        serde_json::from_slice(&output.stdout).map_err(|e| format!("bad yt-dlp output: {e}"))?;
    Ok(VideoInfo {
        title: v["title"].as_str().unwrap_or("(untitled)").to_string(),
        uploader: v["uploader"].as_str().map(String::from),
        duration: v["duration"].as_f64(),
        thumbnail: v["thumbnail"].as_str().map(String::from),
    })
}

#[derive(Serialize)]
struct ClipResult {
    path: String,
    dir: String,
}

fn format_selector(quality: &str) -> &'static str {
    match quality {
        "720" => "bv*[height<=720][ext=mp4]+ba[ext=m4a]/b[height<=720][ext=mp4]/b[height<=720]",
        "480" => "bv*[height<=480][ext=mp4]+ba[ext=m4a]/b[height<=480][ext=mp4]/b[height<=480]",
        "360" => "bv*[height<=360][ext=mp4]+ba[ext=m4a]/b[height<=360][ext=mp4]/b[height<=360]",
        "audio" => "ba/b",
        _ => "bv*[ext=mp4]+ba[ext=m4a]/b[ext=mp4]/bv*+ba/b",
    }
}

#[tauri::command]
async fn clip(
    app: AppHandle,
    url: String,
    start: f64,
    end: f64,
    quality: String,
    out_dir: Option<String>,
) -> Result<ClipResult, String> {
    if end <= start {
        return Err("end must be after start".into());
    }
    let dir: PathBuf = match out_dir {
        Some(d) if !d.trim().is_empty() => PathBuf::from(d),
        _ => app
            .path()
            .download_dir()
            .map_err(|e| format!("no Downloads folder: {e}"))?,
    };
    std::fs::create_dir_all(&dir).map_err(|e| e.to_string())?;

    let audio = quality == "audio";
    let template = dir.join("%(title).80B [%(id)s] clip.%(ext)s");
    let mut cmd = base_cmd(&app);
    cmd.arg("--download-sections")
        .arg(format!("*{start}-{end}"))
        .arg("--force-keyframes-at-cuts")
        .arg("-f")
        .arg(format_selector(&quality))
        .arg("--newline")
        .arg("-o")
        .arg(&template);
    if audio {
        cmd.args(["-x", "--audio-format", "mp3"]);
    } else {
        cmd.args(["--merge-output-format", "mp4"]);
    }
    cmd.arg(&url)
        .stdout(Stdio::piped())
        .stderr(Stdio::piped());

    let mut child = cmd
        .spawn()
        .map_err(|e| format!("could not run yt-dlp: {e}"))?;

    // Drain stderr on a thread so a chatty ffmpeg cannot deadlock the pipe.
    let stderr_thread = child.stderr.take().map(|stderr| {
        std::thread::spawn(move || {
            let mut buf = String::new();
            use std::io::Read;
            let mut stderr = stderr;
            let _ = stderr.read_to_string(&mut buf);
            buf
        })
    });

    // Stream yt-dlp/ffmpeg output to the UI log; remember the final file.
    let mut final_path: Option<String> = None;
    if let Some(stdout) = child.stdout.take() {
        for line in BufReader::new(stdout).lines().map_while(Result::ok) {
            let trimmed = line.trim();
            if let Some(rest) = trimmed.strip_prefix("[Merger] Merging formats into \"") {
                final_path = Some(rest.trim_end_matches('"').to_string());
            } else if let Some(rest) = trimmed.strip_prefix("[download] Destination: ") {
                final_path = Some(rest.to_string());
            } else if let Some(rest) = trimmed.strip_prefix("[ExtractAudio] Destination: ") {
                final_path = Some(rest.to_string());
            }
            if !trimmed.is_empty() {
                let _ = app.emit("ytclipper-progress", trimmed.to_string());
            }
        }
    }
    let status = child.wait().map_err(|e| e.to_string())?;
    if !status.success() {
        let err = stderr_thread
            .and_then(|t| t.join().ok())
            .unwrap_or_default();
        let last = err.lines().rev().find(|l| !l.trim().is_empty()).unwrap_or("");
        return Err(format!(
            "yt-dlp exited with {status}. {last} (try “Update yt-dlp”)"
        ));
    }
    let path = final_path.ok_or("clip finished but output file was not reported")?;
    // With --force-keyframes-at-cuts the merged file is the final artifact;
    // make sure it exists before claiming success.
    if !Path::new(&path).exists() {
        return Err(format!("output file missing: {path}"));
    }
    Ok(ClipResult {
        path,
        dir: dir.display().to_string(),
    })
}

#[tauri::command]
async fn update_ytdlp(app: AppHandle) -> Result<String, String> {
    let output = Command::new(sidecar(&app, "yt-dlp"))
        .arg("--update")
        .output()
        .map_err(|e| format!("could not run yt-dlp: {e}"))?;
    let text = format!(
        "{}{}",
        String::from_utf8_lossy(&output.stdout),
        String::from_utf8_lossy(&output.stderr)
    );
    if output.status.success() {
        Ok(text.trim().to_string())
    } else {
        Err(text.trim().to_string())
    }
}

#[tauri::command]
async fn pick_folder(app: AppHandle) -> Option<String> {
    app.dialog()
        .file()
        .blocking_pick_folder()
        .map(|p| p.to_string())
}

#[tauri::command]
async fn open_folder(app: AppHandle, path: String) -> Result<(), String> {
    use tauri_plugin_opener::OpenerExt;
    app.opener()
        .open_path(path, None::<&str>)
        .map_err(|e| e.to_string())
}

pub fn run() {
    tauri::Builder::default()
        .plugin(tauri_plugin_dialog::init())
        .plugin(tauri_plugin_opener::init())
        .invoke_handler(tauri::generate_handler![
            fetch_info,
            clip,
            update_ytdlp,
            pick_folder,
            open_folder
        ])
        .run(tauri::generate_context!())
        .expect("error while running ytclipper");
}
