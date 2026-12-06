#!/bin/bash
set -x
mkdir -p shots
adb install -r Felousy.apk
adb shell pm grant com.ihab.money android.permission.POST_NOTIFICATIONS || true
adb shell am start -n com.ihab.money/.MainActivity --ez demo true --es screen home
sleep 12
adb exec-out screencap -p > shots/01-home.png
adb shell input swipe 540 1800 540 600 400; sleep 2
adb exec-out screencap -p > shots/02-home-scrolled.png
adb shell input swipe 540 1800 540 600 400; sleep 2
adb exec-out screencap -p > shots/03-home-bottom.png
i=4
for s in analysis egypt budget log settings; do
  adb shell am start -n com.ihab.money/.MainActivity --es screen $s; sleep 4
  adb exec-out screencap -p > shots/0$i-$s.png; i=$((i+1))
done
for s in add lib ach buy; do
  adb shell am start -n com.ihab.money/.MainActivity --es screen home; sleep 2
  adb shell am start -n com.ihab.money/.MainActivity --es screen $s; sleep 4
  adb exec-out screencap -p > shots/1$i-$s.png; i=$((i+1))
  adb shell input keyevent BACK; sleep 2
done
adb logcat -d -s AndroidRuntime:E > shots/crash.txt || true
