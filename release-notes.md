# OpenTube v3.2.1

**Release date:** 2026-11-30
**Status:** Stable
**Developer:** Masthan Valli ([@Masthan008](https://github.com/Masthan008))

Welcome to **OpenTube v3.2.1**!
This release resolves in-app update installation issues on multiple mobile devices, introduces direct FileProvider installer fallback, and brings full compatibility with Android 17 and 16 KB memory page size architectures.

## What's New in OpenTube v3.2.1

- **In-App Updater Fixes & ABI Compatibility**:
  - Fixed APK asset selection algorithm in `GitHubRelease`: accurately matches device architecture (arm64-v8a, armeabi-v7a, x86_64, x86, or universal). Eliminates `INSTALL_FAILED_NO_MATCHING_ABIS` / `INSTALL_FAILED_UPDATE_INCOMPATIBLE` which caused the system error `"Android couldn't install the update. Try again"`.
  - Added Android 14+ / 15+ / 16+ / 17 Background Activity Launch (BAL) permission mode (`MODE_BACKGROUND_ACTIVITY_START_ALLOWED`) so package installer confirmation dialogs display reliably without being dropped by the OS.
  - Added `UPDATE_PACKAGES_WITHOUT_USER_ACTION` permission for seamless silent background updates on supported Android versions.
  - Added automatic fallback to direct system Package Installer (`Intent.ACTION_VIEW` via secure `FileProvider`) if a session fails or is blocked by OEM security frameworks (HyperOS/MIUI, ColorOS, Knox, EMUI).
  - Configured `<cache-path name="updates" path="updates/" />` in `shared_file_paths.xml` for FileProvider grants.

- **Android 17 & 16 KB Page Size Alignment**:
  - Upgraded build configurations for Android 17 (API 37) compile SDK and Android 16/17 target SDK.
  - Enabled 16 KB page size alignment for 64-bit native libraries (`useLegacyPackaging = false`), ensuring maximum performance and stability on next-generation Android devices.

- **Share Together Enhancements**:
  - Fixed music audio stream resolution and auto-pause when switching media modes.
  - Low-latency AAC-LC voice chat with automatic voice activity detection (VAD).
  - Synchronized Party and Host DJ playback controls.
  - Bottom-anchored chat input field with clean keyboard padding.
  - Removed deprecated support and donation sections from Settings.
