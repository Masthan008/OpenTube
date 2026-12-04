# OpenTube v3.2.4

**Release date:** 2026-12-05
**Status:** Stable
**Developer:** Masthan Valli ([@Masthan008](https://github.com/Masthan008))

Welcome to **OpenTube v3.2.4**!
This release builds on `v3.2.3`'s permanent release signing and updater certificate check with Share Together reliability improvements, detailed updater fetch diagnostics, and CI test/formatting fixes across all flavors.

> **One-Time Note for Existing Users (v3.1.0 – v3.2.2):**
> Earlier CI releases (`v3.1.0`–`v3.2.2`) used ephemeral signing keys. If you have not yet upgraded to `v3.2.3+`, export a backup in **Settings → Backup & Restore**, uninstall the old build once, and install **OpenTube v3.2.4**. Every future update from `v3.2.3+` installs smoothly in-place.

## What's New in OpenTube v3.2.4

- **Share Together Room & Voice Stability**:
  - Refactored `ShareTogetherManager` into focused room frame and messaging handlers (`ShareTogetherRoomFrameHandler`, `ShareTogetherRoomMessaging`) and stabilized Nostr relay pool sync, voice controls, and room tabs/chat UI.
- **Updater Diagnostics**:
  - `UpdateRepository` now logs clear HTTP status and network exception details when release fetches fail, with dedicated unit coverage.
- **CI Test & Formatting Fixes**:
  - Updated `store_inventory.tsv` for `AppUpdateInstaller`'s `cacheDir/updates` FileProvider fallback and resolved Kotlin formatting violations (`spotlessCheck`).
