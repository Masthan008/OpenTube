# OpenTube v3.2.2

**Release date:** 2026-12-01
**Status:** Stable
**Developer:** Masthan Valli ([@Masthan008](https://github.com/Masthan008))

Welcome to **OpenTube v3.2.2**!
This release resolves UI keyboard coverage in Share Together room chat, updates the official website link, restores dynamic glassmorphism and specular gradient lighting across navigation and player components, provides complete bundled changelog release notes in the mobile app, and significantly enhances web streaming with responsive controls, Fullscreen API, and volume management.

## What's New in OpenTube v3.2.2

- **Mobile What's New & Changelog**:
  - Bundled release notes from v3.1.0 through v3.2.2 directly in the application (`Settings -> About -> What's New in OpenTube`).
- **Share Together Chat & Keyboard Usability**:
  - Completely fixed layout where the software keyboard was covering the chat message input field.
  - Dynamically resizes message history above the IME so the text input box is always visible and accessible when typing.
- **Official Website URL**:
  - Updated the official project web address in Settings and About to `https://open-tube-website.vercel.app/`.
- **Glass Effect Restored**:
  - Fixed translucent Liquid Glass and Frosted Glass rendering on floating navigation bar and floating player surfaces with multi-tier specular gradient reflections.
- **Web Client Enhancements**:
  - Disabled intrusive initial auto-play so the web app loads quietly until the user selects media.
  - Added true Fullscreen mode with keyboard shortcuts and fullscreen controls.
  - Fixed volume control buttons and responsive volume slider across desktop and mobile browsers.
  - Seamless persistent video container that transitions between Floating Mini Player, Theater, and Fullscreen.
