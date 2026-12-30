# Code Review — 2026-12-30

Scope: commits `34d27c7`–`d965a97` (0.1.3 fixes, Android app, GitHub Actions CI, open-source merge).

Reviewed by Claude Code (claude-sonnet-4-6) using 7-angle high-effort review.

---

## Findings

### 1. CRITICAL — `clip_blocking` Disconnected arm blocks forever, bypassing the 3600s timeout

**File:** `src-tauri/src/lib.rs:361`

```rust
Err(mpsc::RecvTimeoutError::Disconnected) => {
    break child.wait().map_err(|e| e.to_string())?;
}
```

`child.wait()` is called without enforcing `deadline`. When yt-dlp finishes downloading all fragments and closes its stdout pipe, the sender thread drops `tx` and fires `Disconnected` — but the yt-dlp process may still be alive while ffmpeg performs the merge. If ffmpeg hangs (Windows named-pipe stall, corrupt fragment, network-mounted output directory), `child.wait()` parks the `spawn_blocking` thread permanently. The UI shows a frozen progress bar with no cancel path; the app must be force-killed. The 3600s deadline is never consulted again once this arm fires.

**Fix:** Replace the bare `child.wait()` with the same `try_wait` + deadline poll used in the `Timeout` arm.

---

### 2. MAJOR — Debug-signed APK is published as release artifact when signing secrets are absent

**File:** `.github/workflows/build-android.yml:47`

```yaml
apk=$(find android-app/app/build/outputs/apk/release -name "*.apk" | head -1)
cp "$apk" "dist/ytclipper_${version}_android-arm64.apk"
```

When `YTCLIPPER_ANDROID_KEYSTORE_BASE64` is not set (fork runs, manual dispatch without secrets), the `else` branch skips writing `keystore.properties`. Gradle's explicit debug-signing fallback (in `build.gradle.kts`) produces `app-release.apk` signed with the debug key. `find -name "*.apk"` matches it, CI is green, and the artifact is uploaded and attached to the GitHub Release. Any user who installed the official release-signed APK cannot install this version — Android returns `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. The workflow's own comment at line 4 acknowledges the debug fallback but there is no CI gate against it.

**Fix:** Fail the build explicitly when secrets are absent on tag builds:
```yaml
if [ -z "$KEYSTORE_BASE64" ] && [[ "$GITHUB_REF" == refs/tags/* ]]; then
  echo "ERROR: signing secrets required for tag builds"; exit 1
fi
```
Also change `find -name "*.apk"` to `find -name "app-release.apk"` to avoid matching unsigned variants by name.

---

### 3. MAJOR — All CI workflows pin actions by mutable tag, with `contents: write`

**Files:** `.github/workflows/build-android.yml:15`, `build-macos.yml:15`, `build-windows.yml:15`

```yaml
permissions:
  contents: write
# ...
- uses: actions/checkout@v4
- uses: softprops/action-gh-release@v2
```

Every `uses:` reference is pinned to a mutable tag (`@v4`, `@v2`). An attacker who compromises any of the action maintainer accounts can silently move the tag to a malicious commit. On the next version-tag build, arbitrary code runs in a job with `contents: write`, allowing replacement of release artifacts with backdoored binaries that users download as the official installer or APK.

**Fix:** Pin every action to its full commit SHA:
```yaml
- uses: actions/checkout@11bd71901bbe5b1630ceea73d27597364c9af683 # v4.2.2
```

---

### 4. MAJOR — `upload-artifact` missing `if-no-files-found: error`; empty releases pass CI silently

**Files:** `.github/workflows/build-windows.yml:36`, `build-macos.yml:37`, `build-android.yml:51`

```yaml
- uses: actions/upload-artifact@v4
  with:
    name: ytclipper-windows
    path: |
      src-tauri/target/release/bundle/nsis/*.exe
      src-tauri/target/release/bundle/msi/*.msi
    retention-days: 30
```

`actions/upload-artifact@v4` defaults `if-no-files-found` to `warn`. If the build produces no installer (misconfigured `tauri.conf.json`, missing sidecar, bundler error that exits 0), the upload step passes with a warning. `softprops/action-gh-release` then attaches zero files. A release tag is published with only a source archive; users see a release with no downloadable installer.

**Fix:** Add `if-no-files-found: error` to every `upload-artifact` step in all three workflow files.

---

### 5. MAJOR — Android `handleShareIntent` regex captures trailing punctuation, breaking share-to-clip for URLs in prose text

**File:** `android-app/app/src/main/java/com/appcules/ytclipper/MainActivity.kt:78`

```kotlin
val url = Regex("""https?://\S+""").find(text)?.value ?: text
```

