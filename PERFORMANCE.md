# MobilePilot 3.2 performance notes

## Static inspection of version 3.1

The baseline branch was `5870723dcd7a62868635b9827a4e15215b7efd93`. A real Android device was unavailable during this work, so this is a source-level bottleneck analysis. No claims of measured Snapdragon latency are made.

| Area | Version 3.1 | Version 3.2 |
| --- | --- | --- |
| Capture | 1,030 ms periodic loop plus explicit refresh | Accessibility-event driven, 55 ms coalescing, 300 ms minimum interval, 1,050 ms heartbeat |
| Resize | Full-size CPU copy before scaling | HardwareRenderer draws into a reduced buffer, CPU fallback on failure |
| Local navigation | Repeated tree polling with fixed delays | Wake on relevant events after a 70 ms floor or timer fallback; still verifies current tree |
| Audio | 3,200 bytes at 16 kHz mono PCM16 (100 ms) | 1,600 bytes (50 ms) and Android audio thread priority |
| Thermal | Fixed capture pace | Battery saver/severe thermal status disables GPU resize and limits capture to 1.8 s intervals |
| Network | Remote multimodal models | Same providers; no claim remote inference is accelerated |

For an illustrative 1440×3216 screen reduced to width 768, the full-size ARGB readback is 18.5 MB, while the reduced buffer is approximately 5.3 MB (about 72% fewer pixels). This is a calculated comparison, not a measured memory footprint or latency improvement. GPU rendering may itself have overhead.

## Automated verification

Run `sh tests/check.sh`. The baseline 104 simulated flow/protocol checks remain, plus 11 timing-policy and metric checks. In a simulated ten-second animation with events every 100 ms, the policy produced 34 capture starts. This is a discrete event simulation, not an FPS measurement. GitHub Actions also runs the checks and compiles a debug APK.

## Phone benchmark

Use the same phone, model setting, selected apps, temperature, brightness, Wi-Fi and commands. Run at least five repetitions of a known safe flow (such as Clock → Timer) with GPU resizing enabled and disabled. Restart the session between settings. Test both typed and spoken input. Inspect Stats and the elapsed task result. Report GPU versus CPU frame counts, average UI snapshot / capture / resize+encode / click dispatch, and task latency (median across repetitions). Test with power saver enabled, Stop during a sequence, a change to an unselected app, and screen lock. No operations on sensitive screens should be attempted.

Supported acceleration here is screen image rendering and scaling via the Android hardware renderer. Model inference remains cloud-based, and there is no custom Qualcomm NPU inference. A hardware renderer success count reports the code path used; it is not a GPU utilization measurement. No actual Adreno acceleration, phone frame rate, NPU usage, or end-to-end speedup has been independently measured. On-device neural inference is separate future work requiring a compatible model and device benchmark.
