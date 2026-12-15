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
# Observe ADB before Gradle teardown; no account data or retry of assertions.
monitor_device() {
  local previous="initial" current
  while true; do
    current="$(timeout 4s adb get-state 2>/dev/null || true)"
    if [[ "$current" != "$previous" ]]; then
      printf 'ALPHA_ADB_STATE %s %s\n' "$(date -u +%FT%TZ)" "${current:-missing}"
      awk '/MemAvailable:|SwapFree:/{print}' /proc/meminfo
      previous="$current"
    fi
    sleep 2
  done
}
monitor_device &
monitor_pid=$!
trap 'kill "$monitor_pid" 2>/dev/null || true; wait "$monitor_pid" 2>/dev/null || true' EXIT
set +e
gradle -p android --no-daemon --max-workers=2 --stacktrace :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=$ALPHA_TEST_FILTERS"
status=$?
set -e
kill "$monitor_pid" 2>/dev/null || true
wait "$monitor_pid" 2>/dev/null || true
trap - EXIT
if (( status != 0 )); then
  echo "::error::Native Alpha scope failed; inspect the exact XML/test and emulator state."
  adb devices -l || true
  free -m || true
  df -h "$PWD" || true
  # No screen dump, credentials or full application log: only host OOM/crash evidence.
  sudo dmesg | grep -Ei 'out of memory|oom-kill|killed process|segfault' | tail -n 30 || true
fi
if (( status == 0 )) && [[ "$ALPHA_TEST_EXPECTED" == pendingDriveArchiveSurvivesStoreRecreationAndKeepsOwnersIsolated ]]; then
  # Keep the original Gradle XML untouched. Run two explicit additional tests
  # with the built APKs and a real package uninstall/reinstall in this scope only.
  apk=android/app/build/outputs/apk/debug/app-debug.apk
  test_apk=android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
  test -s "$apk" && test -s "$test_apk"
  adb install -r -t "$apk"
  adb install -r -t "$test_apk"
  lifecycle_test() {
    local method="$1" output
    output="$(adb shell am instrument -w -r -e class "cm.naxa.app.NaxaDriveLifecycleInstrumentationTest#$method" cm.naxa.app.test/androidx.test.runner.AndroidJUnitRunner)"
    printf '%s\n' "$output"
    grep -Fxq "INSTRUMENTATION_STATUS: test=$method" <<<"$output"
    grep -Eq '^OK \(1 test\)' <<<"$output"
    ! grep -Eq 'FAILURES|INSTRUMENTATION_FAILED|INSTRUMENTATION_STATUS_CODE: -[12]' <<<"$output"
  }
  lifecycle_test seedLocalStateForReinstall
  adb uninstall cm.naxa.app.test
  adb uninstall cm.naxa.app
  if adb shell pm path cm.naxa.app | grep -q '^package:'; then
    echo "::error::App still installed; reinstall proof refused."
    exit 1
  fi
  adb install -t "$apk"
  adb install -t "$test_apk"
  lifecycle_test freshInstallDoesNotRecoverLocalSessionOrQueue
  echo NAXA_DRIVE_REAL_EMULATOR_REINSTALL_AND_LOCAL_LOGOUT_PASS
fi
exit "$status"
