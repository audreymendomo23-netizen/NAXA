#!/usr/bin/env bash
set -Eeuo pipefail

# This file is executed as one Bash process by android-emulator-runner.
# Keep temporary logs under /tmp: RUNNER_TEMP is not forwarded by that action.
AGENT_LOG="/tmp/naxa-native-support-agent.log"
AGENT_PID=""

cleanup_agent() {
  if [[ -n "$AGENT_PID" ]] && kill -0 "$AGENT_PID" 2>/dev/null; then
    kill "$AGENT_PID" 2>/dev/null || true
    wait "$AGENT_PID" 2>/dev/null || true
  fi
}
trap cleanup_agent EXIT

adb shell settings put system system_locales en-US || true
adb wait-for-device
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell settings put system screen_off_timeout 1800000
# Build before opening the agent's bounded call acceptance window.
(cd android && gradle --no-daemon --stacktrace --init-script ../scripts/e2e/gradle-central-mirror.init.gradle :app:assembleDebug :app:assembleDebugAndroidTest)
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
(cd android && timeout --signal=TERM --kill-after=30s 12m gradle --no-daemon --max-workers=2 --stacktrace --init-script ../scripts/e2e/gradle-central-mirror.init.gradle :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cm.naxa.app.NativeSupportAndroidE2EInstrumentationTest)
TEST_STATUS=$?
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

# A skipped instrumentation is not a successful hosted test.
python3 - <<'PY'
import pathlib, xml.etree.ElementTree as E
roots=[E.parse(p).getroot() for p in pathlib.Path("android/app/build/outputs/androidTest-results/connected").rglob("*.xml")]
cases=[t for r in roots for t in r.iter("testcase")]
expected="nativeClientCompletesAudioAndExplicitScreenShareWithSupportAgent"
assert len(cases)==1 and cases[0].get("name")==expected
assert all(cases[0].find(tag) is None for tag in ("failure","error","skipped"))
print("NAXA_HOSTED_SUPPORT_ANDROID_1_PASS")
PY
grep -Fq 'PASS GLOBAL — audio/vidéo natifs, arrêt explicite, raccrochage, heartbeat et audit Replay.' "$AGENT_LOG"
echo "PASS GLOBAL — application Android, agent Support, audio/vidéo et cycle de vie."
