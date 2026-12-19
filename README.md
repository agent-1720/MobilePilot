# MobilePilot 5.0.1 · Android voice and screen control

**OpenAI · Advanced** uses a paired HTTPS server, Android Accessibility and a floating pointer. The app supports Android 14 or later on ARM64. No root, Termux, downloaded model or PC is required. Android speech with the cloud planner is available if you leave GPT-Live off. Native offline mode remains available separately.

## If Start agent closes the app

With **OpenAI · Advanced** selected, turn off **GPT-Live voice** and try **Start agent**. The pointer can still take typed requests, Android can provide on-device speech, and the cloud planner can use authorized task screens. To test Live separately, enable voice first and leave **Also share task images with GPT-Live** off. End the session with **×** after each test.

On an Android 16 emulator, WebRTC 137.7151.00 aborted during voice setup before the gateway request. With WebRTC 144.7559.14, the same test reached the gateway with and without optional task images. Version 5.0.1 runs WebRTC in a private Android process. It sets up both video codec factories for optional task images. If the native connection stops, the phone cancels unfinished speech and tries Android recognition. The pointer's **Stats** button shows the voice mode and the reason for a fallback. Pairing and Android actions stay in the main process.

**Updating from a debug APK** — Before uninstalling, make sure you can recover the original phone token and any saved recipient aliases. A fresh debug signature can require uninstalling the old test build, which erases its local pairing. After a fresh install, enter your existing HTTPS gateway and matching phone token and tap **Test connection**. If the token isn't available, create a fresh phone token, update only `MOBILEPILOT_TOKEN` on the same gateway and redeploy. Leave `OPENAI_API_KEY` unchanged. Re-enable device control and reselect the apps.

## Set up from your phone

