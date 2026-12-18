# MobilePilot 3.0 • Android voice and screen control

This research build uses Android accessibility and the Gemini API to operate apps you select. The live agent needs **Android 14 or later**, a Gemini API key with model access, and an Internet connection. Use a test account and non-sensitive screens while evaluating it.

## Install and start

1. Open [Android builds](https://github.com/agent-1720/MobilePilot/actions/workflows/build.yml?query=branch%3Amobilepilot-live-android) while signed into GitHub. Choose the latest successful run on the mobilepilot-live-android branch. Download MobilePilot-APK from Artifacts. Extract the ZIP and install app-debug.apk. A debug APK from a different build machine may have a different signing key.
2. Open MobilePilot and enter your Gemini API key. Never put API keys in source code, issues or screenshots. Choose **Enable device control** and enable MobilePilot only if you trust the build. Use Android's supported permission flow.
3. Choose the apps you want the agent to observe and control. For the examples below, select Instagram and Calendar. Leave **Live screen** on for the combined audio and window stream. Turn it off for the previous speech recognizer and on-demand screen analysis.
4. Pick a speed, optionally add a preference such as “Use short answers”, then tap **Start agent**. Review sharing and microphone access. Wait for the listening indicator.
5. Speak naturally or tap **Type** in the floating bar. Tap the status to expand or collapse an answer. Hold it to move the bar to the opposite edge.

## Commands to try

| Say or type | Expected behavior |
| --- | --- |
| Open Instagram and go to my account | Launch the selected Instagram app and locate your profile using the bottom tab and profile controls. |
| Open the first photo | Find your own profile grid and open the first identifiable photo or carousel, skipping an identified video. “First post” includes video. The local path handles ordinals through sixth. |
| Go to my account and open my first photo | Wait for the profile to load, check the grid in row order and inspect the result. |
| Like this reel • Go to likes | In an identifiable Instagram reel player, press the single available Like control once. “Go to likes” is a custom shortcut for this action. Selected or already liked controls are left alone. |
| Show likes | Look for the list of people who liked a post. |
| Point to comments • Circle search • Draw an arrow to search | Mark the identified control for up to 20 seconds. A tap requires a separate instruction. |
| Tap here | Use the marked control or accessibility focus. The app checks the current window and target again. It cannot tell where you are looking. |
| Show a note Check the dates | Display a temporary note on the bar. Tap the note or say “Clear note” to remove it. |
| Open Calendar and explain this month’s dates | Open the selected calendar. The model can inspect visible labels, navigate for more evidence and return a text answer. It has no calendar database access. |
| Scroll until I say stop • Stop | Start repeated scrolling, then cancel. Scroll also stops if the selected app changes. |
| Close this app | Return to Android Home. The previous app may continue running in the background. |

**Stop** cancels the task. **Mute** pauses microphone capture while live screen sharing continues. **×**, the notification Stop button, or “End session” ends the session. The time limit is nine minutes. A gesture already in progress may finish. An observed manual click or edit in the selected app can also interrupt work. Android events can arrive late or be absent, so use Stop for explicit cancellation.

## Data and limitations

- The app uses Google's API. While connected, Google can receive microphone audio, selected app screenshots, app names, UI labels, requests, preferences and results. The app keeps the key in memory for the session. API fees and Google's data terms apply. Live screen mode sends selected app frames even between requests. A muted microphone does not stop video.
- Avoid private chats, bank apps, passwords, codes, personal calendars and confidential content. Restrictions and screen detection are imperfect. Uncertain coordinate taps, long presses and non-search typing have a time-limited review. The app blocks some actions outright. Confirming an action sends it to the real app. An explicit, identified like is immediate.
- Instagram versions, account layouts, language, hidden accessibility labels and slow networks affect results. A missing or ambiguous Like control stops the shortcut. Model navigation can require review. This is a test build with no promise of universal app support, exact desktop speed or error-free results.
- The on-device Instagram Trainer remains separate. Recording examples does not train the live model automatically.

## Development

Use Java 17, Android SDK 35, build tools 35.0.0 and Gradle 8.9. Run the deterministic checks from the project root with the following commands.

~~~sh
sh tests/check.sh
gradle --no-daemon :app:assembleDebug
~~~

The JVM checks simulate accessibility nodes, a scheduler and a model connection. They make no real account changes. GitHub Actions assembles a debug APK. See the [behavior comparison and device checks](ANDROID-CONTROL.md) for what still needs verification on a phone.
