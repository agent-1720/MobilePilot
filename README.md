# MobilePilot v0.1

Personal Android AI device-control research prototype. Android 11+; optional target-window screenshots require Android 14+. No root.

## Build and install
1. Open [Actions](https://github.com/agent-1720/MobilePilot/actions).
2. Select Build Android APK, then Run workflow if no automatic run exists.
3. After a successful build, download MobilePilot-APK from the run's Artifacts section.
4. Extract app-debug.apk and install on your own Android phone. Only enable installation from trusted sources; disable it afterwards.
5. Open MobilePilot and explicitly enable its accessibility service. If Android restricts it, follow supported Android permission controls; do not bypass security protections.

## Test
Use a non-sensitive calculator app first. Enter an OpenAI API key with API billing enabled, select the target app and enter a task (e.g. Calculate 25 + 17). Consent to sending visible UI data to the API, optionally enable screenshots, and start the session. Tap Observe, review the proposed action, then Approve. Repeat until complete. Stop cancels the session. No key is embedded or saved by MobilePilot; API use is separately billed. Never enter secrets in the task or share your key in GitHub.

## Limits
This is supervised, single-target-app automation, not a continuously streaming autonomous assistant. Each action requires approval. The app blocks some sensitive screens and packages, but those checks are imperfect; do not use it for financial, authentication, private or sensitive data. Screen data is transmitted to OpenAI only when you request observation. APK and device compatibility must be tested; the debug build is not a production release. Review Google Play accessibility policies before distribution.
