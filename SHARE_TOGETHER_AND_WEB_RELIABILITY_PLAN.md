# Share Together and Web Client Reliability Plan

## Status

Analysis was reviewed and the first implementation pass is complete. The plan covers the Android Share Together feature and the browser client in `flow-website/`.

## Scope and interpretation

- Android Share Together: room hosting/joining, Host DJ and Party control modes, voice calling, and deafen behavior.
- Browser client: the React application in `flow-website/`, whose `/app`, `/web`, and `/player` routes render `src/pages/WebApp.tsx`.
- The root `website/` directory is a separate static landing page, not the browser player/client.
- “Defan mode” is interpreted as **deafen** based on the surrounding voice-calling context. If this means the app’s “Automatic” interface mode, that should be added as a separate issue after review.
- The user reports failures, but no exact reproduction steps, device/build details, or logs were supplied. Source findings below are not a substitute for reproducing the failures on devices.

## Findings from source review

### Android

1. **Host success is optimistic.** `ShareTogetherManager.createRoom()` marks the session as hosted and returns a room code immediately after starting the relay pool. It does not wait for a relay connection or successful room-state publication. The UI can therefore present an apparently created room while it is not reachable.
2. **Join relies on a fragile relay handshake.** `joinRoom()` retries a Join frame for up to 15 seconds and recognizes a host through membership in RoomState/MemberJoined. Several decrypt/decode/handler exceptions are silently swallowed, making a failed handshake hard to diagnose. This is a likely host/join reliability area, not a confirmed root cause without a two-device reproduction.
3. **LAN host code may not be on the active path.** `ShareTogetherNetwork.startHosting()` and `joinHost()` exist, but no first-party production call sites were found in the Android source search. The manager’s active room path describes itself as using global Nostr relays. Verify whether the expected “host mode” means LAN hosting or hosting a global relay room before changing transport behavior.
4. **Party and Host DJ are not fully enforced at the receiving boundary.** UI and `broadcastMediaState()` restrict participant control in Host DJ mode, while the host handler accepts `SyncMedia` only in Party mode. However, participant handling accepts host `SyncMedia` regardless of mode, and `UpdateControlMode` is applied by participants without an explicit host-identity check. Mode transitions and role authorization need end-to-end validation and consistent enforcement.
5. **Voice capture has no visible permission flow in Share Together.** The app declares `RECORD_AUDIO`, but the Share Together mic action calls `toggleMicMute()` directly; that invokes `VoiceRecorder.start()` without a Share Together permission request or a user-facing start failure. Device permission denial can therefore look like a broken mic.
6. **Voice playback depends on codec configuration arriving with the first chunk.** `VoicePlayer.playChunk()` creates a playback job from the first received chunk and exits if that chunk has no codec config. The relay path is asynchronous and the transport does not reorder chunks, so config/ordering and packet loss need investigation. This is a concrete fragility to address only after confirming the wire behavior.
7. **Deafen is local receive suppression.** Toggling deafen stops current playback and drops incoming voice chunks while active. Validate that it also restores playback correctly after toggling back, that mute and deafen remain independent, and that room exit/error paths release recording/playback resources and restore music volume.
8. **Automated coverage is narrow.** Existing Share Together voice tests cover frame packing and speech-gate/serialization helpers. The reviewed test set does not demonstrate relay handshakes, multi-member role/mode behavior, Android permission paths, or real audio capture and playback.

### Browser client

