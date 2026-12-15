#!/usr/bin/env bash
set -Eeuo pipefail
: "${ALPHA_TEST_FILTERS:?missing test filters}"
: "${ALPHA_TEST_EXPECTED:?missing test expectations}"
# One fresh emulator per independent scope; no retry of assertions or skipped tests.
# Use the standard viewport (as in the passing Android PR job) instead of forcing 1080x2400.
adb wait-for-device
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell settings put system screen_off_timeout 1800000
adb shell getprop sys.boot_completed | grep -qx 1
adb shell wm size
adb shell wm density
free -m
df -h "$PWD"
set +e
gradle -p android --no-daemon --max-workers=2 --stacktrace :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=$ALPHA_TEST_FILTERS"
status=$?
set -e
if (( status != 0 )); then
  echo "::error::Native Alpha scope failed; inspect the exact XML/test and emulator state."
  adb devices -l || true
  free -m || true
  df -h "$PWD" || true
  # No screen dump, credentials or full application log: only host OOM/crash evidence.
  sudo dmesg | grep -Ei 'out of memory|oom-kill|killed process|segfault' | tail -n 30 || true
fi
exit "$status"
