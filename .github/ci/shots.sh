#!/usr/bin/env bash
# Installs the debug APK on the CI emulator and takes screenshots of fixed spots.
PKG=com.aistudio.ryons.xqmzrk
mkdir -p ci-out
adb install -r app/build/outputs/apk/debug/app-debug.apk || exit 1
adb shell wm size 720x1520
adb shell wm density 300
adb shell settings put global hide_error_dialogs 1
adb shell settings put secure immersive_mode_confirmations confirmed
adb logcat -c
shot() {
  name=$1; wait=$2; shift 2
  adb shell am force-stop $PKG
  adb shell am start -n $PKG/com.example.MainActivity "$@" >/dev/null
  sleep "$wait"
  adb exec-out screencap -p > "ci-out/$name.png"
}
while read -r name wait extras; do
  [[ -z "$name" || "$name" == \#* ]] && continue
  # shellcheck disable=SC2086
  shot "$name" "$wait" $extras </dev/null
done < .github/ci/shots.txt
adb logcat -d -b crash | tail -150 > ci-out/crash.txt
adb logcat -d | grep -v HostConnection | grep -iE "AndroidRuntime|FATAL|shader|glError|ryons.*(error|fail)|OutOfMemory|RyonsRenderer" | tail -120 > ci-out/logcat.txt
