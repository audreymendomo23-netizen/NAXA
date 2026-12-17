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
adb shell wm dismiss-keyguard
for scale in animator_duration_scale transition_animation_scale window_animation_scale; do
  adb shell settings put global "$scale" 1
done
adb shell wm size > "$out/display.txt"
adb shell wm density >> "$out/display.txt"
for journey in accountRecoveryAndGuestSearch guestCanEnterPublicUniversesWithoutAccount; do
  adb shell pm clear "$pkg"
  adb shell 'screenrecord --size 720x1280 --bit-rate 4500000 --time-limit 175 /sdcard/naxa.mp4 & echo $! >/data/local/tmp/naxa-record.pid; wait' &
  recorder=$!
  sleep 1
  adb shell am instrument -w -r -e naxaVisualEvidence guest -e class "cm.naxa.app.NativeAlphaNavigationTest#$journey" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" > "$RUNNER_TEMP/$journey.log"
  adb shell 'kill -2 "$(cat /data/local/tmp/naxa-record.pid)"' || true
  wait "$recorder" || true
  grep -E 'OK \(1 test\)|FAILURES|INSTRUMENTATION_(STATUS_CODE|CODE)|AssertionError|Illegal(State|Argument)Exception' "$RUNNER_TEMP/$journey.log" || true
  grep -q 'OK (1 test)' "$RUNNER_TEMP/$journey.log"
  adb pull /sdcard/naxa.mp4 "$out/$journey.mp4"
  adb shell rm /sdcard/naxa.mp4
  if [[ $journey == account* ]]; then
    screens=(001-login 169-terms 002-signup 003-recovery 053-guest)
  else
    screens=(053-home parapharmacie bebe-maman)
  fi
  for screen in "${screens[@]}"; do
    for ext in png txt; do
      adb exec-out run-as "$pkg" cat "files/guest-review/$screen.$ext" > "$out/$screen.$ext"
    done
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
for p in out.glob('*.mp4'):
    data=p.read_bytes()
    assert b'ftyp' in data and b'moov' in data and b'mdat' in data and len(data)>50000
    print(p.name,len(data))
PY
