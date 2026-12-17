#!/usr/bin/env bash
# Disposable CI only. No retry of functional failures.
set -euo pipefail
[[ "$NAXA_BASE_URL" == https://naxa.invalid && "$SUPABASE_URL" == https://replay.invalid ]]
export ANDROID_SERIAL=emulator-5554
mkdir -p guest-proof
cp "$RUNNER_TEMP/apks.sha256" guest-proof/
stop_emulator() {
  timeout 8 adb emu kill >/dev/null 2>&1 || true
  if [[ -n "${emu_pid:-}" ]]; then
    for _ in {1..15}; do
      kill -0 "$emu_pid" 2>/dev/null || break
      sleep 1
    done
    kill -KILL "$emu_pid" 2>/dev/null || true
    wait "$emu_pid" || true
    emu_pid=
  fi
}
trap stop_emulator EXIT
ulimit -c 0
glxinfo -B
adb start-server
"$ANDROID_HOME/emulator/emulator" -accel-check
for round in film 1 2; do
  for attempt in 1 2; do
    sha256sum --check "$RUNNER_TEMP/apks.sha256"
    log="$RUNNER_TEMP/emulator-$round-$attempt.log"
    "$ANDROID_HOME/emulator/emulator" -avd naxamotion -port 5554 -memory 3072 -cores 2 -no-window -no-snapshot -no-boot-anim -noaudio -gpu host -skin 320x640 -feature -Vulkan -wipe-data -camera-back none -camera-front none >"$log" 2>&1 &
    emu_pid=$!
    ready=0
    for _ in {1..90}; do
      kill -0 "$emu_pid" 2>/dev/null || break
      if [[ "$(timeout 4 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" == 1 ]]; then
        ready=1
        break
      fi
      sleep 2
    done
    echo "Boot phase $round ready=$ready"
    if [[ "$ready" == 1 ]]; then
      if timeout 280 bash docs/android-design/record_guest.sh "$round"; then
        stop_emulator
        break
      fi
    fi
    state=$(timeout 5 adb get-state 2>/dev/null || true)
    echo "Motion $round attempt $attempt, ready=$ready, device=$state"
    free -m
    df -h "$PWD"
    tail -25 "$log"
    sudo dmesg | grep -Ei 'out of memory|oom-kill|killed process|segfault' | tail -15 || true
    if [[ "$state" == device && "$ready" == 1 ]]; then
      adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true
      exit 1
    fi
    stop_emulator
    [[ "$attempt" == 1 ]] || exit 1
    if [[ "$round" == film ]]; then
      rm -f guest-proof/*.png guest-proof/*.webm
    else
      rm -f guest-proof/timing-"$round"-*.txt
    fi
  done
done
python3 - <<'PY'
from pathlib import Path
import re
root=Path("guest-proof")
assert len(list(root.glob("*.png")))==8
for n in (1,2):
    for screen in ("053-guest","bebe-maman"):
        raw=(root/f"timing-{n}-{screen}.txt").read_text()
        total=int(re.search(r"Total frames rendered: (\d+)",raw)[1])
        late=int(re.search(r"Janky frames: (\d+)",raw)[1])
        assert 0<=late<=total and total>0
        print(n,screen,total,late,round(100*late/total,2))
PY
