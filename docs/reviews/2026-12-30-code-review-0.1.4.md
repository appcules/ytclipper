# Code Review — 2026-12-30 (0.1.4 diff)

Scope: 0.1.4 fixes from commit `c805b5b` — 9 findings from the earlier 2026-12-30 review applied by Muse.

Reviewed by Claude Code (claude-sonnet-4-6).

---

## Findings

### 1. IMPORTANT — `app.js` finding #8 fix regresses URL-timestamp auto-fill

**Files:** `src/app.js:49`, `src/index.html:31`

The fix for finding #8 removed the `=== "0:30"` sentinel so a typed `0:30` is not overwritten when a URL with `?t=` is pasted. However, `index.html` still initializes the start field with `value="0:30"`. The replacement guard `!$('start').value.trim()` requires the field to be empty, but it never is on page load — it contains "0:30".

**Failure scenario:** User opens the app; start field shows `0:30` (HTML default). User pastes `https://youtube.com/watch?v=X&t=90`. `normalizeUrl` returns `n.start = 90`, but `!$('start').value.trim()` is `false` because the field is not empty. Auto-fill does not fire; start stays `0:30` instead of becoming `1:30`.

**Fix:** In `src/index.html` line 31, change `value="0:30"` to `value=""` and add `placeholder="0:30"`. This makes the field empty on load (auto-fill works) while still showing `0:30` as a hint.

---

### 2. NIT — `printf` fix for signing secrets is incomplete; `keyAlias` still uses `echo`

**File:** `.github/workflows/build-android.yml:34`

Finding #9's fix changed `storePassword` and `keyPassword` to `printf`, but `keyAlias` on line 34 still uses `echo "keyAlias=$KEY_ALIAS"`. If `KEY_ALIAS` starts with `-n`, bash's `echo` treats it as a flag, suppresses the trailing newline, and fuses the `keyAlias` and `keyPassword` lines in `keystore.properties`, corrupting the file.

**Fix:**
```yaml
printf 'keyAlias=%s\n' "$KEY_ALIAS"
```

---

## Pre-existing items (not regressions, but worth fixing)

### 3. PRE-EXISTING — Timeout arm silently swallows `try_wait()` errors

**File:** `src-tauri/src/lib.rs:338`

The new `Disconnected` arm correctly propagates `try_wait()` errors with `.map_err(|e| e.to_string())?`, but the unchanged `Timeout` arm uses `if let Ok(Some(st)) = child.try_wait()`, silently discarding `Err`. An OS error (e.g. `ECHILD`) would cause the `Timeout` arm to loop for the full 60-minute deadline before killing the child and returning a misleading timeout error.

**Fix:** Mirror the `Disconnected` arm — replace `if let Ok(Some(st)) = child.try_wait()` with the `?`-propagating form.

---

### 4. PRE-EXISTING — `return@repeat` is `continue`, not `break`, in Kotlin

**File:** `android-app/app/src/main/java/com/appcules/ytclipper/MainActivity.kt:381`

`return@repeat` exits the current lambda iteration (equivalent to `continue`) rather than breaking out of the loop. When the produced file is found on iteration N, iterations N+1–10 still run with no sleep. No wrong result, but all 10 iterations always execute.

**Fix:** Replace `repeat(10) { ... return@repeat }` with a `for` loop and `break`, or wrap in `run { }` and use `return@run`.

---

### 5. PRE-EXISTING — No Dependabot config for SHA-pinned GitHub Actions

**File:** `.github/` (missing `dependabot.yml`)

All 7 actions across the 3 workflows are now SHA-pinned, but there is no `.github/dependabot.yml` with `package-ecosystem: github-actions`. Pinned SHAs receive no automated update PRs, so security advisories for the pinned action versions will not surface.

**Fix:**
```yaml
# .github/dependabot.yml
version: 2
updates:
  - package-ecosystem: github-actions
    directory: /
    schedule:
      interval: weekly
```

---

## Summary

| # | Severity | File | Finding |
|---|----------|------|---------|
| 1 | Important | `src/app.js:49`, `src/index.html:31` | #8 fix regresses URL-timestamp auto-fill — start field default `value="0:30"` makes the new empty-field guard always false |
| 2 | Nit | `build-android.yml:34` | `printf` fix incomplete — `keyAlias` still uses `echo` |
| 3 | Pre-existing | `src-tauri/src/lib.rs:338` | Timeout arm silently swallows `try_wait()` errors; asymmetric with the new Disconnected arm |
| 4 | Pre-existing | `MainActivity.kt:381` | `return@repeat` is `continue` not `break`; loop always runs all 10 iterations |
| 5 | Pre-existing | `.github/` | No Dependabot config for SHA-pinned actions — update-staleness risk |
