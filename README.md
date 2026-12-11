<div align="center">
  <img src="Assets/logo.png" alt="OpenTube" width="108" height="108">
  <h1>OpenTube Ecosystem</h1>
  <h3>The Ultimate Privacy-Respecting YouTube & YouTube Music Ecosystem with On-Device AI Recommendations</h3>

  <p>
    <a href="https://github.com/Masthan008/OpenTube/releases/latest"><b>Download Android APK</b></a> · 
    <a href="https://github.com/Masthan008/OpenTube-Desktop/releases"><b>Download Desktop App</b></a> · 
    <a href="https://open-tube-website.vercel.app/"><b>Official Website</b></a> · 
    <a href="https://github.com/Masthan008/OpenTube/discussions"><b>Discussions</b></a> · 
    <a href="LICENSE"><b>License (GPLv3)</b></a>
  </p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android%20%7C%20Android%20TV%20%7C%20Windows%20%7C%20macOS%20%7C%20Linux%20%7C%20Web-blue?style=flat-square" alt="Platforms">
    <img src="https://img.shields.io/badge/Android-8.0%2B-green?style=flat-square" alt="Android MinSdk">
    <img src="https://img.shields.io/badge/Desktop-Tauri%202%20%2B%20Rust-orange?style=flat-square" alt="Tauri">
    <img src="https://img.shields.io/badge/Web-React%20%2B%20Vite-cyan?style=flat-square" alt="Web">
    <img src="https://img.shields.io/badge/License-GPL--3.0-red?style=flat-square" alt="License">
  </p>
</div>

---

<p align="center">
  <b>OpenTube</b> is a unified, privacy-first YouTube and YouTube Music ecosystem spanning <b>Android (Mobile)</b>, <b>Desktop (Windows, macOS, Linux)</b>, and <b>Web</b>.<br>
  Built with modern UI frameworks, local encryption, real-time synchronized playback ("Share Together"), dynamic capsule notifications ("Origin Island"), and on-device AI recommendation engines — zero accounts, zero trackers, and complete data ownership.
</p>

---

## 🌐 The OpenTube Ecosystem

OpenTube delivers a seamless, synchronized experience across three coordinated platforms:

| Platform | Repository / Subdirectory | Technology Stack | Key Responsibilities |
| :--- | :--- | :--- | :--- |
| **📱 Mobile & TV (Android)** | Root (`/app`) | Kotlin, Jetpack Compose, Material 3, ExoPlayer/Media3, Room, Hilt | Native mobile & Android TV client, Origin Island, Share Together, gesture controls, background audio, PiP |
| **💻 Desktop** | `/Flow-desktop` | Tauri 2, Rust, React 19, TypeScript, Tailwind CSS v4, SQLite | Cross-platform desktop client (Windows, macOS, Linux), LAN sync, Discord Rich Presence, hardware video decoders |
| **🌍 Web** | `/flow-website` | React 18, Vite, TypeScript, Tailwind CSS, Framer Motion | Official project portal, release downloads, live changelog feeds, documentation, and FAQs |

---

## 🌟 Breakthrough Features Across the Ecosystem

### 🧠 On-Device Recommendation Engine (FlowNeuro & MusicBrain)
- **100% On-Device & Private**: Recommendation weights, topic affinities, and history never leave your device.
- **Multi-Temporal Analysis**: Distinguishes weekday vs. weekend viewing habits and morning vs. evening music moods.
- **Boredom & Drift Detection**: Detects topic saturation and gracefully injects fresh content before your feed becomes repetitive.
- **Complete Transparency**: Open the **Taste Dashboard** to inspect learned topic scores, adjust channel weights, or reset your profile anytime.
- **Portable Profile**: Export or import your entire taste profile across devices in JSON format.

### 🤝 Share Together (Decentralized Co-Watching & Listening)
- **Watch & Jam Together**: Synchronized YouTube video playback and music sessions across multiple devices with sub-second drift compensation.
- **Hybrid Connection Transport**:
  - **Local LAN/Wi-Fi**: Automatic peer discovery via UDP multicast/broadcast and local WebSocket relay.
  - **Remote / Cross-Network**: Decentralized Nostr relays with end-to-end PBKDF2/AES-GCM encrypted message payloads.
