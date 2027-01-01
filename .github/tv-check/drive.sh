#!/usr/bin/env bash
# Temporary: drives the app on a virtual TV with remote keys only.
P=com.metrolist.music.debug
mkdir -p shots
n=0
focus() {
  adb exec-out uiautomator dump /dev/tty 2>/dev/null | grep -o '<node[^>]*focused="true"[^>]*>' | grep -v 'package=""' |
    sed -E 's/.*text="([^"]*)".*content-desc="([^"]*)".*bounds="([^"]*)".*/text=\1 desc=\2 \3/' | tr '\n' ';'
}
shot() { n=$((n+1)); f=$(printf 'shots/%02d-%s' $n "$1"); adb exec-out screencap -p > $f.png; echo "STEP $f focus: $2"; }
key() { for k in "$@"; do adb shell input keyevent $k; sleep 0.7; done; }
state() { adb shell dumpsys media_session | grep -m3 -E 'state=PlaybackState|description=' | sed 's/^ *//' | cut -c1-220; }
adb install -r "$1" || { echo INSTALL FAILED; exit 0; }
adb shell settings put global window_animation_scale 1
adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb shell "run-as $P mkdir -p shared_prefs"
printf '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map><boolean name="completed_v1" value="true" /></map>\n' > ob.xml
adb push ob.xml /data/local/tmp/ob.xml
adb shell "cat /data/local/tmp/ob.xml | run-as $P sh -c 'cat > shared_prefs/metrolist_onboarding.xml'"
adb logcat -c
adb shell monkey -p $P -c android.intent.category.LEANBACK_LAUNCHER 1 | tail -1
sleep 30; shot home "$(focus)"
key DPAD_DOWN DPAD_DOWN; sleep 2; shot home-down "$(focus)"
key DPAD_LEFT DPAD_LEFT DPAD_LEFT; sleep 1; shot home-rail "$(focus)"
adb shell am start -a android.intent.action.VIEW -d "https://music.youtube.com/watch?v=dQw4w9WgXcQ" $P
sleep 30; shot after-open "$(focus)"; state
# The mini player sits at the bottom. Reach it with Down when the big player did not open.
if [ "$(focus | grep -c -E 'Play|Pause')" = 0 ]; then key DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN; shot mini "$(focus)"; key DPAD_CENTER; sleep 3; shot mini-open "$(focus)"; fi
state
key DPAD_UP; sleep 1; shot player-seek "$(focus)"
key DPAD_DOWN; shot player-play "$(focus)"
key DPAD_DOWN; shot player-row2 "$(focus)"
sleep 9; shot player-calm "$(focus)"; state
key DPAD_RIGHT; sleep 12; shot calm-next "$(focus)"; state
key DPAD_CENTER; sleep 1; shot controls-back "$(focus)"; state
key DPAD_DOWN DPAD_RIGHT; shot row2-right "$(focus)"
for i in 1 2 3 4 5 6; do f=$(focus); case "$f" in *Lyrics*) break;; esac; key DPAD_LEFT; done; echo "AT $f"
case "$f" in *Lyrics*) ;; *) for i in 1 2 3 4 5 6; do key DPAD_RIGHT; f=$(focus); case "$f" in *Lyrics*) break;; esac; done;; esac; echo "AT $f"
key DPAD_CENTER; sleep 6; shot lyrics "$(focus)"
key DPAD_UP DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT; sleep 1; shot lyrics-lines "$(focus)"
key DPAD_DOWN DPAD_DOWN; sleep 1; shot lyrics-down "$(focus)"
sleep 9; shot lyrics-calm "$(focus)"
key BACK; sleep 2; shot lyrics-back "$(focus)"
key DPAD_CENTER; sleep 1
for i in 1 2 3 4; do f=$(focus); case "$f" in *Queue*) break;; esac; [ $i = 1 ] && key DPAD_DOWN || key DPAD_RIGHT; done; echo "AT $(focus)"
key DPAD_CENTER; sleep 3; shot queue "$(focus)"
key DPAD_RIGHT DPAD_RIGHT; sleep 1; shot queue-right2 "$(focus)"
key DPAD_DOWN; shot queue-edit "$(focus)"
key DPAD_UP; shot queue-up "$(focus)"
key DPAD_CENTER; sleep 12; shot queue-played "$(focus)"; state
key DPAD_CENTER; sleep 1; shot after-queue-controls "$(focus)"
key BACK; sleep 2; shot back-home "$(focus)"
echo ==== CRASHES; adb logcat -d -b crash | tail -60
echo ==== ERRORS; adb logcat -d '*:E' | grep -i -E 'metrolist|playback|innertube|ExoPlayer' | tail -40 | cut -c1-300
