#!/usr/bin/env bash
# Temporary: drives the app on a virtual TV with remote keys only.
adb() { timeout 60 $(type -P adb) "$@"; }
P=com.metrolist.music.debug
rm -rf shots; mkdir -p shots
n=0
focus() {
  adb exec-out uiautomator dump /dev/tty 2>/dev/null | grep -o '<node[^>]*focused="true"[^>]*>' | grep -v 'package=""' |
    sed -E 's/.*text="([^"]*)".*content-desc="([^"]*)".*bounds="([^"]*)".*/text=\1 desc=\2 \3/' | tr '\n' ';'
}
shot() { n=$((n+1)); f=$(printf 'shots/%02d-%s' $n "$1"); adb exec-out screencap -p > $f.png; echo "STEP $f focus: $2"; [ -s $f.png ] || { echo LOST; exit 1; }; }
key() { for k in "$@"; do adb shell input keyevent $k; sleep 0.7; done; }
state() { adb shell dumpsys media_session | grep -m3 -E 'state=PlaybackState|description=' | sed 's/^ *//' | cut -c1-220; }
adb install -r "$1" || { echo INSTALL FAILED; exit 1; }
adb shell settings put global window_animation_scale 1
adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb shell "run-as $P mkdir -p shared_prefs"
printf '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map><boolean name="completed_v1" value="true" /></map>\n' > ob.xml
adb push ob.xml /data/local/tmp/ob.xml
adb shell "cat /data/local/tmp/ob.xml | run-as $P sh -c 'cat > shared_prefs/metrolist_onboarding.xml'"
adb logcat -c
adb shell monkey -p $P -c android.intent.category.LEANBACK_LAUNCHER 1 | tail -1
sleep 30; shot home "$(focus)"
adb shell am start -a android.intent.action.VIEW -d "https://music.youtube.com/watch?v=dQw4w9WgXcQ" $P
sleep 30; shot after-open "$(focus)"; state
# The mini player sits at the bottom. Reach it with Down when the big player did not open.
if [ "$(focus | grep -c -E 'Play|Pause')" = 0 ]; then key DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN; shot mini "$(focus)"; key DPAD_CENTER; sleep 3; shot mini-open "$(focus)"; fi
state
sleep 9; shot calm ""
# Pausing keeps the buttons on screen, so slow screenshots cannot run into the seven seconds.
key DPAD_CENTER; key DPAD_CENTER; sleep 1; shot paused "$(focus)"
key DPAD_DOWN DPAD_LEFT; shot on-lyrics "$(focus)"
key DPAD_CENTER; sleep 8; shot lyrics "$(focus)"
key DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT; shot lyrics-lines "$(focus)"
key DPAD_DOWN DPAD_DOWN; shot lyrics-down "$(focus)"
key DPAD_CENTER; sleep 2; shot lyrics-seek "$(focus)"; state
key DPAD_LEFT; shot lyrics-left "$(focus)"
key BACK; sleep 2; shot lyrics-back "$(focus)"
for i in 1 2 3 4 5 6; do f=$(focus); case "$f" in *Queue*) break;; *Play*|*Pause*) key DPAD_DOWN;; *) key DPAD_RIGHT;; esac; done; echo "AT $f"
key DPAD_CENTER; sleep 3; shot queue "$(focus)"
key DPAD_RIGHT DPAD_RIGHT; sleep 1; shot queue-right2 "$(focus)"
key DPAD_DOWN; shot queue-edit "$(focus)"
key DPAD_UP; shot queue-up "$(focus)"
key DPAD_DOWN DPAD_CENTER; sleep 3; shot queue-full "$(focus)"
key BACK; sleep 2; shot queue-full-back "$(focus)"
key DPAD_DOWN DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT; shot on-more "$(focus)"
key DPAD_CENTER; sleep 2; shot menu "$(focus)"
key BACK; sleep 2; shot menu-back "$(focus)"; state
key DPAD_UP; f=$(focus); echo "AT $f"; adb shell input keyevent MEDIA_PLAY; sleep 10; shot calm-again ""
adb shell input keyevent --longpress DPAD_CENTER; sleep 1; shot ok-held "$(focus)"; state
sleep 9; key DPAD_RIGHT; sleep 3; shot calm-next ""; state
key BACK; sleep 2; shot back-home "$(focus)"
echo ==== CRASHES; adb logcat -d -b crash | tail -60
echo ==== ERRORS; adb logcat -d '*:E' | grep -i -E 'metrolist|playback|innertube|ExoPlayer' | tail -40 | cut -c1-300
exit 0
