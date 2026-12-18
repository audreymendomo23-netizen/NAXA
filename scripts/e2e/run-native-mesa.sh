#!/usr/bin/env bash
# Disposable GitHub runner only. Do not retry a failed test or change its result.
set -euo pipefail
[[ "${GITHUB_ACTIONS:-}" == true ]]
export SCOPE="${1:?expected alpha or integration}"
[[ "$SCOPE" == alpha || "$SCOPE" == integration ]]
sudo apt-get update
sudo apt-get install -y --no-install-recommends libpulse0 xvfb xauth libgl1-mesa-dri mesa-utils
manager="$(find "$ANDROID_HOME/cmdline-tools" -type f -name sdkmanager | sort -V | tail -1)"
for attempt in 1 2 3; do
  if "$manager" --install emulator platform-tools 'system-images;android-35;google_apis;x86_64' &&
     test -s "$ANDROID_HOME/system-images/android-35/google_apis/x86_64/system.img" &&
     "$ANDROID_HOME/emulator/emulator" -version; then break; fi
  test "$attempt" -lt 3 || exit 1
  sleep 8
done
export ANDROID_AVD_HOME="$RUNNER_TEMP/naxa-avds"
mkdir -p "$ANDROID_AVD_HOME"
echo "no" | "$(dirname "$manager")/avdmanager" create avd --force --name naxamotion --path "$ANDROID_AVD_HOME/naxamotion.avd" --package 'system-images;android-35;google_apis;x86_64' --device pixel_2
test -s "$ANDROID_AVD_HOME/naxamotion.avd/config.ini"
printf 'avd.ini.encoding=UTF-8\npath=%s\ntarget=android-35\n' "$ANDROID_AVD_HOME/naxamotion.avd" > "$ANDROID_AVD_HOME/naxamotion.ini"
"$ANDROID_HOME/emulator/emulator" -list-avds | grep -Fx naxamotion
export PATH="$ANDROID_HOME/platform-tools:$PATH"
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe
# adb may consume stdin. Run a script file and keep stdin closed.
device_script="$(mktemp "$RUNNER_TEMP/naxa-device-XXXXXX")"
trap 'rm -f "$device_script"' EXIT
cat > "$device_script" <<'MESA'
set -euo pipefail
export ANDROID_SERIAL=emulator-5554
ulimit -c 0
glxinfo -B
adb start-server
log="$RUNNER_TEMP/device.log"
"$ANDROID_HOME/emulator/emulator" -avd naxamotion -port 5554 -memory 3072 -cores 2 -no-window -no-snapshot -no-boot-anim -noaudio -gpu host -skin 320x640 -feature -Vulkan -wipe-data -camera-back none -camera-front none >"$log" 2>&1 &
pid=$!
trap 'tail -20 "$log"; timeout 8 adb emu kill || true' EXIT
for i in {1..100}; do
  kill -0 "$pid"
  if [[ "$(timeout 4 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" == 1 ]]; then break; fi
  sleep 2
done
adb shell getprop sys.boot_completed | grep -qx 1
adb shell wm density 160
adb shell wm size 320x640
adb shell input keyevent KEYCODE_WAKEUP
adb shell settings put system screen_off_timeout 1800000
adb shell svc power stayon true
adb shell wm dismiss-keyguard
adb shell input keyevent KEYCODE_HOME
for key in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global "$key" 0; done
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
adb shell cmd package compile -m speed -f cm.naxa.app | grep Success
adb shell am start -W -n cm.naxa.app/.MainActivity | grep 'Status: ok'
adb shell am force-stop cm.naxa.app
adb shell pm clear cm.naxa.app
if [[ "$SCOPE" == alpha ]]; then
  bash scripts/e2e/run-native-alpha-emulator.sh
else
  gradle -p android --no-daemon --max-workers=2 --stacktrace :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cm.naxa.app.NativeAlphaNavigationTest,cm.naxa.app.NativePatientMapRenderTest,cm.naxa.app.NativeSupportAndroidE2EInstrumentationTest,cm.naxa.app.NaxaBleRuntimeInstrumentationTest,cm.naxa.app.TicketPdfDeviceTest
fi
MESA
xvfb-run -a -s "-screen 0 1280x1024x24" bash "$device_script" </dev/null
test -n "$(find android/app/build/outputs/androidTest-results/connected -name '*.xml' -print -quit)"