- **Real-Time Group Chat**: Seamless in-room text chat with customized user handles and avatar color tokens.
- **Live Rising Reactions**: Floating, physics-animated reaction particles (❤️, 🔥, 👏, 🚀, 😂).
- **Voice Calling & Audio Ducking**: Low-latency voice calls with mute/deafen controls, speaking halo indicators, and smart audio ducking (automatically ducks media volume to 70% while members are speaking).
- **Party & Host Modes**: Toggle between Host-only playback controls and collaborative Party DJ queueing.

### 🏝️ Origin Island Dynamic Capsule Player
- **Interactive Floating Capsule**: Inspired by OriginOS and Dynamic Island, sitting gracefully at the top of the screen.
- **Live Status Feedback**: Displays spinning album vinyl discs, scrolling track titles, and animated 3-bar audio visualizer waves.
- **Instant Controls**: Tap to expand or toggle playback directly from the capsule without leaving your current screen.

### 🔄 Device-to-Device LAN Sync
- **Local Pairing**: Pair your Android phone with OpenTube Desktop in seconds via QR code.
- **Protocol**: Built on the open `FLOW-SYNC/1` protocol over encrypted local WebSockets.
- **Zero Cloud Reliance**: Sync playlists, subscriptions, watch history, and favorites without intermediate servers.

### 🛡️ Privacy, Ad-Blocking & Quality of Life
- **No Google Account Required**: Full functionality without account login or OAuth tokens.
- **Zero Ads & Trackers**: No analytics SDKs, telemetry frameworks, or advertising IDs.
- **Integrated Community Tools**:
  - **SponsorBlock**: Automatically skip sponsored segments, intros, outros, and filler.
  - **DeArrow**: Replace clickbait thumbnails and titles with community-submitted clean alternatives.
  - **Return YouTube Dislike (RYD)**: View authentic dislike counts on every video.
- **Lossless Audio & Synced Lyrics**: Dedicated YouTube Music streaming pipeline with synchronized real-time lyrics scrolling.
- **Offline Media Downloads**: Download videos and audio in standard, VP9, or AV1 formats with resume support.

---

## 📱 OpenTube for Android (Mobile & TV)

Built strictly in accordance with **Material 3 Expressive** and Jetpack Compose for phones, tablets, and **Android TV** (compatible from Android 8.0 through **Android 17**).

- **ExoPlayer / Media3 Engine**: Dynamic resolution switching (360p up to 4K), background playback with screen off, and native Picture-in-Picture.
- **Android TV Support**: D-pad friendly browse, search, watch, and playback flows across TV screens.
- **Fluid Choreography (OpenAnimation)**: Liquid geometric launch dive and gesture-driven animations.
- **Equalizer & Sound Engine**: Multi-band equalizer with bass boost, virtualizer, and custom graphic curve presets.
- **11 Expressive Themes**: Light, Dark, OLED Black, Ocean Blue, Forest Green, Sunset Orange, Purple Nebula, Midnight Black, Rose Gold, Arctic Ice, and Crimson Red.
- **Local Media Browser**: Integrated player for videos and audio files already on your phone storage.

### Android Screenshots

<div align="center">
  <table>
    <tr>
      <td align="center"><b>Home Feed</b><br><img src="Assets/Home.jpeg" width="220"></td>
      <td align="center"><b>Video Player</b><br><img src="Assets/VideoPlayer.jpeg" width="220"></td>
      <td align="center"><b>Shorts Feed</b><br><img src="Assets/Shorts.jpeg" width="220"></td>
    </tr>
    <tr>
      <td align="center"><b>Music Hub</b><br><img src="Assets/Music.jpeg" width="220"></td>
      <td align="center"><b>Music Player</b><br><img src="Assets/MusicPlayer.jpeg" width="220"></td>
      <td align="center"><b>Synchronized Lyrics</b><br><img src="Assets/Lyrics.jpeg" width="220"></td>
    </tr>
    <tr>
      <td align="center"><b>Subscriptions</b><br><img src="Assets/Subscriptions.jpeg" width="220"></td>
      <td align="center"><b>Channel Details</b><br><img src="Assets/Channel.jpeg" width="220"></td>
      <td align="center"><b>Your Taste (FlowNeuro)</b><br><img src="Assets/YourTaste.jpeg" width="220"></td>
    </tr>
  </table>
