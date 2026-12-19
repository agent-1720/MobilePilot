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
export ANDROID_USER_HOME="$RUNNER_TEMP/android-user"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
mkdir -p "$ANDROID_AVD_HOME"
echo no | avdmanager create avd -n pilot -k "$image" --force --path "$ANDROID_AVD_HOME/pilot.avd"
test -f "$ANDROID_AVD_HOME/pilot.avd/config.ini"
if ! test -s "$ANDROID_AVD_HOME/pilot.ini"; then
  printf 'avd.ini.encoding=UTF-8\npath=%s\ntarget=android-36\n' "$ANDROID_AVD_HOME/pilot.avd" > "$ANDROID_AVD_HOME/pilot.ini"
fi
emulator -list-avds

export ANDROID_SERIAL=emulator-5554
adb start-server
emulator -avd pilot -port 5554 -no-snapshot -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect > /tmp/pilot-emu.log 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT
# In CI only, log which native setup call was reached. No SDP or user input.
for src in original/app/src/main/java/com/mobilepilot/agent/OpenAILive.java app/src/main/java/com/mobilepilot/agent/LivePeer.java; do
  if test -f "$src"; then
    sed -i -E '/^        [ ]*(factory=builder|pc=factory|pc.setAudio|mic=factory|source=factory|audio=factory|pc.addTrack|events=pc|pc.createOffer|device=JavaAudio)/i\            android.util.Log.i("PilotTest","native startup line " + new Throwable().getStackTrace()[0].getLineNumber());' "$src"
  fi
done
if test -d original/app; then
  gradle -p original --no-daemon -PemulatorSmoke :app:assembleDebug :app:assembleDebugAndroidTest
fi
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
smoke() {
  local base="$1"
  adb install -t -g "$base/app/build/outputs/apk/debug/app-debug.apk"
  adb install -t "$base/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
  adb logcat -c
  adb shell am instrument -w com.mobilepilot.agent.test/com.mobilepilot.agent.StartupSmoke > /tmp/pilot-run.log 2>&1 &
  local checkpid=$!
  # The emulator starts empty. Enable the service only here, after instrumentation starts.
  sleep 4
  adb shell settings put secure enabled_accessibility_services com.mobilepilot.agent/.PilotService
  adb shell settings put secure accessibility_enabled 1
  for attempt in {1..65}; do
    if ! kill -0 "$checkpid" 2>/dev/null; then break; fi
    sleep 2
  done
  cat /tmp/pilot-run.log
  adb logcat -d -s PilotTest:I AndroidRuntime:E DEBUG:E libc:F rtc:E | tail -135
  grep -q 'pilot_startup_passed' /tmp/pilot-run.log
}
if test -d original/app; then
  echo '=== Baseline 5.0 ==='
  smoke original || echo 'Baseline failed, proceeding to candidate'
  adb shell settings delete secure enabled_accessibility_services
  adb uninstall com.mobilepilot.agent.test
  adb uninstall com.mobilepilot.agent
  adb shell wm dismiss-keyguard
fi
echo '=== Candidate ==='
smoke .
