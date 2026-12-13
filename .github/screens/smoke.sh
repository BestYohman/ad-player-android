#!/bin/bash
# The release build (made smaller and faster by R8) on an emulator against the stand-in PC: sign in, the home page,
# a movie, playing it with its menus, an audiobook - and it fails if the app crashed or stopped anywhere.
cd "$(dirname "$0")/../.."
mkdir -p shots
python3 .github/screens/mock.py > shots/mock.log 2>&1 &
sleep 2
P=com.bestyohman.adplayer
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell pm grant $P android.permission.POST_NOTIFICATIONS || true
adb logcat -c
shot() { sleep "${2:-3}"; adb exec-out screencap -p > "shots/$1.png"; echo "shot $1"; }
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml shots/ui.xml >/dev/null 2>&1; }
tapon() {
  dump
  xy=$(python3 - "$1" <<'PY'
import sys, re, xml.etree.ElementTree as ET
want = sys.argv[1]
nodes = list(ET.parse("shots/ui.xml").iter("node"))
hit = [n for n in nodes if want in (n.get("text"), n.get("content-desc")) or n.get("class", "").endswith(want)] or \
      [n for n in nodes if want in (n.get("text") or "") or want in (n.get("content-desc") or "")]
if hit:
    a, b, c, d = map(int, re.findall(r"\d+", hit[0].get("bounds"))); print((a + c) // 2, (b + d) // 2)
PY
)
  [ -n "$xy" ] && adb shell input tap $xy && echo "tapped $1 at $xy" || echo "NOT FOUND: $1"
}
alive() { adb shell pidof $P >/dev/null || { echo "THE APP ISN'T RUNNING after: $1"; FAIL=1; }; }
FAIL=0
adb shell am start -W -n $P/.MainActivity
shot s00_server 6; alive "starting"
for try in 1 2 3; do
  tapon EditText; sleep 2
  adb shell input text "10.0.2.2:8080"; sleep 1
  adb shell input keyevent 66; sleep 6
  dump; grep -q 'Use your Emby' shots/ui.xml && break
  adb shell input keyevent KEYCODE_MOVE_END; for i in $(seq 1 30); do adb shell input keyevent 67; done
done
tapon EditText; sleep 2
adb shell input text "yoh"; sleep 1
adb shell input keyevent 66; sleep 1
adb shell input text "pw"; sleep 1
adb shell input keyevent 66
shot s01_sight 8; alive "signing in"
tapon "Full vision"
shot s02_home 8; alive "the home page"
adb shell input swipe 540 1900 540 700 600
tapon "Moonlit Magic 2"
shot s03_movie 5; alive "a movie's page"
tapon Play
sleep 8
tapon "Got it"
shot s04_player 3; alive "playing"
adb shell input tap 540 1200; sleep 1
tapon "Audio and subtitles"
shot s05_tracks 3; alive "Audio and subtitles"
adb shell input keyevent 4; sleep 1
adb shell input tap 540 1200; sleep 1
tapon Settings
shot s06_settings 3; alive "the player's settings"
adb shell input keyevent 4; sleep 1
adb shell input keyevent 4; sleep 2
tapon You
shot s07_you 4; alive "You"
tapon "Audio description"
shot s08_ad_settings 4; alive "the settings"
adb logcat -d > shots/logcat.txt
if grep -E "FATAL EXCEPTION|AndroidRuntime: Process: $P|ClassNotFoundException|NoSuchMethodError|NoSuchFieldError" shots/logcat.txt; then FAIL=1; fi
grep -E "AndroidRuntime|$P" shots/logcat.txt | grep -iE "exception|error" | head -40
[ "$FAIL" = 0 ] && echo "SMOKE TEST PASSED" || { echo "SMOKE TEST FAILED"; exit 1; }
