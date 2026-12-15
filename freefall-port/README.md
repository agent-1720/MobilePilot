# Freefall Android port

Reference: user-supplied Freefall source archive, upstream commit 7709dd5c5a5d68bbaaaa2611b922a22fd5af9868. Copyright (c) 2026 Freefall contributors; MIT license retained here and in the APK.

Native Java adaptation, not an exact port of the Python brain or Swift client.

| Upstream component | Android implementation |
| --- | --- |
| brain/loop.py, brain/prompt.py | FreefallPlanner.java: bounded goal loop, command-line output, feedback, recovery |
| instant.py | FreefallPlanner.instant: exact app launch, scroll, swipe, back/home; no planner inference |
| decide/ | FreefallPlanner.verify: separate structured YES/NO completion request; local safety checks |
| capture/gate.py | UniversalActions.reuseImage: change threshold and 2 s heartbeat for local image cache |
| commands.py | Android command subset in FreefallPlanner.apply |
| Swift executor and AX | UniversalActions: selected app accessibility nodes, taps, text and gestures |
| live/ | Existing experimental UniversalLiveService mode (not a direct port) |

Default uses Gemini transcription, Gemini 3.8 Flash planner and 3.5 Flash-Lite completion judge, one command per observation. API access depends on the supplied Gemini key. SSE streaming parser accepts the first completed command, not a multi-command speculative pipeline. Screenshots are requested only during active planner tasks. Scope and protected-screen checks apply; uncertain taps and non-search text require user review. No new permissions and no backend needed for prototype. The user must explicitly approve data transfer and keep the visible stop control available.

Not implemented: upstream Python runtime, macOS background input, desktop key chords, all model adapters, actual native live mode parity, MCP, full telemetry or draw/guide functions. No weights trained. Compile and real device tests required.

Test sequence: launch authorized app; navigate Reels; search a public test account; multi-step task; stop scrolling; ask for visible calendar information if Calendar is authorized; verify stale screen and protected action rejection. No sensitive personal data in test screenshots.
