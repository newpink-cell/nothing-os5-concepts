#!/usr/bin/env bash
# Installs both APKs on the CI emulator and captures every screen in dark and light mode.
set -u
APKS="$1"
OUT="$2"
mkdir -p "$OUT"

adb install -r "$APKS"/Money-*.apk
adb install -r "$APKS"/Health-*.apk

# CI emulators often show a "Pixel Launcher isn't responding" dialog over everything.
# The apps are opened directly, so switch the launcher off and let the system settle.
adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher > /dev/null 2>&1 || true
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS > /dev/null 2>&1 || true
sleep 20

M=dev.yehiaseyam.concept.money/dev.yehia.nothing.money.MoneyActivity
H=dev.yehiaseyam.concept.health/dev.yehia.nothing.health.HealthActivity

shot() {
  local comp="$1" name="$2"
  shift 2
  adb shell am force-stop "${comp%%/*}"
  adb shell am start -W -n "$comp" "$@" > /dev/null
  sleep 5
  adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS > /dev/null 2>&1 || true
  sleep 1
  adb exec-out screencap -p > "$OUT/$name.png"
}

scroll_shot() {
  local name="$1"
  adb shell input swipe 540 1900 540 700 400
  sleep 2
  adb exec-out screencap -p > "$OUT/$name.png"
}

# First run, before any data: Money's onboarding and Health's Health Connect screen.
adb shell cmd uimode night yes
sleep 3
shot "$M" "money-0-onboarding-dark"
shot "$H" "health-0-connect-dark"

for mode in dark light; do
  if [ "$mode" = dark ]; then adb shell cmd uimode night yes; else adb shell cmd uimode night no; fi
  sleep 3

  # "sample" skips onboarding with the opt-in sample data, since the emulator has no real data.
  shot "$M" "money-1-overview-$mode" --ez sample true --ei tab 0
  scroll_shot "money-1b-overview-scrolled-$mode"
  scroll_shot "money-1c-overview-bottom-$mode"
  shot "$M" "money-2-activity-$mode" --ei tab 1
  shot "$M" "money-3-budgets-$mode" --ei tab 2
  scroll_shot "money-3b-budgets-scrolled-$mode"
  shot "$M" "money-4-add-$mode" --es sheet add
  shot "$M" "money-5-settings-$mode" --es sheet settings
  scroll_shot "money-5b-settings-scrolled-$mode"

  shot "$H" "health-1-today-$mode" --ez sample true --ei tab 0
  scroll_shot "health-1b-today-scrolled-$mode"
  scroll_shot "health-1c-today-bottom-$mode"
  shot "$H" "health-2-sleep-$mode" --ei tab 1
  scroll_shot "health-2b-sleep-scrolled-$mode"
  shot "$H" "health-3-heart-$mode" --ei tab 2
  scroll_shot "health-3b-heart-scrolled-$mode"
  shot "$H" "health-4-trends-$mode" --ei tab 3
  shot "$H" "health-5-settings-$mode" --es sheet settings
  scroll_shot "health-5b-settings-scrolled-$mode"
done

ls -la "$OUT"
