#!/usr/bin/env bash
# CI only. The disposable emulator has no accounts and uses reserved test hosts.
set -euo pipefail
[[ "$NAXA_BASE_URL" == https://naxa.invalid && "$SUPABASE_URL" == https://replay.invalid ]]
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
out="$PWD/guest-proof"
mkdir -p "$out"
pkg=cm.naxa.app.alpha4
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
adb install -r android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell input keyevent KEYCODE_WAKEUP
adb shell settings put system screen_off_timeout 1800000
adb shell svc power stayon true
adb shell wm dismiss-keyguard
adb shell input keyevent KEYCODE_HOME
adb shell wm size 320x640
adb shell wm density 160
for scale in animator_duration_scale transition_animation_scale window_animation_scale; do
  adb shell settings put global "$scale" 1
done
round=${1:?expected film or timing round}
[[ "$round" == film || "$round" == 1 || "$round" == 2 ]]
adb shell wm size > "$out/display-$round.txt"
adb shell wm density >> "$out/display-$round.txt"
# Separate runs. AOT compilation, fresh app process, no screenshots or video.
adb shell cmd package compile -m speed -f "$pkg" | grep -q Success
adb shell cmd package compile -m speed -f "$pkg.test" | grep -q Success
# Background broadcasts on Google APIs images can continue indefinitely.
# Check the actual package manager, boot and activity rather than unrelated broadcasts.
adb shell getprop sys.boot_completed | tr -d '\r' | grep -x 1
adb shell pm path "$pkg" | grep -F 'base.apk'
# Prime the system launcher, keyboard and graphics stack before resetting application state.
adb shell am start -W -n "$pkg/cm.naxa.app.MainActivity" | tee "$out/warmup-$round.txt" | grep 'Status: ok'
adb shell am force-stop "$pkg"
adb shell input keyevent KEYCODE_HOME
if [[ "$round" != film ]]; then
  for journey in accountRecoveryAndGuestSearch guestCanEnterPublicUniversesWithoutAccount; do
    adb shell pm clear "$pkg" | grep -q Success
    echo "Timing $journey, pass $round"
    adb shell am instrument -w -r -e naxaVisualEvidence timing -e class "cm.naxa.app.NativeAlphaNavigationTest#$journey" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" > "$RUNNER_TEMP/timing.log" || { adb devices; exit 1; }
    grep -E 'OK \(1 test\)|FAILURES|AssertionError|Illegal(State|Argument)Exception' "$RUNNER_TEMP/timing.log" || true
    grep -q 'OK (1 test)' "$RUNNER_TEMP/timing.log"
    if [[ $journey == account* ]]; then name=053-guest; else name=bebe-maman; fi
    metric="$out/timing-$round-$name.txt"
    adb exec-out run-as "$pkg" cat "files/guest-timing/$name.txt" > "$metric"
    echo "Unrecorded $round $name"
    grep -E '^(Total frames rendered|Janky frames|50th percentile|90th percentile):' "$metric"
    grep -Eq '^Total frames rendered: [1-9]' "$metric"
  done
  exit 0
fi

for journey in accountRecoveryAndGuestSearch guestCanEnterPublicUniversesWithoutAccount; do
  adb shell pm clear "$pkg"
  echo "Recording $journey with the host emulator encoder"
  adb emu screenrecord start --time-limit 175 "$out/$journey.webm" | tee "$RUNNER_TEMP/recording.txt"
  grep -q '^OK' "$RUNNER_TEMP/recording.txt"
  outcome=0
  adb shell am instrument -w -r -e naxaVisualEvidence guest -e class "cm.naxa.app.NativeAlphaNavigationTest#$journey" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" > "$RUNNER_TEMP/$journey.log" || outcome=$?
  adb emu screenrecord stop || true
  if [[ $outcome != 0 ]]; then
    adb devices
    tail -30 "$RUNNER_TEMP/$journey.log"
    exit "$outcome"
  fi
  grep -E 'OK \(1 test\)|FAILURES|INSTRUMENTATION_(STATUS_CODE|CODE)|AssertionError|Illegal(State|Argument)Exception' "$RUNNER_TEMP/$journey.log" || true
  grep -q 'OK (1 test)' "$RUNNER_TEMP/$journey.log"
  test -s "$out/$journey.webm"
  if [[ $journey == account* ]]; then
    screens=(001-login 169-terms 002-signup 003-recovery 053-guest)
  else
    screens=(053-home parapharmacie bebe-maman)
  fi
  for screen in "${screens[@]}"; do
    for ext in png txt; do
      adb exec-out run-as "$pkg" cat "files/guest-review/$screen.$ext" > "$out/$screen.$ext"
    done
    echo "Captured $screen"
    grep -q 'Total frames rendered:' "$out/$screen.txt"
  done
done
python3 - <<'PY'
from pathlib import Path
import struct
out=Path('guest-proof')
for p in out.glob('*.png'):
    data=p.read_bytes()
    assert data[:8]==b'\x89PNG\r\n\x1a\n' and data[-8:-4]==b'IEND'
    print(p.name,struct.unpack('>II',data[16:24]))
assert len(list(out.glob('*.webm')))==2
for p in out.glob('*.webm'):
    data=p.read_bytes()
    assert data[:4]==bytes.fromhex('1a45dfa3') and len(data)>50000
    print(p.name,len(data))
PY
