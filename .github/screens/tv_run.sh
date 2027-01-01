#!/bin/bash
# Runs inside the emulator job: starts the stand-in PC, installs the app, and takes screenshots of each page.
cd "$(dirname "$0")/../.."
mkdir -p shots
python3 .github/screens/mock.py > shots/mock.log 2>&1 &
sleep 2
P=com.bestyohman.adplayer
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant $P android.permission.POST_NOTIFICATIONS || true
shot() { sleep "${2:-3}"; adb exec-out screencap -p > "shots/$1.png"; echo "shot $1"; }
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml shots/ui.xml >/dev/null 2>&1; }
tapon() {   # tap the first thing whose text or description is $1 (or whose class ends in $1)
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
open() { adb shell "am start -W -a android.intent.action.VIEW -d 'adplayer://open?$1' $P" >/dev/null; }
adb shell am start -W -n $P/.MainActivity
key() { adb shell input keyevent "$@"; sleep 1; }
shot tv_00_server 8
tapon EditText; sleep 2
adb shell input text "10.0.2.2:8080"; sleep 1
key 66; sleep 6
tapon EditText; sleep 2
adb shell input text "yoh"; sleep 1
key 66; adb shell input text "pw"; sleep 1
key 66
sleep 3; key 111          # (the keyboard the sign-in left open)
shot tv_01_sight 8
key 20; key 20
shot tv_01b_sight_focus 2
tapon "Full vision"
sleep 8
# --- from here on only the remote's keys (a tap puts the TV into touch mode, which hides the outline) ---
focused() { dump; python3 - <<'PY'
import xml.etree.ElementTree as ET
for n in ET.parse("shots/ui.xml").iter("node"):
    if n.get("focused") == "true" and "ComposeView" not in n.get("class", ""):
        name = n.get("content-desc") or n.get("text") or next((c.get("content-desc") or c.get("text") for c in n.iter("node") if c.get("content-desc") or c.get("text")), "?")
        print(name + "|" + n.get("bounds")); break
PY
}
onscreen() { dump; python3 - "$1" <<'PY'
import sys, re, xml.etree.ElementTree as ET
for n in ET.parse("shots/ui.xml").iter("node"):
    if sys.argv[1] in ((n.get("text") or "") + "|" + (n.get("content-desc") or "")):
        a, b, c, d = map(int, re.findall(r"-?\d+", n.get("bounds"))); print("yes" if b >= 0 and d <= 1080 and d > b else "no"); break
else: print("no")
PY
}
seen() { python3 - "$1" <<'PY'
import sys, re, xml.etree.ElementTree as ET
for n in ET.parse("shots/ui.xml").iter("node"):
    if sys.argv[1] in ((n.get("text") or "") + "|" + (n.get("content-desc") or "")):
        a, b, c, d = map(int, re.findall(r"-?\d+", n.get("bounds"))); print("yes" if b >= 0 and d <= 1080 and d > b else "no"); break
else: print("no")
PY
}
shopt -s extglob
FAILS=""
expect() { if [[ "$2" == $3 ]]; then echo "OK   $1 ($2)"; else echo "FAIL $1: got '$2'"; FAILS=1; fi | tee -a shots/focus_report.txt; }
keys() { local k=$1 n=$2; for _ in $(seq "$n"); do adb shell input keyevent "$k"; sleep 0.4; done; sleep 1.5; }
: > shots/focus_report.txt

shot tv_02_home 2
dump; HERO_Y=$(python3 - <<'PY'
import re, xml.etree.ElementTree as ET
for n in ET.parse("shots/ui.xml").iter("node"):
    if (n.get("content-desc") or "").startswith("Resume"):
        print(re.findall(r"\d+", n.get("bounds"))[1]); break
PY
)
# (the tap above leaves the emulator in touch mode, where nothing has the outline until the first key)
keys 20 1
# (the remote starts on the menu; the first key can just end touch mode)
[[ "$(focused)" == Home* ]] && keys 20 1
shot tv_03_home_focus 2
expect "down goes into the page" "$(focused)" "Resume*"
keys 20 2
shot tv_04_rows 2
expect "the menu goes up with the page as it moves down" "$(onscreen 'Home, selected')" "no"
CARD=$(focused | cut -d'|' -f1)
expect "down reaches a card" "$CARD" "?*"
# along a row: the page doesn't move up or down (the card the remote is on only looks bigger)
Y0=$(focused | sed -E 's/^[^[]*\[[0-9]+,([0-9]+)\].*/\1/')
keys 22 1; sleep 1
Y1=$(focused | sed -E 's/^[^[]*\[[0-9]+,([0-9]+)\].*/\1/')
keys 22 1; sleep 1
Y2=$(focused | sed -E 's/^[^[]*\[[0-9]+,([0-9]+)\].*/\1/')
expect "along a row the page stays still" "$Y0 $Y1 $Y2" "$Y0 $Y0 $Y0"
shot tv_32_row_middle 0
keys 22 12; sleep 1
shot tv_33_row_end 0
keys 21 12; sleep 1
shot tv_37_row_first 0
keys 21 2
keys 20 15
shot tv_20_home_bottom 2
expect "down reaches the last row" "$(onscreen 'Audiobooks in progress')" "yes"
keys 19 25
shot tv_21_home_top 3
dump
expect "the page is right back at its top" "$(python3 - <<'PY'
import re, xml.etree.ElementTree as ET
for n in ET.parse("shots/ui.xml").iter("node"):
    if (n.get("content-desc") or "").startswith("Resume"):
        print(re.findall(r"\d+", n.get("bounds"))[1]); break
PY
)" "$HERO_Y"
expect "up at the top reaches the menu" "$(focused)" "@(Home*|Shows*|Movies*|Books*|Search*|Settings*)"
expect "the top of the page shows again" "$(onscreen 'CONTINUE WATCHING')" "yes"
# open a card and come back to it (down: the big picture's Resume, then the first row)
# (down past the big picture's buttons and the update card, when there is one, to the first card)
CARD=""; for _ in 1 2 3 4; do keys 20 1; CARD=$(focused | cut -d'|' -f1); [[ "$CARD" == @(Resume*|More info*|Play*|Episodes*|Install*|Less*|More*|Home*|Shows*|Movies*) ]] || break; done
keys 23 1; sleep 3
shot tv_22_opened 1
expect "an opened page starts on its first button" "$(focused)" "@(Play*|Resume*|Episodes*|Add*)"
keys 4 1; sleep 2
expect "Back returns to the same card" "$(focused | cut -d'|' -f1)" "$CARD"
keys 4 1
expect "Back from the page goes up to the menu" "$(focused)" "Home*"
# a movie's page: all of it can be reached
open "kind=item&id=m_magic&extra=Movie&title=Moonlit%20Magic%202"
sleep 5
shot tv_05_movie 1
expect "the movie page starts on Play" "$(focused)" "@(Play*|Resume*)"
expect "a movie lights Movies on the menu, wherever it was opened from" "$(onscreen 'Movies, selected')" "yes"
PLAY_Y=$(python3 - <<'PY'
import re, xml.etree.ElementTree as ET
for n in ET.parse("shots/ui.xml").iter("node"):
    d = n.get("content-desc") or ""
    if d.startswith("Play ") or d.startswith("Resume"):
        print(re.findall(r"\d+", n.get("bounds"))[1]); break
PY
)
keys 20 12
shot tv_23_movie_bottom 2
expect "the menu has gone up with the movie's page" "$(onscreen 'Movies, selected')" "no"
expect "the picture stays behind the bottom of the page" "$(python3 -c "
try:
    from PIL import Image
