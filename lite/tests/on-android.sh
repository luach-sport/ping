#!/usr/bin/env bash
# On a running Android 4.4 (emulator or phone): the mesh tests, then the app itself with pictures of its screens.
# bash lite/tests/on-android.sh app.apk folder-of-compiled-tests folder-for-pictures
set -uo pipefail
APK="$1"; TESTS="$2"; SHOTS="$3"
BT="$(ls -d "$ANDROID_HOME"/build-tools/*/ | sort -V | tail -1)"
ID=com.luachsport.ping.lite
mkdir -p "$SHOTS"
BAD=0

echo "== mesh tests on Android's own Java and encryption"
W="$(mktemp -d)"
"$BT/d8" --min-api 19 --lib "$ANDROID_HOME/platforms/android-19/android.jar" --output "$W/tests.jar" $(find "$TESTS" -name '*.class')
adb push "$W/tests.jar" /data/local/tmp/tests.jar
one() { # class, minutes
  timeout "$2"m adb shell "cd /data/local/tmp; mkdir -p /data/local/tmp/tmp; ANDROID_DATA=/data/local/tmp TMPDIR=/data/local/tmp/tmp dalvikvm -Xmx256m -Djava.io.tmpdir=/data/local/tmp/tmp -cp /data/local/tmp/tests.jar com.luachsport.ping.$1" > "$SHOTS/$1.txt" 2>&1
  tail -5 "$SHOTS/$1.txt"; grep -E "✗|Exception|Error" "$SHOTS/$1.txt" | head -10
  grep -q " 0 נכשלו" "$SHOTS/$1.txt" || { echo "::warning::$1 did not pass on 4.4"; BAD=1; }
}
adb shell "mkdir -p /data/local/tmp/dalvik-cache"
one LiteTests 6
one PingTests 12

echo "== the app"
adb install -r "$APK"
adb logcat -c
shot() { sleep "${2:-2}"; adb exec-out screencap -p > "$SHOTS/$1.png" 2>/dev/null; [ -s "$SHOTS/$1.png" ] && head -c4 "$SHOTS/$1.png" | grep -q PNG || { adb shell screencap -p /data/local/tmp/s.png; adb pull /data/local/tmp/s.png "$SHOTS/$1.png" >/dev/null; }; }
key() { for k in "$@"; do adb shell input keyevent "$k"; sleep .4; done; }
adb shell am start -W -n $ID/com.luachsport.ping.MainActivity
shot 01-welcome 12
key 20 20
shot 02-arrows
key 23 # OK on the second button: a new network
shot 03-new-network
adb shell input text "Yeshiva"
key 20
adb shell input text "Yossi"
shot 04-typed
key 20 20 23 # the next field, the button, OK
shot 05-made 12
key 20 20
shot 06-arrows
key 23
shot 07-pressed 3
tap() { adb shell input tap "$1" "$2"; }
key 20 23 # "to the chats"
shot 08-chats 3
tap 168 303; shot 09-info
tap 120 303; shot 10-status
tap 72 303; shot 11-people
tap 24 303; shot 12-settings
tap 216 303; shot 13-chats
tap 150 250; shot 14-chat 3
tap 130 295; sleep 1
adb shell input text "Shalom"
shot 15-writing
key 20 20 20 23 # the arrow to "send", OK
shot 16-sent 3
key 4
shot 17-list
key 82
shot 17b-menu-key
key 4
adb shell am force-stop $ID
adb shell am start -W -n $ID/com.luachsport.ping.MainActivity
shot 18-again 8
adb shell dumpsys activity services $ID > "$SHOTS/service.txt"
adb logcat -d -v time > "$SHOTS/logcat.txt"
if grep -E "FATAL EXCEPTION" -A12 "$SHOTS/logcat.txt" | grep -B2 -A12 "luachsport"; then echo "::error::the app crashed"; BAD=1; fi
grep -iE "Web Console|chromium.*(error|uncaught)|Ping *\(" "$SHOTS/logcat.txt" | head -30
exit $BAD
