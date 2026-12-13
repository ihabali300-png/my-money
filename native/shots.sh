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
for s in addfood receipt; do
  adb shell am force-stop com.ihab.money; adb shell am start -n com.ihab.money/.MainActivity --es screen $s; sleep 6
  adb exec-out screencap -p > shots/30-$s.png
  if [ $s = addfood ]; then
    python3 native/tap.py "~القسم" "~أكل وشرب" sleep:2; adb exec-out screencap -p > shots/31-cat-items.png
    python3 native/tap.py "برجر" sleep:2; adb exec-out screencap -p > shots/32-picked.png
  fi
  adb shell input keyevent BACK; sleep 2
done
adb shell am start -n com.ihab.money/.MainActivity --es screen home; sleep 2
adb logcat -d -s AndroidRuntime:E > shots/crash.txt || true
# --- interaction test: add an expense with the keypad ---
adb shell am start -n com.ihab.money/.MainActivity --es screen home; sleep 2
adb shell am start -n com.ihab.money/.MainActivity --es screen add; sleep 3
python3 native/tap.py 4 2 "~أكل وشرب"
adb exec-out screencap -p > shots/20-add-filled.png
python3 native/tap.py "~سجّل" sleep:2
adb exec-out screencap -p > shots/21-after-save.png
# --- share a bank SMS into the app ---
adb shell am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "'شراء عبر نقاط البيع مبلغ: SAR 33.50 لدى: KUDU TABUK'" -n com.ihab.money/.MainActivity; sleep 4
adb exec-out screencap -p > shots/22-shared-sms.png
adb shell input keyevent BACK; sleep 1
for t in lime light navy; do :; done
adb logcat -d -s AndroidRuntime:E > shots/crash.txt || true
