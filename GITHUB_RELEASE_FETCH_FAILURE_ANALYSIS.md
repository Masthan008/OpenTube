# GitHub Release Fetch Failure: Analysis and Proposed Fix Plan

**Status:** Implemented after review.

## Problem

The GitHub flavor can report that it could not check for updates. This review covers release metadata retrieval (stable and nightly) and traces where that failure is hidden. Downloading an APK and Android's install/signature checks are separate stages and should not be conflated with “get release failed.”

## Current flow

`UpdateRepository` is the shared release client for:

1. The manual Settings check (`SettingsHomeViewModel.checkForUpdates`).
2. The launch check (`UpdateLaunchViewModel` → `releaseForLaunch`).
3. The scheduled background notification check (`UpdateCheckWorker` → `releaseToNotify`).

The repository selects one of two GitHub API endpoints, forces a network request, converts non-2xx responses to `IOException`, decodes the JSON, and maps the response to an `AppRelease`. Stable builds use `/releases/latest`; nightly builds use `/releases/tags/nightly`.

## Findings

### 1. The user-visible failure currently has no diagnostic detail — confirmed

The manual Settings check catches every exception and maps it to `UpdateCheckState.Failed`. Its message is generic (“Couldn't check for updates. Check your connection.”). The launch and background paths also turn fetch exceptions into `null`. `UpdateRepository` does not log the exception or response body/status beyond putting the HTTP code in an exception that callers discard.

This means network/TLS/time-out errors, GitHub API errors (including rate limits), invalid JSON, and unexpected response content all look alike. The source does not establish which one the reported device encountered.

### 2. API URL looks old but matches this checkout — not a confirmed root cause

Both configured URLs use `Masthan008/OpenTube`, which matches this checkout's `origin` remote. Changing the owner/path based only on its appearance would be speculative. I could not successfully verify the live API response from this environment.

### 3. Existing tests cover parsing and asset selection, not the HTTP fetch boundary — confirmed

`GitHubReleaseTest` covers release JSON mapping, version checks, nightly run handling, and APK selection. There is no `UpdateRepository` HTTP test in `app/src/test/java/io/github/aedev/flow/data/update/`. Therefore endpoint selection, status handling, malformed/empty responses, and repository state after failed requests have no focused regression coverage.

### 4. Release lookup can succeed while yielding no update — confirmed behavior to distinguish

A successful response maps to `null` when the installed build is current, no newer release exists, the stable release has no compatible APK, or the nightly has no newer nightly APK. That is different from an HTTP/JSON failure, but launch/background paths also return `null` for exceptions, hiding the distinction outside Settings.

## Issue tracker and live verification limits

- The local checkout is clean and reports `main...origin/main`; `HEAD` and the local `origin/main` ref are both `47b9b4f2` (`v3.2.3`).
- The required `git pull --ff-only origin main` could not update the tracking refs because Git could not open `.git/FETCH_HEAD` (`Permission denied`). The matching local refs show no known divergence, but they do not prove the remote has not advanced.
- `gh issue list` could not run because GitHub CLI is not authenticated. Direct public API requests from the sandbox failed at the connection layer. Search results did not identify a matching release-fetch issue. I cannot confirm whether a relevant report exists in the repository tracker.
- `graphify-out/graph.json` is absent, and the `graphify` command is not installed, so the graph query instruction could not be applied.

## Root-cause assessment

**Most likely actionable defect in the app:** failures are swallowed without recording their type or source, preventing diagnosis and making retries appear as a generic connectivity problem.

**Not established:** whether the triggering failure was GitHub availability, Android device connectivity/TLS, API rate limiting, an unexpected/missing release, malformed JSON, or a release asset mismatch. No user log, HTTP status, app build/channel, or reproduction details were available.

## Proposed implementation after review

1. Add focused `UpdateRepository` tests for stable/nightly endpoint selection, successful current/newer release responses, non-2xx responses, rate-limit/server errors, malformed or empty JSON, and a valid release with no compatible/newer APK.
2. Preserve useful failure context at the repository boundary and log a sanitized diagnostic (endpoint category, HTTP status or exception type; never log tokens or full response bodies). Keep launch/background behavior non-fatal.
3. Ensure UI state differentiates “check failed” from “no update available” and remains retryable. Keep user-facing text in the default `strings.xml` as required by the project.
4. Verify that the `github` flavor points at this repository’s intended release channel and that its published stable/nightly releases contain the expected assets. Do not change the repository endpoint unless live verification shows it is wrong.
5. Validate the focused behavior and the `github` and `foss` flavor compilation/build requirements after implementation. No performance benefit is expected or claimed.

## Implementation and verification

- `UpdateRepository` now logs the release channel and a sanitized HTTP status or exception class when a fetch fails. It does not log response bodies or credentials, and it continues to rethrow failures for the existing UI/background handling.
- Added `UpdateRepositoryTest` covering stable/nightly endpoint selection, a successful newer release, HTTP error propagation, invalid JSON, launch retry after failure, and a release with no compatible APK.
- Passed: `ktlintCheck`, `:app:compileGithubDebugKotlin`, `:app:compileFossDebugKotlin`, and focused `UpdateRepositoryTest` (6/6).
- The full `:app:testGithubDebugUnitTest` run completed with 6,373 tests, 23 failures, and 46 skipped. The updater tests passed. The failures were in profile/storage and Discord preference tests, outside the changed updater files; no baseline comparison was run.
- The API owner/path still matches this checkout's Git remote. Live stable/nightly API verification was unavailable in this environment; no endpoint change was made.
- `graphify update .` could not run because `graphify` is not installed and `graphify-out/graph.json` is absent.

The review checkpoint is complete. Changes are limited to release-fetch diagnostics and focused tests; release download and installation behavior was not changed.

## Source locations

- `app/src/main/java/io/github/aedev/flow/data/update/UpdateRepository.kt` — endpoint selection, HTTP request, parse/map, exception swallowing in launch/background helpers.
- `app/src/main/java/io/github/aedev/flow/ui/screens/settings/home/SettingsHomeViewModel.kt` — manual check exception mapping.
- `app/src/main/java/io/github/aedev/flow/ui/screens/update/UpdateLaunchViewModel.kt` — launch behavior.
- `app/src/main/java/io/github/aedev/flow/notification/UpdateCheckWorker.kt` — scheduled background caller.
- `app/src/main/java/io/github/aedev/flow/data/update/GitHubRelease.kt` — release parsing and APK mapping.
- `app/src/test/java/io/github/aedev/flow/data/update/GitHubReleaseTest.kt` — current parsing/asset coverage.
