# OpenTube v3.2.3

**Release date:** 2026-12-02
**Status:** Stable
**Developer:** Masthan Valli ([@Masthan008](https://github.com/Masthan008))

Welcome to **OpenTube v3.2.3**!
This release resolves the Android in-app and manual APK update conflict caused by ephemeral CI signing keys, locks all GitHub Releases to the permanent official OpenTube signing certificate (`SHA-256: c194e3b1...`), and adds a pre-install certificate check in the in-app updater.

> **One-Time Note for Existing Users (v3.1.0 – v3.2.2):**
> Earlier CI releases (`v3.1.0`, `v3.2.0`, `v3.2.1`, `v3.2.2`) were signed with temporary per-build certificates. Because Android blocks updating an app across different certificates, please export a backup in **Settings → Backup & Restore**, uninstall the old version **once**, and install **OpenTube v3.2.3**. Every update from `v3.2.3` onward (`v3.2.4`, etc.) will install cleanly in-place!

## What's New in OpenTube v3.2.3

- **Permanent Official Signing Certificate Enforced in CI**:
  - Updated GitHub Release workflows to decode the permanent OpenTube keystore from secrets and verify `apksigner` SHA-256 (`c194e3b123a172bc27754a0c666ccad04f45eb56a104caf41fa2aa552c0319ad`) on every APK before publishing.
- **Pre-Install Updater Signature Guard**:
  - `UpdateDownloadWorker` now checks the downloaded APK's signing certificate against your currently installed build prior to invoking Android PackageInstaller, preventing silent installer failures and linking directly to GitHub Releases if a clean reinstall is needed.
- **Ecosystem Connection**:
  - Connected `https://open-tube-website.vercel.app/` directly to live OpenTube Android & Desktop GitHub Releases.
