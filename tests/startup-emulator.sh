#!/bin/bash
# Disposable, empty GitHub-hosted Android virtual device only.
set -euo pipefail
test "${GITHUB_ACTIONS:-}" = true
test "${RUNNER_ENVIRONMENT:-}" = github-hosted
sdk="${ANDROID_HOME:-/usr/local/lib/android/sdk}"
export PATH="$sdk/platform-tools:$sdk/emulator:$sdk/cmdline-tools/latest/bin:$PATH"
image="system-images;android-36;google_apis;x86_64"
if ! test -w /dev/kvm; then sudo setfacl -m "u:$(whoami):rw" /dev/kvm; fi
sdkmanager --sdk_root="$sdk" "platforms;android-35" "build-tools;35.0.0" 'emulator' "$image" > /tmp/pilot-sdk.log
echo no | avdmanager create avd -n pilot -k "$image" --force
export ANDROID_SERIAL=emulator-5554
adb start-server
emulator -avd pilot -port 5554 -no-snapshot -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -no-metrics > /tmp/pilot-emu.log 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT
gradle --no-daemon -PemulatorSmoke :app:assembleDebug :app:assembleDebugAndroidTest
for attempt in {1..75}; do
  if ! kill -0 "$pid" 2>/dev/null; then tail -45 /tmp/pilot-emu.log; exit 1; fi
  if adb shell getprop sys.boot_completed 2>/dev/null | grep -q 1; then break; fi
  sleep 2
done
adb shell getprop sys.boot_completed | grep -q 1 || { tail -45 /tmp/pilot-emu.log; exit 1; }
test "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb install -g app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb logcat -c
# The emulator starts empty. Enable the service only here, never on a user device.
adb shell settings put secure enabled_accessibility_services com.mobilepilot.agent/.PilotService
adb shell settings put secure accessibility_enabled 1
sleep 2
timeout 120 adb shell am instrument -w com.mobilepilot.agent.test/com.mobilepilot.agent.StartupSmoke | tee /tmp/pilot-run.log || true
adb logcat -d -s PilotTest:I AndroidRuntime:E DEBUG:E libc:F rtc:E | tail -125
grep -q 'pilot_startup_passed' /tmp/pilot-run.log
