#!/usr/bin/env bash
set -u
OUT=gauntlet-out
mkdir -p "$OUT"
APK=$(ls apk/*.apk 2>/dev/null | head -n 1)
if [ -z "$APK" ]; then echo "NO APK FOUND"; exit 1; fi
echo "APK: $APK"

adb wait-for-device
sleep 8
adb shell settings put global window_animation_scale 0 || true
adb shell settings put global transition_animation_scale 0 || true
adb shell settings put global animator_duration_scale 0 || true
adb shell input keyevent 82 || true
adb shell wm dismiss-keyguard || true
adb uninstall com.ace.homeworkinbox >/dev/null 2>&1 || true
adb install -r "$APK" || { echo "INSTALL FAILED"; exit 1; }
adb shell pm grant com.ace.homeworkinbox android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb logcat -c
adb shell am start -W -n com.ace.homeworkinbox/.MainActivity
sleep 6
adb exec-out screencap -p > "$OUT/01-home.png"
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
adb exec-out cat /sdcard/ui.xml > "$OUT/ui-01-home.xml" 2>/dev/null || true

# Open the add sheet
python3 .github/scripts/tap.py text "Add task" || echo "add button not found"
sleep 2
adb exec-out screencap -p > "$OUT/02-add-sheet.png"
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
adb exec-out cat /sdcard/ui.xml > "$OUT/ui-02-add-sheet.xml" 2>/dev/null || true

# Focus the title field and type a task with a date phrase
python3 .github/scripts/tap.py class android.widget.EditText || echo "title field not found"
sleep 1
adb shell input text "Maths%sworkbook"
sleep 0.5
adb shell input text "%spage%s42"
sleep 0.5
adb shell input text "%sdue%stomorrow"
sleep 1
adb exec-out screencap -p > "$OUT/03-typed.png"

# Save
python3 .github/scripts/tap.py text "Save task" || echo "save button not found"
sleep 2
adb exec-out screencap -p > "$OUT/04-added.png"
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
adb exec-out cat /sdcard/ui.xml > "$OUT/ui-04-added.xml" 2>/dev/null || true

# Tick it done
python3 .github/scripts/tap.py text "Mark done" || echo "mark done not found"
sleep 0.4
adb exec-out screencap -p > "$OUT/05-ticked.png"
sleep 2
adb exec-out screencap -p > "$OUT/06-after-tick.png"

# Look around: Settings tab, Today tab, back to Inbox
python3 .github/scripts/tap.py text "Settings tab" || echo "settings tab not found"
sleep 2
adb exec-out screencap -p > "$OUT/07-settings.png"
python3 .github/scripts/tap.py text "Today tab" || echo "today tab not found"
sleep 2
adb exec-out screencap -p > "$OUT/08-today.png"
python3 .github/scripts/tap.py text "Inbox tab" || echo "inbox tab not found"
sleep 2
adb exec-out screencap -p > "$OUT/09-inbox-again.png"

adb logcat -d > "$OUT/logcat.txt"
if grep -E "FATAL EXCEPTION|AndroidRuntime: FATAL" "$OUT/logcat.txt" >/dev/null; then
  echo "CRASH FOUND IN LOGCAT"
  grep -A 25 -E "FATAL EXCEPTION|AndroidRuntime: FATAL" "$OUT/logcat.txt" | head -n 80
  exit 1
fi
PID=$(adb shell pidof com.ace.homeworkinbox || true)
echo "PID=$PID"
if [ -z "$PID" ]; then echo "APP NOT RUNNING AT END"; exit 1; fi
ls -la "$OUT"
echo "GAUNTLET PASSED"