</div>

---

## 💻 OpenTube Desktop (Windows, macOS, Linux)

Built with **Tauri 2**, a high-performance **Rust** backend, and a modern **React 19 + TypeScript** frontend.

- **Fast & Lightweight**: Minimal memory footprint compared to Electron-based alternatives.
- **Native OS Integration**: Discord Rich Presence, global media keys, system tray controls, and hardware-accelerated playback.
- **Unified Settings & Custom CSS**: Custom theming engine that automatically reloads CSS styles when files change.
- **Robust Linux Support**: Compatible with Wayland, X11, GStreamer, Flatpak, and AppImage.
- **Cross-Platform Release Packages**:
  - **Windows**: NSIS setup installer (`.exe`) for x64 and ARM64.
  - **macOS**: DMG packages for Apple Silicon and Intel x64.
  - **Linux**: AppImage, Debian package (`.deb`), RPM package (`.rpm`), and Flatpak.

---

## 🌍 OpenTube Web

The official web portal and documentation showcase.

- **Modern Web Stack**: React 18, Vite, TypeScript, Tailwind CSS, Framer Motion.
- **Features**: Live showcase of features, direct download matrix, release notes, FAQs, and DMCA/privacy transparency.
- **Self-Contained Data Feeds**: Built-in JSON data feeds (`downloads.json`, `stats.json`, `changelogs.json`, `contributors.json`).

---

## 📥 Downloads & Installation

### Android APK Releases