1. **The browser Share Together UI is a mock, not a connected room client.** In `flow-website/src/pages/WebApp.tsx`, joining and creating only update React state; leaving clears the local state. There is no Share Together relay/WebSocket transport integration in the reviewed client code.
2. **Room data is fabricated/local.** The page starts with a hardcoded room code and sample chat messages, shows a fixed three-member roster, appends chat locally, and reactions only animate locally. These controls cannot synchronize with Android or another browser.
3. **Advertised capability exceeds implementation.** `flow-website/src/components/sections/Features.tsx` advertises Host DJ/Party modes and voice status, but the reviewed WebApp has no room mode controls, mic/deafen controls, or voice transport.
4. **There is no test script in the web package manifest.** The package defines `build` and `lint`, but no automated test command. The live deployed web client was not validated; this is a local source review only.
5. **Web parity is broader than Share Together.** The user reports general bugs and missing features, but an expected feature list and browser/device reproduction details were not provided. A mobile-to-web inventory is needed before committing to broad parity work.

## Working hypotheses to verify

- Host creation may look successful before relay reachability is established, leaving participants unable to discover the host.
- LAN-host expectations may conflict with the Android implementation currently taking the global Nostr path.
- Mode failures may result from inconsistent authorization/state handling between host and participant frame handlers, especially during a live mode switch.
- Voice failures may combine missing runtime permission handling with codec-config/chunk ordering, dropped relay events, audio focus/routing, or capture lifecycle problems.
- Deafen may appear unreliable when already-buffered audio continues or when the voice playback job is stopped while chunks are still arriving.
- Browser Share Together cannot interoperate because it is currently a local mock; broader web defects require a separate inventory and reproduction pass.

These are hypotheses, not confirmed root causes.

## Proposed implementation plan

### Phase 0 — Reproduce and establish expected behavior

- Confirm Android app version/commit, device and Android version, whether host and guests are on the same LAN or different networks, and exact create/join steps.
- Capture whether the failure affects room creation, joining, participant discovery, media control, voice send, voice receive, or deafen recovery. Record timestamps and relevant logs from both host and guest.
- Confirm expected transport: global relay rooms, LAN rooms, or both. Confirm whether “default mode” means Party, Host DJ, or another preference; current source defaults a new room to Party.
- For web, establish expected production URL/build and reproduce in at least one desktop and one mobile browser. Compare behavior with Android and document the expected minimum web feature set.

### Phase 1 — Android room lifecycle and host/participant correctness

- Define room states explicitly: idle, creating/hosting, joining, connected, reconnecting, failed, and leaving. Do not present success before the agreed readiness condition; surface actionable connection failures and allow retry.
- Verify relay connection/readiness and publish/ack behavior against the actual Nostr client and protocol. Determine whether the unused LAN transport is intentional before wiring, removing, or changing it.
- Make host identity and frame authorization explicit for room state, control-mode changes, media sync, membership, and kick/leave events. Reject invalid/stale state and keep host and participant UI state consistent.
- Specify Party versus Host DJ semantics and enforce them consistently on both send and receive paths. Define how switching mode affects a currently playing track and queued commands.
- Add focused tests for the state/authorization policy and deterministic handshake behavior, then run two-device tests for room creation, join, reconnect, timeout, invalid code, host exit, and mode switching.

### Phase 2 — Android voice and deafen reliability

- Add a clear runtime microphone permission flow at the Share Together mic action, including denied/permanently-denied and recorder-start failure states. Keep mic muted unless capture actually starts.
- Trace the full voice protocol on two devices: codec config delivery, chunk sequence, clip boundaries, relay loss/reordering/duplication, receive buffering, and end-of-clip handling. Decide a bounded recovery policy for missing config or incomplete clips.
- Validate capture/playback lifecycle across mute/unmute, deafen/undeafen, room leave/rejoin, permission revocation, incoming calls/audio focus changes, Bluetooth and wired routes, app backgrounding, and network interruption.
- Ensure teardown cancels workers/codecs/audio tracks and restores the music player’s prior volume/focus state on normal and failure paths.
- Add unit coverage for packet/config ordering and lifecycle policies; run physical-device voice tests with host and multiple participants. Avoid claiming voice quality or performance improvements without measurements.

### Phase 3 — Browser client functional baseline

