#!/usr/bin/env bash
# Temporary: starts the virtual device(s) and runs one set of checks.
JOB=$1
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules > /dev/null
sudo udevadm control --reload-rules; sudo udevadm trigger --name-match=kvm
(sudo apt-get update -q; sudo apt-get install -y -q ffmpeg) > /tmp/apt.log 2>&1 || tail -3 /tmp/apt.log
python3 -m venv /tmp/v; /tmp/v/bin/pip install -q uiautomator2 pillow numpy 2>&1 | tail -2
T=$(curl -sI https://github.com/Genymobile/scrcpy/releases/latest | tr -d '\r' | sed -n 's/^[Ll]ocation:.*tag\///p')
mkdir -p /tmp/scrcpy; curl -fsSL "https://github.com/Genymobile/scrcpy/releases/download/$T/scrcpy-linux-x86_64-$T.tar.gz" | tar xz -C /tmp/scrcpy --strip-components=1; echo "SCRCPY $T"
SM=$(ls $ANDROID_HOME/cmdline-tools/*/bin/sdkmanager | tail -1); BIN=$(dirname $SM)
yes | $SM --licenses > /dev/null
IMG='system-images;android-36;google_apis;x86_64'; [[ $JOB = jam || $JOB = together || $JOB = mic ]] && IMG='system-images;android-36;default;x86_64'
$SM emulator platform-tools "$IMG" > /tmp/sm.log 2>&1 || tail -5 /tmp/sm.log
export ANDROID_AVD_HOME=$PWD/avd PATH=$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH; mkdir -p $ANDROID_AVD_HOME
emulator -version | head -1
D=pixel_7; [ $JOB = tablet ] && D=pixel_tablet
CORES=4; MEM=4096; [[ $JOB = jam || $JOB = together || $JOB = mic ]] && CORES=2 && MEM=3072
boot() { # name port
  echo no | $BIN/avdmanager create avd -n $1 -k "$IMG" -d $D --force > /dev/null 2>&1
  sed -i 's/^hw.keyboard.*/hw.keyboard=yes/' $ANDROID_AVD_HOME/$1.avd/config.ini
  nohup emulator -avd $1 -port $2 -no-window -audio none -no-boot-anim -no-snapshot -wipe-data -gpu swangle_indirect -memory $MEM -cores $CORES > /tmp/$1.log 2>&1 &
}
ready() { for w in $(seq 70); do sleep 5; [ "$(timeout 10 adb -s $1 shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" = 1 ] && { echo "BOOTED $1 ${w}"; return; }; done; echo "NO BOOT $1"; tail -20 /tmp/a.log; }
adb start-server; boot a 5554; [[ $JOB = jam || $JOB = together || $JOB = mic ]] && { sleep 5; boot b 5556; ready emulator-5556; }; ready emulator-5554
for s in $(adb devices | grep -o '^emulator-[0-9]*'); do
  adb -s $s shell 'settings put global hide_error_dialogs 1'
  if [ $JOB = tablet ]; then adb -s $s shell 'wm size 1280x800; wm density 160'; else adb -s $s shell 'wm size 720x1600; wm density 280'; fi
done
sleep 40
cd .github/phone-check; timeout 2100 /tmp/v/bin/python run.py $JOB "$GITHUB_WORKSPACE/apk/auxly.apk"
echo "EXIT $?"; tail -5 /tmp/a.log
exit 0