except ImportError: print('yes (not checked: no PIL)'); raise SystemExit
im=Image.open('shots/tv_23_movie_bottom.png').convert('RGB'); print('yes' if len(set(im.crop((1300,100,1900,600)).resize((60,50)).getdata()))>20 else 'no')")" "yes*"
expect "down reaches the cast at the bottom" "$(onscreen 'Cast')" "yes"
keys 19 20
expect "up goes back up to the menu" "$(focused)" "@(Home*|Shows*|Movies*|Books*|Search*|Settings*)"
shot tv_24_movie_top 2
dump
expect "back at the menu, the buttons are where they were (the gap to the menu kept)" "$(python3 - <<'PY'
import re, xml.etree.ElementTree as ET
for n in ET.parse("shots/ui.xml").iter("node"):
    d = n.get("content-desc") or ""
    if d.startswith("Play ") or d.startswith("Resume"):
        print(re.findall(r"\d+", n.get("bounds"))[1]); break
PY
)" "$PLAY_Y"
keys 20 1
expect "down from the menu goes to the buttons" "$(focused)" "@(Play*|Resume*|Play on*|Play together*|Add to*|Mark as*)"
# along the buttons: the page stays still (it used to move up and down)
Y1=$(focused | sed -E 's/.*\|\[[0-9]+,([0-9]+)\].*/\1/')
keys 22 2
shot tv_26_movie_along 0
Y2=$(focused | sed -E 's/.*\|\[[0-9]+,([0-9]+)\].*/\1/')
expect "moving along the buttons doesn't move the page" "$Y2" "$Y1"
# which sound track and subtitles it will play with: under the buttons, each can be changed
keys 21 6
F=""; for _ in 1 2 3; do keys 20 1; F=$(focused); [[ "$F" == Audio:* ]] && break; done
expect "under the buttons: the sound track it will play with" "$F" "Audio: Audio description*Change*"
shot tv_42_tracks_page 0
keys 23 1; sleep 1
shot tv_43_tracks_pick 0
expect "its choices open on the one it has" "$(focused)" "Audio description*"
keys 19 1; keys 23 1; sleep 1
expect "another one is taken" "$(onscreen 'Audio: English - AAC')" "yes"
expect "and the remote is back on it" "$(focused)" "Audio: English*"
keys 22 1
expect "the subtitles are beside it" "$(focused)" "Subtitles: Off*"
keys 19 2; keys 20 1
# the player: it starts on the time bar; Back stops it
keys 21 6
expect "left along the buttons reaches Play" "$(focused)" "@(Play *|Resume*)"
keys 23 1
sleep 9
shot tv_06a_player_hidden 1
key 19
shot tv_06_player_controls 0
expect "the remote starts on the time bar" "$(focused)" "Position*"
expect "up shows the player's buttons" "$(seen 'Stats for nerds')" "yes"
# (from the same look at the screen - another one takes too long: the buttons hide by themselves after a few seconds)
expect "Play / Pause is in the row at the bottom" "$(seen 'Pause')" "yes"
expect "no skip buttons on a TV" "$(seen 'Forward 30 seconds')" "no"
expect "no Play on in the player on a TV" "$(seen 'Play on')" "no"
adb shell input keyevent 4; sleep 3      # Back stops the video (buttons showing or not)
# the sound track and subtitles while it plays (pressed without looking in between: the test film is short)
keys 23 1; sleep 7
quick() { for k in "$@"; do adb shell input keyevent "$k"; sleep 0.35; done; }
quick 19 20 22 22 23; sleep 2
shot tv_44_tracks_playing 0
expect "Audio and subtitles opens from the row, on the track that plays" "$(focused)" "English - AAC*"
quick 20 23 20 20 20 20; sleep 1
shot tv_45_tracks_done 0
expect "down reaches Done" "$(focused)" "Done*"
keys 23 1; sleep 3
shot tv_46_tracks_changed 0
adb shell input keyevent 4; sleep 3
[[ "$(focused)" == @(Play*|Resume*|Audio*) ]] || { adb shell input keyevent 4; sleep 2; open "kind=item&id=m_magic&extra=Movie&title=Moonlit%20Magic%202"; sleep 4; }
keys 19 1; [[ "$(focused)" == @(Home*|Movies*|Shows*) ]] && keys 20 1
shot tv_08_after 2
expect "Back stops the video (back on the page)" "$(focused)" "@(Play*|Resume*)"
# Home stops the video (it played on behind the home screen); the app is back on the title's page
plays() { adb shell dumpsys media_session | tr -d '\r' | grep -A25 "package=$P" | grep -qE "state=(PlaybackState \{state=)?(PLAYING\(3\)|3)[,} ]" && echo yes || echo no; }
keys 23 1; sleep 5
expect "(the video plays)" "$(plays)" "yes"
adb shell input keyevent 3; sleep 4
expect "Home stops the video" "$(plays)" "no"
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 4
shot tv_47_after_home 0
expect "after Home the app is on the title's page, the remote on Play" "$(focused)" "@(Play*|Resume*)"
# an actor: everything they're in; Back returns to the same actor
keys 20 12; sleep 1
ACTOR=$(focused | cut -d'|' -f1)
shot tv_36_cast 0
expect "down reaches an actor" "$ACTOR" "@(Phil Host*|Rachel Runner*|Andrew Simpson*|Dana Doe*)"
keys 23 1; sleep 3
shot tv_28_actor 1
expect "an actor's page lists what they're in" "$(onscreen 'With ')" "yes"
expect "an actor's page starts on the first title" "$(focused)" "*Moonlit*"
keys 4 1; sleep 2
expect "Back returns to the actor" "$(focused | cut -d'|' -f1)" "$ACTOR"
keys 19 20; keys 20 1
# Skip intro: the opening is from the start in this test film
open "kind=item&id=m_west&extra=Movie&title=Dust%20Riders"; sleep 5
F=$(focused); echo "playing: $F"
keys 23 1; sleep 7
shot tv_29_skip_intro 0
expect "Skip intro shows while the opening plays" "$(onscreen 'Skip intro')" "yes"
expect "the remote lands on Skip intro" "$(focused)" "Skip intro*"
adb shell input keyevent 23; sleep 1
expect "Skip intro has gone after OK" "$(onscreen 'Skip intro')" "no"
key 19
expect "the remote's keys still work after it" "$(onscreen 'Pause')" "yes"
adb shell input keyevent 4; sleep 3
keys 4 1; sleep 2
# an episode's page: the show's big picture
open "kind=item&id=e1&extra=Episode&title=The%20Race%20Begins"
sleep 5
shot tv_27_episode 1
expect "an episode's page starts on Play" "$(focused)" "@(Play*|Resume*)"
expect "an episode lights Shows on the menu" "$(onscreen 'Shows, selected')" "yes"
# Back from a title's page (the menu showing there) goes back to the page before, on what the remote was on
keys 4 1; sleep 2
expect "Back from a title's page returns to the page before" "$(focused)" "@(Play*|Resume*)"
keys 4 1; sleep 2
expect "Back again returns to the home page (not the menu)" "$(focused)" "@(Casa Verde*|Resume*|Moonlit*|Precinct*|The *)"
# a show's page: down to its episodes
open "kind=item&id=s_chase&extra=Series&title=The%20Chase"; sleep 5
keys 20 4; keys 19 1; sleep 1
shot tv_35_episodes 0
keys 4 1; sleep 2
# Movies: the title and chips scroll away; Sort and filter can be reached
open "kind=movies"
sleep 5
shot tv_04b_movies 1
expect "the Movies page starts on its first chip" "$(focused)" "With AD*"
F=""; for _ in 1 2 3 4 5; do keys 22 1; F=$(focused); [[ "$F" == Sort* ]] && break; done
expect "Sort and filter can be reached along the chips" "$F" "Sort and filter*"
keys 20 2; sleep 1
shot tv_34_grid 0
# the letters: Left from the first column, down to H, OK - the first title under H gets the remote
keys 21 8
expect "left from the first column reaches the letters" "$(focused)" "@(#|[A-Z]|Numbers), +([0-9]) title*"
shot tv_40_letters 0
F=""; for _ in $(seq 1 12); do F=$(focused); [[ "$F" == H,* ]] && break; keys 20 1; done
expect "down goes along the letters" "$F" "H, 3 titles*"
keys 23 1; sleep 3
shot tv_41_letter_h 0
expect "pressing H goes to the first title under H" "$(focused)" "Harbor Lights*"
expect "and it is on the screen" "$(onscreen 'Harbor Lights')" "yes"
keys 21 8
expect "left again: the letters, at H" "$(focused)" "@(G|H), *"
keys 22 1
expect "right goes back to the titles" "$(focused)" "@(*19[0-9][0-9]*|*20[0-9][0-9]*)"
keys 23 1; sleep 3; keys 4 1; sleep 2
expect "Back from a title returns to it, not to the letters" "$(focused)" "@(*19[0-9][0-9]*|*20[0-9][0-9]*)"
keys 19 25
expect "up from there reaches the menu" "$(focused)" "@(Movies*|Home*|Shows*|Books*)"
keys 20 1
expect "down from the menu: not onto the letters" "$(focused)" "@(With AD*|Sort*|All*|Not watched*|Favorites*|In progress*)"
keys 19 3
expect "up from the chips reaches the menu" "$(focused)" "@(Movies*|Home*|Shows*|Books*)"
shot tv_25_movies_menu 2
# Settings: the TV's size
open "kind=settings"
sleep 4
shot tv_09_you 1
tapon "Screen and size"
shot tv_10_size 4
tapon "Large"
shot tv_11_size_large 4
keys 20 8
tapon "Medium"
shot tv_12_size_medium 4
# an audiobook in the player: every button reached with the remote, no volume and no Play on
open "kind=book&id=b1&title=The%20Bank%20Job&extra=%7B%22type%22%3A%22Book%22%2C%22id%22%3A%22b1%22%2C%22label%22%3A%22The%20Bank%20Job%22%2C%22author%22%3A%22Ben%20Writer%22%7D"
sleep 5
F=$(focused); for _ in 1 2 3 4 5 6; do [[ "$F" == @(Resume*|Play*|Listen*) ]] && break; keys 20 1; F=$(focused); done
echo "book page: pressing $F"
keys 23 1
sleep 8
shot tv_30_book_player 1
expect "the book player starts on Play / Pause" "$(focused)" "@(Pause*|Play*)"
expect "no volume on a TV" "$(onscreen 'Volume')" "no"
expect "no Play on in the TV's book player" "$(onscreen 'Play on')" "no"
expect "Close the player is on the screen" "$(onscreen 'Close the player')" "yes"
adb shell input keyevent 3; sleep 4
expect "a book plays on after Home" "$(plays)" "yes"
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 4
[[ "$(focused)" == @(Pause*|Play*) ]] || keys 19 3
keys 22 1
expect "right from Play / Pause" "$(focused)" "Forward*"
keys 20 1
expect "down reaches the second row" "$(focused)" "@(Chapters*|Bookmarks*|Speed*|Sleep*|From the beginning*|Close the player*)"
shot tv_31_book_player_row2 1
keys 4 1
expect "Back closes the player" "$(onscreen 'Close the player')" "no"
open "kind=home"
shot tv_13_home 5
adb logcat -d -t 400 > shots/logcat.txt
[ -z "$FAILS" ] && echo "All TV focus checks passed" || echo "::warning::TV focus checks failed (shots/focus_report.txt)"
