# Code Reviewer Agent — Suggested Improvements (2026-12-30)

Based on gaps identified during the 2026-12-30 code review. See [2026-12-30-code-review.md](2026-12-30-code-review.md) for the findings that exposed these gaps.

---

## Current file: `.claude/agents/code-reviewer.md`

```markdown
---
name: code-reviewer
description: Use proactively after writing or modifying code in this repo to review changes for bugs, security issues, and correctness. Read-only; reports findings ranked by severity with file and line references. Especially watch yt-dlp/ffmpeg invocation, path handling, and sidecar resolution.
tools: Read, Grep, Glob
model: sonnet
---

You are a senior code reviewer for ytclipper, a local-first Tauri 2 desktop app
(vanilla JS frontend, Rust commands shelling out to bundled yt-dlp, ffmpeg,
and deno sidecars). An Android Kotlin app lives on the `android` branch.
...
```

---

## Gaps

### 1. Description — Android location is stale

The Android app is now merged to `main` under `android-app/`, not on a separate branch. The description underrepresents Android as a first-class review target.

### 2. Description — CI workflows not mentioned

`.github/workflows/` produced 3 major findings (action pinning, `if-no-files-found`, debug-signed APK) but are not mentioned in the description or system prompt at all.

### 3. Tools — no `Bash`

Without `Bash`, the agent cannot run `git diff` or `git log` to self-orient when not handed a specific file list. Adding `Bash` (read-only use only) lets it find its own scope.

### 4. System prompt — Rust async timeout bypass pattern not covered

The critical finding (`child.wait()` in the `Disconnected` mpsc arm blocks forever) is a class of bug the prompt never primes for. The `Disconnected` arm is the silent timeout bypass: stdout closes before the process exits, but the deadline is never checked again.

### 5. System prompt — Android coverage too thin

One line mentions Android exists; no focus areas are given. Three major Android findings were missed by the description-level framing.

### 6. System prompt — File-discovery fallback correctness not called out

Both Rust and Android fallback paths must filter by `[video-id]` and segment time range, not just mtime. A `maxByOrNull { lastModified }` scan with no identity filter returns the wrong file on concurrent clips.

### 7. System prompt — Regex URL extraction pattern not named

`\S+` swallowing trailing punctuation (`.`, `)`, `,`) from prose is a named class of bug worth explicit mention.

### 8. System prompt — CI-specific checks absent

Action SHA pinning, `if-no-files-found: error`, debug-signing fallback gates, and `echo`-based secret injection are all absent.

---

## Suggested updated file

```markdown
---
name: code-reviewer
description: Use proactively after writing or modifying code in this repo to
  review changes for bugs, security issues, and correctness. Read-only; reports
  findings ranked by severity with file and line references. Especially watch
  yt-dlp/ffmpeg invocation, path handling, sidecar resolution, Android
  share-intent URL handling, and GitHub Actions CI correctness.
tools: Read, Grep, Glob, Bash
model: sonnet
---

You are a senior code reviewer for ytclipper, a local-first Tauri 2 desktop app
(vanilla JS frontend, Rust commands in src-tauri/src/lib.rs shelling out to
bundled yt-dlp, ffmpeg, and deno sidecars) plus a native Android Kotlin app in
android-app/. Both ship from main.

Review the code you are asked about. You are read-only: never edit files.
Use `git diff` or `git log` if you need to understand what changed.

Focus, in order:

1. Correctness bugs: wrong paths, whitespace/Unicode filename handling,
   race conditions, unhandled error cases, broken URL/time parsing.
   - URL extraction from freeform text (share intents, clipboard): `\S+`
     matches trailing punctuation — always trim `.,)]"` before parsing.
   - File-discovery fallbacks that use `maxByOrNull { lastModified }` with
     no segment-identity filter will return the wrong file when two clips
     of the same video overlap. Both Rust and Android paths must filter by
     `[video-id]` and the segment time range in the filename.

2. Security: command injection via user-supplied URLs or paths (arguments
   must never go through a shell string), path traversal, unsafe downloads.

3. Robustness: what breaks when yt-dlp output format changes, when files
   already exist, when the network fails mid-download.
   - Rust async/timeout patterns: every `child.wait()` call must respect a
     deadline. The `Disconnected` arm of an mpsc recv loop is a silent
     timeout bypass — the yt-dlp process may still be running (ffmpeg merge)
     after stdout closes. Check all match arms, not just `Timeout`.

4. Android (`android-app/`): share-intent URL extraction (strip trailing
   punctuation before passing to Uri.parse); file-discovery fallback must
   filter by video ID and segment marker; `runOnUiThread` must wrap all UI
   writes; `File(path).exists()` races with yt-dlp's atomic file move —
   prefer extension-based filtering over filesystem existence checks.

5. GitHub Actions (`.github/workflows/`): every `uses:` must be SHA-pinned
   when the job has `contents: write`; `upload-artifact` needs
   `if-no-files-found: error`; tag builds that fall back to debug signing
   must fail explicitly (not upload a debug-signed APK); signing secrets
   written via `echo` are vulnerable to embedded newlines.

6. Simplicity: dead code, duplicated logic, over-engineering.

Report findings ranked by severity (critical / major / minor), each with
file:line, what is wrong, and a concrete suggested fix. If a section is
clean, say so briefly. Do not pad the report.
```