`\S+` matches trailing punctuation (`.`, `)`, `,`) from surrounding prose. For a shared message like `"Watch this: https://youtu.be/AAAAAAAAAAA."`, the captured URL is `https://youtu.be/AAAAAAAAAAA.`. `Uri.parse` gives host `youtu.be` correctly, but `pathSegments[0]` becomes `AAAAAAAAAAA.` (12 chars including the period), failing the `[A-Za-z0-9_-]{11}` ID check. `normalizedOrWarn` returns null and the user sees an error rather than the URL prefilling — breaking the primary Android use case of sharing from a messaging app.

**Fix:**
```kotlin
val url = Regex("""https?://\S+""").find(text)?.value
    ?.trimEnd('.', ',', ')', ']', '"', '\'', '!')
    ?: text
```

---

### 6. MAJOR — Android file-discovery fallback has no segment-identity filter; concurrent clips return the wrong file

**File:** `android-app/app/src/main/java/com/appcules/ytclipper/MainActivity.kt:375`

```kotlin
val produced = printed?.let { File(it) }
    ?: outDir.listFiles()
        ?.filter { it.absolutePath !in before && it.isFile }
        ?.maxByOrNull { it.lastModified() }
```

The fallback returns the most-recently-modified new file in `outDir` with no check for segment identity (no `[id]` or `start-end` marker filter, unlike the desktop fallback in `lib.rs`). If two clips of the same video are started in quick succession, the first clip's fallback thread picks up the second clip's partially-written file (later mtime) and sets `lastClip` to it. The user shares the wrong segment.

**Fix:** Mirror the desktop logic — filter by `[video-id]` and the `start-end` segment marker in the filename.

---

### 7. MAJOR — `File(it).exists()` in the printed-path filter races with yt-dlp's file move on slow devices

**File:** `android-app/app/src/main/java/com/appcules/ytclipper/MainActivity.kt:377`

```kotlin
val printed = response.out.lineSequence()
    .map { it.trim() }
    .lastOrNull { it.startsWith("/") && File(it).exists() }
```

yt-dlp prints the `after_move:filepath` line and then atomically moves the file. If `execute()` returns while the filesystem rename is still in-flight (slow device, cross-directory move on some Android FS), `File(it).exists()` returns false for the correct path and `printed` is null. The fallback `listFiles()` scan may also miss the file if the rename hasn't completed. `lastClip` ends up null or points to a stale file; Share stays disabled or shares the wrong output.

**Fix:** Remove the `File(it).exists()` guard from the filter and instead use the same extension-based check the desktop app uses:
```kotlin
.lastOrNull { !it.startsWith("[") && (it.endsWith(".mp4") || it.endsWith(".mp3") || it.endsWith(".mkv") || it.endsWith(".webm")) }
```

---

### 8. MINOR — Hardcoded `"0:30"` sentinel silently overwrites a user-typed start time when a URL with `t=` is pasted

**File:** `src/app.js:49`

```js
if (n.start != null && (!$("start").value.trim() || $("start").value.trim() === "0:30")) {
```

A user who types `0:30` as an intentional start time and then pastes a YouTube link containing `?t=120` has their start field silently overwritten to `2:00`. They clip the wrong segment without realising it.

**Fix:** Remove the `=== "0:30"` special case; only prefill when the field is empty.

---

### 9. MINOR — Signing secrets written via unquoted `echo`; embedded newline corrupts `keystore.properties`

**File:** `.github/workflows/build-android.yml:33`

```yaml
echo "storePassword=$KEYSTORE_PASSWORD"
```

If `KEYSTORE_PASSWORD` contains an embedded newline, `echo` splits the output across two lines. Java `Properties.load()` parses the second fragment as a bare key; `storePassword` is set to the truncated value and Gradle signing fails. GitHub's secret UI strips trailing newlines at input, making this unlikely in practice, but the workflow provides no guard.

**Fix:** Use `printf '%s\n' "$KEYSTORE_PASSWORD"` or pass credentials directly via Gradle `-P` flags instead of writing a properties file.

---

## Summary

| # | Severity | File | Finding |
|---|----------|------|---------|
| 1 | Critical | `src-tauri/src/lib.rs:361` | Disconnected arm hangs forever — no deadline check on `child.wait()` |
| 2 | Major | `build-android.yml:47` | Debug-signed APK published as release artifact on secret-less builds |
| 3 | Major | All workflow files | Mutable tag action pinning with `contents: write` — supply-chain risk |
| 4 | Major | `build-windows.yml:36`, `build-macos.yml:37`, `build-android.yml:51` | Missing `if-no-files-found: error` — silent empty release |
| 5 | Major | `MainActivity.kt:78` | `\S+` captures trailing punctuation, breaking share-to-clip for prose URLs |
| 6 | Major | `MainActivity.kt:375` | Android fallback has no segment filter — concurrent clips return wrong file |
| 7 | Major | `MainActivity.kt:377` | `File.exists()` race discards correct path on slow devices |
| 8 | Minor | `src/app.js:49` | `"0:30"` sentinel overwrites legitimately typed start time |
| 9 | Minor | `build-android.yml:33` | Unquoted `echo` of secret — embedded newline corrupts keystore.properties |
