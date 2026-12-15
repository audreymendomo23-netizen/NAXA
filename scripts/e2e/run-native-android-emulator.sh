#!/usr/bin/env bash
set -Eeuo pipefail

# This file is executed as one Bash process by android-emulator-runner.
# Keep temporary logs under /tmp: RUNNER_TEMP is not forwarded by that action.
AGENT_LOG="/tmp/naxa-native-support-agent.log"
TEST_LOG="$(mktemp /tmp/naxa-native-support-test.XXXXXX)"
AGENT_PID=""

cleanup_agent() {
  if [[ -n "$AGENT_PID" ]] && kill -0 "$AGENT_PID" 2>/dev/null; then
    kill "$AGENT_PID" 2>/dev/null || true
    wait "$AGENT_PID" 2>/dev/null || true
  fi
}
trap 'cleanup_agent; rm -f "$TEST_LOG"' EXIT

adb shell settings put system system_locales en-US || true
adb wait-for-device
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell settings put system screen_off_timeout 1800000
# Build before opening the agent's bounded call acceptance window.
(cd android && gradle --no-daemon --max-workers=2 --stacktrace --init-script ../scripts/e2e/gradle-central-mirror.init.gradle :app:assembleDebug :app:assembleDebugAndroidTest)
# Install exactly the already built APKs before starting the Agent clock.
# A second Gradle invocation under the test timeout previously exhausted it
# in checkDebugAarMetadata, before Android instrumentation was launched.
apk=android/app/build/outputs/apk/debug/app-debug.apk
test_apk=android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
test -s "$apk" && test -s "$test_apk"
adb install -r -t "$apk"
adb install -r -t "$test_apk"
adb shell pm list instrumentation | grep -Fq 'cm.naxa.app.test/androidx.test.runner.AndroidJUnitRunner'
# Arguments are the same disposable Replay credentials as Gradle's runner
# arguments. Never echo the command or raw instrumentation output.
set +x
: "${NAXA_SUPPORT_E2E_ACCESS_TOKEN:?Replay access token missing}"
: "${NAXA_SUPPORT_E2E_REFRESH_TOKEN:?Replay refresh token missing}"
: "${NAXA_SUPPORT_E2E_SUBJECT:?Replay subject missing}"
: "${NAXA_SUPPORT_E2E_REQUESTER_ID:?Replay requester missing}"
: > "$AGENT_LOG"

# A stuck Chromium/Node process must not hold the shared Replay queue indefinitely.
# The independent media/heartbeat assertions keep their original deadlines.
timeout --signal=TERM --kill-after=20s 15m node scripts/e2e/naxa-support-native-android-e2e.cjs --agent > "$AGENT_LOG" 2>&1 &
AGENT_PID=$!

agent_ready=0
for _ in $(seq 1 120); do
  if grep -q "AGENT READY" "$AGENT_LOG" 2>/dev/null; then
    agent_ready=1
    break
  fi
  if ! kill -0 "$AGENT_PID" 2>/dev/null; then
    cat "$AGENT_LOG" || true
    echo "::error::L’Agent Support n’a pas pu démarrer."
    exit 1
  fi
  sleep 1
done

if [[ "$agent_ready" -ne 1 ]]; then
  cat "$AGENT_LOG" || true
  echo "::error::L’Agent Support n’est pas prêt après 120 secondes."
  exit 1
fi

set +e
# Quote each argument for the Android shell rather than interpolating it raw.
quote_remote() { printf "'%s'" "${1//\'/\'\\\'\'}"; }
method=nativeClientCompletesAudioAndExplicitScreenShareWithSupportAgent
command="am instrument -w -r"
command+=" -e class $(quote_remote "cm.naxa.app.NativeSupportAndroidE2EInstrumentationTest#$method")"
command+=" -e naxaSupportE2EAccessToken $(quote_remote "$NAXA_SUPPORT_E2E_ACCESS_TOKEN")"
command+=" -e naxaSupportE2ERefreshToken $(quote_remote "$NAXA_SUPPORT_E2E_REFRESH_TOKEN")"
command+=" -e naxaSupportE2ESubject $(quote_remote "$NAXA_SUPPORT_E2E_SUBJECT")"
command+=" -e naxaSupportE2ERequesterId $(quote_remote "$NAXA_SUPPORT_E2E_REQUESTER_ID")"
command+=" cm.naxa.app.test/androidx.test.runner.AndroidJUnitRunner"
timeout --signal=TERM --kill-after=30s 12m adb shell "$command" > "$TEST_LOG" 2>&1
TEST_STATUS=$?
unset command
if [[ "$TEST_STATUS" -eq 0 ]]; then
  # Fail closed even when am instrument returns 0 for a failed/skipped test.
  python3 - "$TEST_LOG" <<'PY'
import pathlib, re, sys
s=pathlib.Path(sys.argv[1]).read_text(errors="replace").replace("\r","")
method="nativeClientCompletesAudioAndExplicitScreenShareWithSupportAgent"
codes=re.findall(r"^INSTRUMENTATION_STATUS_CODE: (-?\d+)\s*$",s,re.M)
tests=re.findall(r"^INSTRUMENTATION_STATUS: test=(.+)$",s,re.M)
classes=re.findall(r"^INSTRUMENTATION_STATUS: class=(.+)$",s,re.M)
valid=(codes==["1","0"] and tests==[method,method]
       and classes==["cm.naxa.app.NativeSupportAndroidE2EInstrumentationTest"]*2
       and re.search(r"^OK \(1 test\)\s*$",s,re.M)
       and re.search(r"^INSTRUMENTATION_CODE: -1\s*$",s,re.M)
       and not re.search(r"FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED",s))
if not valid:
    # Only counts and known test status codes; never print instrumentation arguments/tokens.
    print("SUPPORT_INSTRUMENTATION_DIAGNOSTIC", {"statusCodes": codes, "testCount": len(tests), "classCount": len(classes), "expectedTest": tests==[method,method], "okMarker": bool(re.search(r"^OK \(1 test\)\s*$",s,re.M)), "failureMarker": bool(re.search(r"FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED",s))})
    print("::error::Instrumentation Support non attestée (test exact, codes ou résultat invalides).")
    sys.exit(1)
print("NAXA_HOSTED_SUPPORT_ANDROID_1_PASS")
PY
  TEST_STATUS=$?
fi
set -e

if [[ "$TEST_STATUS" -ne 0 ]]; then
  timeout 30s node scripts/e2e/naxa-support-native-android-e2e.cjs --diagnose || true
  adb logcat -d -s NaxaSupportStage:I '*:S' || true
  kill "$AGENT_PID" 2>/dev/null || true
fi

set +e
wait "$AGENT_PID"
AGENT_STATUS=$?
set -e
AGENT_PID=""

cat "$AGENT_LOG"

if [[ "$TEST_STATUS" -ne 0 || "$AGENT_STATUS" -ne 0 ]]; then
  echo "::error::Échec E2E — Android instrumentation=$TEST_STATUS ; Agent Chromium=$AGENT_STATUS."
  exit 1
fi

# The exact ADB instrumentation result was verified above; the independent
# Agent assertions remain mandatory and unchanged.
grep -Fq 'PASS GLOBAL — audio/vidéo natifs, arrêt explicite, raccrochage, heartbeat et audit Replay.' "$AGENT_LOG"
echo "PASS GLOBAL — application Android, agent Support, audio/vidéo et cycle de vie."
