#!/usr/bin/env bash
set -euo pipefail
assert_login() {
  for attempt in $(seq 1 12); do
    adb shell rm -f /sdcard/nm-layout.xml
    if adb shell uiautomator dump /sdcard/nm-layout.xml >/dev/null 2>&1; then
      layout=$(adb shell cat /sdcard/nm-layout.xml)
      if grep -Fq 'وارد حساب خود شوید' <<< "$layout" && grep -Fq "package=\"$package\"" <<< "$layout"; then
        echo "Login screen visible: $1"
        return 0
      fi
    fi
    sleep 1
  done
  echo "Login screen not visible: $1" >&2
  return 1
}
for package in com.parsaapps.nichmarket com.parsaapps.nichmarket.bazaar; do
  adb shell am force-stop "$package"
  adb shell am start -W -a android.intent.action.VIEW -d 'nichmarket://account/login' -p "$package"
  assert_login "$package cold"
  adb shell input keyevent KEYCODE_BACK
  adb shell am start -W -a android.intent.action.VIEW -d 'nichmarket://account/login' -p "$package"
  assert_login "$package warm"
done
