# MobilePilot • Behavior comparison and verification

## What the public information establishes

OpenAI describes [Skydive's architecture](https://openai.com/index/meet-skydive/) as a model receiving streaming microphone and desktop video during action execution, paired with input controls and safety checks. The [user guide](https://help.openai.com/en/articles/20001745-using-skydive-on-your-mac) describes typed and spoken instructions, guidance, annotations, interruptions, preferences and action speed. Those sources do not provide private weights, training data, inference software or a complete app-by-app training inventory.

An agent can operate an unfamiliar screen through a combination of general UI knowledge, current evidence and feedback from previous actions. If the requested calendar view is hidden, an agent can open the app and navigate to that view before answering. An unknown appointment still requires evidence. This build does not infer private off-screen content.

## Android implementation

| Capability | Implementation | Boundary |
| --- | --- | --- |
| Continuous multimodal input | UniversalLiveService sends 16 kHz mono microphone audio in chunks and UniversalActions takes selected-window images on a worker. | Gemini Live receives at most one video frame per second. Accessibility nodes supplement images. This cannot reproduce the desktop inference pipeline or speed. |
| Steering | LiveSession assembles transcripts and invalidates outstanding work when new input arrives. TurnGate gives each request one executor. | Early app launch requires a recognized, unique selected app followed by “and” or “then”. Other actions wait for a settled command. |
| Live reasoning | Gemini 3.8 Live gets app listing, screen inspection and action tools. Calls use blocking responses. A locally recognized command wins over queued requests. | The Live model must be available to the API key. A quiet turn can fall back to the planner. After an action it resumes only when the selected UI has changed. |
| Goal planning | FreefallPlanner uses Gemini 3.8 Flash to select a step and Gemini 3.5 Flash Lite to check proposed completions against current evidence. Typed input uses this route after local checks. With Qwen selected, Qwen3-VL 8B handles both planning and final checks via OpenRouter. | Model answers can be wrong. The planner has finite time, turn and repeat limits. Its context is session-scoped. |
| Voice compatibility | On-demand mode keeps Gemini 3.5 Transcribe Live, then uses the same local actions and planner. | This mode does not continuously stream screen frames between tasks. |
| Interaction | UniversalActions exposes app launch, node click, coordinate tap, long press, scrolling, swipe, text entry, navigation, screen inspection, highlighting and status. | Selected apps only. Changed, ambiguous and restricted controls can stop a task. There is no per-action approval dialog. |
| Label sequences | ScreenFlow and LocalNavigator walk a sequence using current labels, resource identifiers and a screen fingerprint. The phone rechecks the package, window, target and state before acting. | A changed UI alone cannot prove the whole user goal succeeded. |
| Direct interactions | DirectControls uses labels, view IDs, location, state and grid geometry. An uncertain heart is never clicked by the direct like path. | These shortcuts are tuned for English Instagram screens and need real-world validation. |
| Guidance and feedback | Temporary rings, arrows, a note, an expandable result, a movable control bar and three delay choices. | No arbitrary freehand drawings, eye tracking, speech playback or persistent notes. Speed changes local delays. |
| Interruptions | Voice, Stop, new commands and selected accessibility click or edit events can cancel outstanding work. | No low-level input interception. Actions already sent may finish. Automatic takeover uses event timing and is best effort. |

Implementation references include [Android window screenshots](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#takeScreenshotOfWindow(int,java.util.concurrent.Executor,android.accessibilityservice.AccessibilityService.TakeScreenshotCallback)), [Gemini Live video](https://ai.google.dev/gemini-api/docs/live-api/capabilities#send-video) and [function calling](https://ai.google.dev/gemini-api/docs/live-api/tools).

## Phone acceptance checks

Use a non-sensitive test profile with a known grid, a test reel you intended to like, and an empty test calendar. Keep the selected scope narrow.

1. Run a profile request in Type mode first. Check the bottom profile tab, first grid row and resulting post. Repeat by voice. The displayed transcript helps isolate recognition issues.
2. Put a reel before a photo in the test grid. Compare “first post” with “first photo”. Try a profile with a tall header. Stop during loading and verify no delayed photo opens.
3. Use “Like this reel” on the test reel and check its heart. Repeat the command. The heart should stay selected. On the comments sheet or with multiple possible targets the shortcut should stop.
4. Mark a control and say “Tap here”. Mark it again and change apps or move the list. No stale target should be tapped.
5. Ask about visible dates and a different month. Compare the answer with the date header. Test a follow-up correction during navigation and check that an ambiguous date cannot trigger an unrelated action.
6. Mute, type a request and resume voice. Tap Stop during a scroll. End with × and verify the overlay and microphone indicator disappear.
7. Repeat with on-demand Flash and, if configured, Qwen. Record the phone model, Android version, Instagram version, mode, exact command, displayed transcript, result and first unexpected step. Remove account details and keys before sharing diagnostics.
