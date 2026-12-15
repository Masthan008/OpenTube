# OpenTube v3.4.0

**Release date:** 2026-12-16
**Status:** Stable
**Developer:** Masthan Valli ([@Masthan008](https://github.com/Masthan008))

Welcome to **OpenTube v3.4.0 (Doomsday Limited Edition)**!
This update introduces the temporary **Dec 18 Doomsday Event** theme, custom Doctor Doom × OpenTube branding, and a mobile-aspect-ratio opening launch animation — engineered to preserve all existing palettes (including classic **OpenTube Default Blue**) and automatically revert back to Blue on **December 24, 2026**.

## What's New in OpenTube v3.4.0

- **Temporary Doomsday Theme (Dec 14 – Dec 23, Auto-Reverts Dec 24)**:
  - New Material 3 **Doomsday** palette featuring obsidian dark surfaces (`#070B08`), armored gunmetal neutrals, titanium typography, and luminous Doom emerald (`#2E9E3B` / `#1D761C`), complete with Light, Dark, and true-black AMOLED styles.
  - Set as the temporary default during the Dec 18 launch window while keeping **OpenTube Default (Blue)** and all 26 existing palettes selectable in **Settings > Appearance > Theme** — default styling automatically returns to Blue starting December 24, 2026.
- **Doomsday Mobile Launch Animation & Branding**:
  - New full-screen 9:16 mobile-cropped Doomsday opening launch video (`res/raw/doomsday_opening.mp4`) encoded in baseline H.264 with zero B-frames for smooth forward-only hardware playback across Android 8–17.
  - Synchronized cold-start splash handoff (`onRenderedFirstFrame`), deferred heavy UI mount until Frame 1 renders, pause-aware playback watchdog, and a centered **Skip** pill button at the bottom of the screen.
  - Custom Doomsday app launcher icon, cold-start splash emblem, and automatic Header logo mark while the event is active.
- **Compatibility & Testing**:
  - Built upon all **v3.3.0** improvements (QuackJS stream decoding, SABR PO tokens, Share Together, Origin Island, Live DVR, and Material 3 expressive motion).