- Decide whether the browser client should join the same rooms/protocol as Android. Document protocol compatibility, identity/nickname rules, room-code validation, encryption requirements, relay configuration, and reconnect behavior before implementation.
- Replace fake create/join/roster/chat/reaction behavior with real transport-backed state, connection/empty/error states, actual membership, and cleanup on leave/reload. Do not show sample participants or messages as live room data.
- Implement only the reviewed browser capabilities: room lifecycle and media sync first, then chat/reactions, then Host DJ/Party controls and voice if the chosen browser transport and permission model support them. Keep unsupported features visibly unavailable rather than implying they work.
- Add web tests around protocol/state behavior and user flows; add a test script to the package if an agreed framework is selected. Validate `npm run lint` and `npm run build`, then test supported desktop/mobile browsers and Android-to-browser interoperability.

### Phase 4 — Broader web quality and feature-gap audit

- Build a mobile-to-web matrix for playback, search, library, queue, lyrics, settings, downloads/offline, room sync, chat, voice, and other user-confirmed priorities. Mark each as present, partial, missing, or broken with source evidence and reproduction steps.
- Prioritize defects by user impact and severity, then agree which missing features are in scope. Do not assume complete mobile feature parity without product review.
- Review responsive layouts, keyboard/accessibility behavior, browser media permissions/autoplay restrictions, persistence, error reporting, and cross-browser support as separate test dimensions.

## Acceptance criteria

- A host sees “hosting” only when the agreed relay/transport readiness condition has been met; a failed start is visible and recoverable.
- A valid guest can join and see the real host and members; invalid, unreachable, interrupted, and departed-host cases resolve to explicit states.
- Host DJ and Party permissions match the agreed rules on both sides of every media-control message, including live mode transitions.
- Mic permission, capture start/stop, remote voice playback, mute, and deafen work independently and recover after network/audio interruptions; teardown leaves no active capture/playback and restores player volume.
- Browser room actions and displayed room data reflect a real connected session and interoperate with Android for every feature declared supported.
- The reviewed mobile-to-web matrix distinguishes working, partial, missing, and broken features, with explicit priorities and test evidence.

## Validation and risk notes

- This work touches player synchronization and audio playback, which are high-risk paths. Preserve the existing Media3 player/session ownership and validate playback continuity, background playback, route changes, and recovery on devices.
- Required validation should include Android unit tests and flavor-prefixed compile/build tasks, plus multi-device end-to-end checks. The web package currently provides lint/build scripts but no test script.
- Source review does not establish relay behavior, deployed web behavior, device permission state, or audio hardware behavior. Those must be reproduced before fixes are selected.

## Review decisions requested

1. Confirm “defan mode” means deafen, and confirm whether the room’s intended default control mode is Party or Host DJ.
2. Confirm whether Android room hosting should use global relays, LAN, or both.
3. Confirm the expected browser feature priorities and whether web voice calling is required in the first delivery.

Implementation began after the user reviewed the plan. The remaining validation gaps are recorded below.

## First implementation pass

- Android host readiness now waits for a relay `OK` acceptance of the initial room state. Failed joins clear the provisional session; the UI reports the failure.
- Room media and mode frames include member identity and are checked against room membership, host identity, and the selected mode.
- The Share Together mic action requests `RECORD_AUDIO`, reports capture startup failures, and leaves the mic muted unless capture starts. Voice packets carry codec configuration on each chunk and are buffered by sequence; room teardown resets mic/deafen and restores the volume captured before voice ducking.
- The browser room now uses the same room-code derivation, AES-GCM payload format, Nostr kind/tag, and frame shapes as Android for room creation/join, membership, chat, reactions, modes, and media sync. The former sample room, roster, and chat state was removed. Browser voice remains visibly unavailable because this client does not yet have a compatible capture/playback path.
- Android GitHub/FOSS flavor compilation and browser lint/production build passed. No Android device, browser-to-device, or live relay interoperability run has been performed. The repository-wide `ktlintCheck` did not finish within the available run window and was stopped; formatting still needs a targeted follow-up.