Releases are published on the [GitHub Releases](https://github.com/Masthan008/OpenTube/releases/latest) page.

| Architecture / Variant | GitHub Build (Self-Updating) | FOSS Build (No Updater) | Recommended For |
| :--- | :--- | :--- | :--- |
| **`arm64-v8a`** | `opentube-arm64-v8a.apk` | `opentube-foss-arm64-v8a.apk` | **Recommended:** Modern 64-bit phones, tablets & Android TV |
| **`armeabi-v7a`** | `opentube-armeabi-v7a.apk` | `opentube-foss-armeabi-v7a.apk` | Older 32-bit Android phones |
| **`x86_64`** | `opentube-x86_64.apk` | `opentube-foss-x86_64.apk` | 64-bit emulators, Chromebooks & x86_64 TV boxes |
| **`x86`** | `opentube-x86.apk` | `opentube-foss-x86.apk` | 32-bit x86 emulators & legacy tablets |
| **Universal** | `opentube.apk` | `opentube-foss.apk` | Any compatible Android / Android TV device |

> **Requirement:** Android 8.0 (API 26) through Android 17.

### Desktop Applications

Desktop binaries are published on [OpenTube Desktop Releases](https://github.com/Masthan008/OpenTube-Desktop/releases) (tagged releases and rolling `nightly` builds):

- **Windows 10/11**: `Flow_<version>_windows_x64-setup.exe` or `Flow_<version>_windows_arm64-setup.exe`
- **macOS (13+)**: `Flow_<version>_darwin_arm64.dmg` (Apple Silicon) or `Flow_<version>_darwin_x64.dmg` (Intel)
- **Linux**: `Flow_<version>_linux_amd64.AppImage`, `Flow_<version>_linux_amd64.deb`, `Flow_<version>_linux_x86_64.rpm`, plus `aarch64` builds

---

## 🛠️ Building From Source

### Prerequisites
- **Git** with LFS support.
- **Node.js** (v22+ recommended) & **pnpm** (v11+).
- **JDK 17** & **Android SDK** (for Android build).
- **Rust Toolchain** (for Desktop Tauri build).

### 1. Building OpenTube Android
```bash
# Clone the repository
git clone https://github.com/Masthan008/OpenTube.git
cd OpenTube

# Compile GitHub Debug APK
./gradlew assembleGithubDebug

# Compile GitHub Release APK
./gradlew assembleGithubRelease

# Compile FOSS Release APK
./gradlew assembleFossRelease
```

Output APKs will be located in `app/build/outputs/apk/`.

### 2. Building OpenTube Desktop
```bash
cd Flow-desktop

# Install frontend dependencies
pnpm install

# Build the frontend production bundle
pnpm build

# Run desktop in local dev mode (requires Rust)
pnpm tauri dev

# Package native release installer (requires Rust & OS build tools)
pnpm tauri build
```

The production frontend bundle is compiled to `Flow-desktop/dist/`.

### 3. Building OpenTube Web
```bash
cd flow-website

# Install dependencies
npm install

# Start local development server
npm run dev

# Build production website bundle
npm run build

# Preview production build locally
npm run preview
```

The static website output is compiled to `flow-website/dist/`.

---

## 📁 Repository Structure

```
OpenTube/
├── app/                      # Android Mobile Application (Kotlin, Jetpack Compose, Hilt, Room)
│   ├── src/main/java/        # Application source code
│   └── src/main/res/         # Android drawables, layouts, and strings
├── Flow-desktop/             # Desktop Application (Tauri 2, Rust backend, React 19 frontend)
│   ├── src/                  # React 19 TypeScript UI components & store
│   ├── src-tauri/            # Rust backend (SQLite, Innertube, LAN Sync)
│   └── package.json          # Desktop scripts and dependencies
├── flow-website/             # Project Website & Portal (React 18, Vite, Tailwind CSS)
│   ├── src/                  # Website pages (Hero, Features, Downloads, Changelog)
│   └── public/               # Public assets and release data feeds
├── Assets/                   # Screenshots and brand visual assets
└── README.md                 # Unified ecosystem documentation
```

---

## 🔒 Security & Privacy Philosophy

1. **Zero External Logging**: No telemetry packets, crash trackers, or account identifiers.
2. **Local Cryptographic Storage**: All device tokens, recovery words, and pairing secrets are stored in Android Keystore / OS Keyring.
3. **End-to-End Encrypted Relay**: Share Together payloads are encrypted with AES-256-GCM before broadcast across Nostr relays.
4. **Verifiable Builds**: Release APKs and desktop binaries are built directly from open source with published checksums.

For security concerns, please see [SECURITY.md](SECURITY.md) or submit a private advisory through [GitHub Security](https://github.com/Masthan008/OpenTube/security/advisories/new).

---

## 📄 License & Attribution

OpenTube is Free and Open Source Software licensed under the **GNU General Public License v3.0 (GPLv3)**.

```
Copyright (C) 2026 Masthan Valli (Masthan008)
Based on Flow by A-EDev (Copyright (C) 2025-2026)
```

> **For Developers:** Any project using OpenTube's source code, recommendation algorithms, or sync protocols must also be released as open source under the GPLv3 license. It may not be used in proprietary or closed-source applications.

### Acknowledgments & Upstream Giants
Special thanks to the amazing open-source projects that made OpenTube possible:
- **[NewPipe](https://github.com/TeamNewPipe/NewPipe)** & **[NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor)**: YouTube data extraction foundations.
- **[PipePipe](https://codeberg.org/NullPointerException/PipePipe)**: Reference implementations for SABR, BotGuard/PoToken attestation, and InnerTube streaming.
- **[MetroList](https://github.com/MetrolistGroup/Metrolist)**: Hybrid YouTube Music fetching and synchronized lyrics integration.
- **[LibreTube](https://github.com/LibreTube/LibreTube)**: SponsorBlock & DeArrow architectural concepts.
- **[ExoPlayer / Media3](https://github.com/androidx/media)**: The industry benchmark for Android audio/video playback.
- **[Tauri](https://tauri.app/)**: Next-generation lightweight framework for cross-platform desktop applications.

---

<div align="center">
  <sub>Crafted with ❤️ by <a href="https://github.com/Masthan008">Masthan Valli (@Masthan008)</a></sub>
</div>
