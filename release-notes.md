# OpenTube v3.2.5

**Release date:** 2026-12-06
**Status:** Stable
**Developer:** Masthan Valli ([@Masthan008](https://github.com/Masthan008))

Welcome to **OpenTube v3.2.5**!
This release resolves the Glance widget unit-test timeout under CI load and ships the stabilized Share Together rooms, updater failure diagnostics, and permanent official release signing.

> **One-Time Note for Existing Users (v3.1.0 – v3.2.2):**
> Earlier CI releases (`v3.1.0`–`v3.2.2`) used ephemeral signing keys. If you have not yet upgraded to `v3.2.3+`, export a backup in **Settings → Backup & Restore**, uninstall the old build once, and install **OpenTube v3.2.5**. Every future update from `v3.2.3+` installs smoothly in-place.

## What's New in OpenTube v3.2.5

- **Widget Unit-Test & CI Stability**:
  - Updated `NowPlayingContentTest` and `PlaylistContentTest` to use a 10-second `runGlanceAppWidgetUnitTest` timeout, eliminating cold-start CI flakes in `Unit tests`.
- **Share Together & Updater Diagnostics**:
  - Includes Share Together room/voice stabilization and detailed `UpdateRepository` release-fetch error logging.