1. Install the APK and open MobilePilot. If Android rejects the update because of a different debug signature, save any local aliases and other app data before uninstalling the older test build. Uninstalling clears its private data.
2. Select **OpenAI · Advanced** and tap **Create & copy token**. This phone token controls access to your gateway and can incur charges. Keep it private.
3. [Deploy your own MobilePilot gateway on Netlify](https://app.netlify.com/start/deploy?repository=https://github.com/agent-1720/MobilePilot&branch=mobilepilot-live-android). Sign in, choose a new project and give the clone its own name. Set **MOBILEPILOT_TOKEN** to the copied phone token and **OPENAI_API_KEY** to your private OpenAI project key in Netlify. Keep secrets in hosting environment variables. Keep them out of GitHub, the APK, URLs and chat. Check project billing and model access. If a template field does not appear, add both variables in project configuration and redeploy.
4. Alternatively, import the existing GitHub repository in a new Netlify project and choose the **mobilepilot-live-android** production branch. Leave the base directory at the root. The build, static directory and function paths are in netlify.toml. Restrict secrets to production functions where your hosting plan supports that. Review access to the repository and deployments.
5. Copy your new site's HTTPS origin into MobilePilot, with no path. Tap **Test connection**. A successful check saves the pairing encrypted with Android Keystore and shows which model IDs the project lists. It does not run inference. To change servers, first forget the local pairing and rotate the server token.
6. Tap **Enable device control** and enable MobilePilot in Android Accessibility. Choose only the apps needed for your task. Tap **Start agent**, review screen and microphone sharing and grant the permissions you want to use. The pointer opens **Type**, **Mute**, **Stats**, **Stop** and **×**. Hold the pointer to cancel the task. End the session with **×** or the foreground notification. Mute alone does not end Live billing.

## First test

Choose Blinkit. Try “Open Blinkit and search for dairymilk”. Then try “Search for milk and compare the prices” from the app. Tap the pointer for the last result or type the same request to isolate voice recognition. Test Gmail with a draft before using an explicit send. A spoken name needs a saved email address under **Set Gmail recipient name**. Use a test account for chat testing. The selected third visible conversation can change when new messages arrive.

## How it works

- Direct actions and recognized communication workflows run through Android. A cloud planning turn can include the command, preferences, recent task context, authorized app names, selected app UI labels and a window image. These go through your server to OpenAI. Screens and transcripts can contain private information. The function does not log request bodies. The Responses request sets store to false. Provider and hosting data policies still apply.
- GPT-6.1 Terra proposes the next step. GPT-6.3 Astra can take over for complex or stalled steps. The phone rechecks the target and handles one step at a time. The planner can navigate menus or swipe to reveal controls. Unavailable or ambiguous controls, missing model access and inaccessible screens can stop a task. The Android controls remain responsible for authorizing text and sends. A dispatched Send is not proof of delivery.
- Optional GPT-Live 1.2 receives microphone audio over WebRTC and can also receive reduced task images if you enable the separate switch. The phone uses the user's transcript for actions. Live assistant responses cannot directly execute actions. A Live connection failure falls back to Android on-device speech or typed input. Turning off Live still allows cloud planning.
- **Stats** shows observed gateway round trips and request counts, including rate-limit responses. These are session measurements. They exclude other work such as speech recognition, Android animations and time between commands. No on-device performance target is guaranteed.

## Checks

Run `sh tests/check.sh` with JDK 21 and Node.js 22 or newer. The suite uses synthetic screens, speech fragments and mock provider results. The GitHub Actions workflow also assembles a debug APK. Test the phone, network, installed app versions and real OpenAI account separately. The gateway enforces per-instance budgets plus a Netlify IP limit. Use project usage controls and rotate compromised credentials.

The Android startup check runs on a disposable Android 16 emulator through the manual build workflow or a commit marked `[test startup]`. It tests Live off, audio only, and audio with task frames. A closed loopback port simulates a connection failure after SDP generation. An in-process test peer then provides a real WebRTC answer and sends synthetic session events. The check covers Mute, Type, fallback on remote closure, pointer availability and stopping between runs. It never uses real credentials or transmits test data to OpenAI. The x86_64 test build is separate from the ARM64 phone APK.

## Native offline mode

On Android 14 or newer, enable **Device control**, choose each app you want to operate, select **Native offline**, and start the session. The app requests microphone access. This build uses Android Accessibility. No root, remote inference server or model download is needed for the examples below. The target apps can still need internet access.

## Pointer

Drag the pointer to move it. Tap it for **Mute**, **Type**, **Stats**, **Stop**, and **×**. Hold the pointer to cancel a task. Stop cancels the current task, and × ends the nine-minute session. Android’s foreground notification can also end the session. Results appear briefly. Tap the pointer to reopen them. After dragging over one accessible control, say “tap here” within 20 seconds. A moved or ambiguous control may be rejected.

## Test the workflows

Use your own test accounts. Explicit send commands can dispatch immediately without confirmation. To test a draft, leave off “and send”. Stop cannot undo an action that has already been dispatched.

- **Gmail** — Choose **Set Gmail recipient name** to associate a spoken name with a full address on this phone. Alternatively supply the full email address. “Open Gmail and compose a new mail to Alex and the subject is welcome and the body is Hello Alex” opens a draft via a Gmail-specific mailto intent. Add “and send” to request sending. The exact address, subject, body and unique Send control must be accessible. If the address is hidden in a contact chip, other recipients appear, the body contains a signature, or verification fails, check the draft manually. No inferred domain or address book upload. The local alias can be removed with **Forget name**.
- **Instagram / WhatsApp** — “Open Instagram go to chats and send hi to 3rd chat” uses the third visible conversation title from the top, including pinned rows. Only recognized inbox title IDs are counted. A changing list, duplicate name, existing draft, different header or unavailable composer stops the task. Titles can differ from what you see. Use a named recipient where possible. “Send hi to Alex on WhatsApp” can use an already open verified chat or an exact visible title. A Send tap is not proof of delivery.
- **Search** — “Open Blinkit and search for dairymilk” uses the installed app label or package and the current screen. MobilePilot can tap two different search controls and verify text entry. “Open Blinkit and search for dairy milk and read the results” shows matching visible text in the overlay. “Search for coffee then open Coffee beans” requires a unique visible named match in the same app. No purchases.
- **Navigation** — “Scroll to Support then open Support” looks down one accessible list by up to four scroll actions. “Read screen” takes a single temporary, selected-window screenshot for on-device Latin-script OCR.
- **Speech** — Offline recognition can wait briefly for unfinished phrases. If a task fails, try the same words with **Type**. Check the result in the pointer menu to distinguish speech, target, and verification failures.

## Optional Gemma

Use the Android gemma3-1b-it-int4.task from https://huggingface.co/litert-community/Gemma3-1B-IT. Import only trusted weights. Import copies the file into private storage. Compatibility is checked on first use. Stats shows whether a file is present. For unfamiliar requests the model can suggest one step at a time (open a named selected app, navigate to a control, scroll a list, search for text from the request, or answer). It sees compact UI text. Each action is validated against the active app. A model response cannot directly send email or messages. Busy or stale results are discarded. The agent stops on repeated screens or after four model observations.

Heavy work is skipped on battery saver, moderate thermal status or low available RAM. An in-flight native inference may continue after cancellation until it returns. No phone speed or battery benchmarks are implied by the JVM checks. The checks include synthetic Gmail drafts and chat screens. Real Android apps can change labels and UI structure or withhold accessibility data. A debug build signed with a different certificate may not install over a previous version.

## Optional legacy Ollama mode

Only for users choosing this separate mode, install Termux from F-Droid and run the following commands.

```sh
pkg update
pkg install ollama
OLLAMA_HOST=127.0.0.1:11434 OLLAMA_CONTEXT_LENGTH=4096 OLLAMA_NUM_PARALLEL=1 ollama serve
```

In a second Termux session run `ollama pull qwen3-vl:2b` and verify with `ollama list`. Leave the server running. Only use your own trusted server as the loopback port is unauthenticated. Select Ollama in MobilePilot. Try asking what is on an authorized app screen. Stats counts planner calls. Test without network after the download. The phone may suspend Termux or lack RAM. No device benchmarks yet. No API key or cloud fallback. Local mode below remains available separately.

## Optional cloud modes

This research build uses Android accessibility and a selected cloud provider to operate apps you select. The live agent needs **Android 14 or later**, a Groq or Gemini key with model access, and an Internet connection. Use a test account and non-sensitive screens while evaluating it.

## Groq mode

Choose Groq · Whisper + Qwen 3.8 and use a gsk_ key from https://console.groq.com/keys. This mode makes no Gemini or OpenRouter requests. Speech detection runs on the phone. After about 600 ms of quiet, detected audio including possible background speech goes to Groq Whisper Large V3 Turbo. Clips over 20 seconds are discarded. Use Mute and Type for keyboard-only commands. Stop cancels the current task and pending audio. The microphone stays active until muted or the session ends.

Local commands run first. Groq Qwen 3.8 27B receives the selected task screenshot, compact control list, requests and preferences when planning or verification is required. The planner and voice have separate cooldowns. Stats shows separate request and HTTP 429 counts. There is no automatic transfer of audio or screenshots to a different provider. Avoid sensitive content and use a test account. Test with a typed search and then a spoken search. API response times, voice detection accuracy and device support need live validation.

## Install and start

1. Open [Android builds](https://github.com/agent-1720/MobilePilot/actions/workflows/build.yml?query=branch%3Amobilepilot-live-android) while signed into GitHub. Choose the latest successful run on the mobilepilot-live-android branch. Download MobilePilot-APK from Artifacts. Extract the ZIP and install app-debug.apk. A debug APK from a different build machine may have a different signing key.
2. Open MobilePilot and enter your Groq key for Groq mode or a Gemini key for Google modes. Never put API keys in source code, issues or screenshots. Choose **Enable device control** and enable MobilePilot only if you trust the build. Use Android's supported permission flow.
3. Choose the apps you want the agent to observe and control. For the examples below, select Instagram, Clock and Calendar. The optional Groq mode uses a single Groq Console key.
4. Pick a speed, optionally add a preference such as “Use short answers”, then tap **Start agent**. Review sharing and microphone access. Wait for the listening indicator.
5. Speak naturally or tap the pointer and choose **Type**.

## Search, typing and messaging (3.4)

Select the target app before starting. **Open Blinkit and search for dairymilk** and **Search for Dairy Milk on Blinkit** resolve the app by its installed display name. The local agent attempts launch, search-control navigation and verified typing before using any vision planner request. Search spelling comparisons tolerate space and capitalization changes, but the original spoken query is dispatched; messages still require exact text. If a custom search widget exposes no usable controls, visual reasoning may still be required. Try **Search for travel reels on Instagram**, **Type Hello there!** in a focused or unique text field, **Send Hello there! in this chat**, or **Send Hello there! to Raju on WhatsApp**. The local text engine preserves the supplied payload, tries Android accessibility text entry, verifies the field contents, and uses Android's accessibility input connection as a fallback only when the focused editor is empty. Search submission uses the editor's advertised Search action, never a generic Enter key. If the app has live results, entering the query may be sufficient.

Chat sends require recognized composers in Instagram and WhatsApp, with one matching Send control and the exact requested text. A named recipient also needs a matching conversation header. An existing different draft is preserved. One dispatch is allowed per task; delivery is not verified. No per-message confirmation is required, but an unsupported or ambiguous target stops. Select and use a test account first. Chat screens can be analyzed by the configured AI provider during explicit text tasks; avoid private conversations. Passwords, payment screens, attachments and other restricted actions remain blocked.

The 3.4 regression suite covers intent parsing and policy decisions; real keyboard/recipient matching and latency require Android device testing.

## API quota handling

Groq is optional. Local actions do not require a vision planner request, though voice still requires the selected transcription service. Remote planning requests are spaced at least 1.2 seconds apart. HTTP 429 pauses new planner requests for the provider-supplied numeric Retry-After duration or 60 seconds if unavailable; there is no automatic retry of a failed task. Stats shows session planner request and 429 counts. A provider daily quota, audio quota, or billing limit cannot be bypassed by this app.

## Performance and acceleration

GPU screen resizing is enabled by default. The app uses Android HardwareRenderer and RenderNode to sample the authorized window's hardware bitmap into a smaller ImageReader render target, then encodes the smaller image on its dedicated CPU worker. If the platform rejects a render, the session switches to CPU resizing. Disable the GPU checkbox to compare CPU mode. No root, privileged GPU access, model weights, Vulkan driver changes or Qualcomm NPU SDK are required. Model reasoning still uses the configured remote provider.

Accessibility events wake local navigation and trigger coalesced captures, while a periodic heartbeat covers UI changes without events. One capture can be in flight. In power saver or severe thermal throttling, GPU resizing is paused and capture starts are spaced at least 1.8 seconds apart. The normal minimum interval is 300 ms and live video upload remains capped at one frame per second. Audio chunks are 50 ms; audio, screenshot encoding and provider calls use separate execution paths. All taps still use fresh target checks.

Tap the pointer and choose **Stats** to see session averages for UI collection, screenshot callback time, resizing/encoding and click dispatch, as well as GPU/CPU frame counts and image bytes uploaded via the live socket. These are measured on the phone; they do not include network/model reasoning in click or image timings. They are not frame rate or whole-task latency. Results can vary by Android skin and temperature.

See [performance notes](PERFORMANCE.md) for the benchmark method and remaining device validation.

## How an unfamiliar app works

The phone looks for named controls in the current app. For a sequence like **Open Clock and go to Timer then tap Start**, each step uses the updated screen. A matching label needs no model round trip after speech recognition. If the target is hidden, the vision planner gets the goal, current image, live UI labels and previous steps. It can inspect menus or scroll, then choose its next step. A request can still fail when an app hides its interface.

| Screen model | Voice | Visual decisions |
|---|---|---|
| Gemini 3.8 Live + Flash | Gemini 3.8 Live | Live audio and selected-window frames. Flash handles typed requests and can resume an unfinished task after a verified screen change. |
| Gemini 3.8 Flash | Gemini 3.5 Transcribe Live | Screenshots and controls during tasks. Both Gemini modes use Gemini 3.5 Flash Lite to check proposed model completions. |
| Qwen3-VL 8B | Gemini 3.5 Transcribe Live | [Qwen3-VL-8B-Instruct](https://huggingface.co/Qwen/Qwen3-VL-8B-Instruct) receives task images and text through [OpenRouter](https://openrouter.ai/qwen/qwen3-vl-8b-instruct). Add a separate OpenRouter key. This is hosted inference. No weights ship in the APK. |

Fast mode uses a 185 ms wait for common actions. App loading, recognition and model calls add time. The result card reports the elapsed time for a completed task starting when the app accepted the command. It excludes the time spent speaking and waiting for transcription. Type a command to isolate recognition issues.

## Commands to try

| Say or type | Expected behavior |
| --- | --- |
| Open Clock and go to Timer | Find the named tab when exposed by the selected app. |
| Open Instagram and go to my account | Launch the selected Instagram app and locate your profile using the bottom tab and profile controls. |
| Open the first photo | Find your own profile grid and open the first identifiable photo or carousel, skipping an identified video. “First post” includes video. The local path handles ordinals through sixth. |
| Go to my account and open my first photo | Wait for the profile to load, check the grid in row order and inspect the result. |
| Like this reel • Go to likes | In an identifiable Instagram reel player, press the single available Like control once. “Go to likes” is a custom shortcut for this action. Selected or already liked controls are left alone. |
| Show likes | Look for the list of people who liked a post. |
| Point to comments • Circle search • Draw an arrow to search | Mark the identified control for up to 20 seconds. A tap requires a separate instruction. |
| Tap here | Use the marked control or accessibility focus. The app checks the current window and target again. It cannot tell where you are looking. |
| Show a note Check the dates | Display a temporary note in the pointer menu. Tap the note or say “Clear note” to remove it. |
| Open Calendar and explain this month’s dates | Open the selected calendar. The model can inspect visible labels, navigate for more evidence and return a text answer. It has no calendar database access. |
| Scroll until I say stop • Stop | Start repeated scrolling, then cancel. Scroll also stops if the selected app changes. |
| Close this app | Return to Android Home. The previous app may continue running in the background. |

**Stop** cancels the task. **Mute** pauses microphone capture while live screen sharing continues. **×**, the notification Stop button, or “End session” ends the session. The time limit is nine minutes. A gesture already in progress may finish. An observed manual click or edit in the selected app can also interrupt work. Android events can arrive late or be absent, so use Stop for explicit cancellation.

## Data and limitations

- Google receives microphone audio in Gemini and OpenRouter modes only. Gemini modes can also send selected window images, controls, authorized app names, preferences, tasks and previous outcomes to Google. In Qwen mode these task inputs go to OpenRouter and the serving provider. API keys are held in app memory during use. Provider billing and data policies apply.
- There is one session-start sharing notice. In-session actions run without confirmation. Ambiguous targets, sensitive screens and restricted actions can stop a task. The checks are imperfect. Avoid private, financial and authentication screens. A real Instagram Like can change your account.
- The optional recorder is separate. You can use the agent without recording demonstrations. The model cannot access private content behind inaccessible screens.
- This debug build needs real device testing. The mock tests do not measure provider performance, speech accuracy or behavior on any specific Android skin.

## Development

Use Java 17, Android SDK 35, build tools 35.0.0 and Gradle 8.9. Run the deterministic checks from the project root with the following commands.

~~~sh
sh tests/check.sh
gradle --no-daemon :app:assembleDebug
~~~

The JVM checks simulate accessibility nodes, a scheduler and a model connection. They make no real account changes. GitHub Actions assembles a debug APK. See the [behavior comparison and device checks](ANDROID-CONTROL.md) for what still needs verification on a phone.
