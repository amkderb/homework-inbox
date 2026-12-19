#!/usr/bin/env bash
set -u
OUT=gauntlet-out
mkdir -p "$OUT"
APK=$(ls apk/*.apk 2>/dev/null | head -n 1)
if [ -z "$APK" ]; then echo "NO APK FOUND"; exit 1; fi
echo "APK: $APK"

# The Gauntlet must never touch Ace's real sync key. It runs the app on its own
# key (gauntlet-test) and wipes every row that key ever wrote, before and after.
SYNC_KEY=gauntlet-test
SB_URL="https://wwomsattpwhyddvweutj.supabase.co"
SB_KEY="sb_publishable_MyAImVTkCJxN6d0EsT3w3g_A9vxtc-V"
cleanup_test_rows() {
  curl -s -o /dev/null -X DELETE \
    "$SB_URL/rest/v1/homework_tasks?sync_key=eq.$SYNC_KEY" \
    -H "apikey: $SB_KEY" -H "Authorization: Bearer $SB_KEY" || true
}
trap cleanup_test_rows EXIT INT TERM
cleanup_test_rows

dump() {
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb exec-out cat /sdcard/ui.xml > "$OUT/$1" 2>/dev/null || true
}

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

# Point the freshly installed app at the gauntlet-test sync key before it ever
# opens, so its first auto-sync never writes test tasks onto Ace's ace-homework key.
cat > /tmp/homework_prefs.xml <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="sync_code">gauntlet-test</string>
</map>
XML
adb push /tmp/homework_prefs.xml /data/local/tmp/homework_prefs.xml >/dev/null || { echo "SYNC KEY: could not push prefs"; exit 1; }
adb shell "run-as com.ace.homeworkinbox mkdir -p shared_prefs" || { echo "SYNC KEY: could not reach app prefs"; exit 1; }
adb shell "run-as com.ace.homeworkinbox cp /data/local/tmp/homework_prefs.xml shared_prefs/homework_prefs.xml" || { echo "SYNC KEY: could not write prefs"; exit 1; }
if ! adb shell "run-as com.ace.homeworkinbox cat shared_prefs/homework_prefs.xml" | grep -q 'gauntlet-test'; then
  echo "SYNC KEY: gauntlet-test not set, refusing to run against ace-homework"
  exit 1
fi
echo "SYNC KEY OK: gauntlet-test"

adb logcat -c
adb shell am start -W -n com.ace.homeworkinbox/.MainActivity
sleep 8

# Dismiss a launcher "isn't responding" dialog if the emulator shows one over the app
dismiss_anr() {
  adb shell rm -f /sdcard/anr.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/anr.xml >/dev/null 2>&1 || true
  if adb exec-out cat /sdcard/anr.xml 2>/dev/null | grep -q "isn.t responding"; then
    echo "ANR dialog found, tapping Wait"
    python3 .github/scripts/tap.py text "Wait" || true
    sleep 2
  fi
}
dismiss_anr
adb exec-out screencap -p > "$OUT/01-home.png"
dump ui-01-home.xml
dismiss_anr
if ! grep -q 'text="Priority"' "$OUT/ui-01-home.xml" || ! grep -q 'text="Subject"' "$OUT/ui-01-home.xml"; then
  echo "SORT: sort chips not found"
  grep -o 'text="[^"]*"' "$OUT/ui-01-home.xml" | head -n 40
  exit 1
fi
echo "SORT CHIPS OK"

# Open the add sheet
python3 .github/scripts/tap.py text "Add task" || echo "add button not found"
sleep 2
adb exec-out screencap -p > "$OUT/02-add-sheet.png"
dump ui-02-add-sheet.xml

# Focus the title field and type a task with a date phrase (verify it landed, retry if not)
python3 .github/scripts/tap.py class android.widget.EditText || echo "title field not found"
sleep 2
typed=0
for attempt in 1 2 3; do
  adb shell input text "Maths%sworkbook"
  sleep 0.5
  adb shell input text "%spage%s42"
  sleep 0.5
  adb shell input text "%sdue%stomorrow"
  sleep 1.5
  dump ui-03-typed.xml
  if grep -q 'Maths workbook page 42 due tomorrow' "$OUT/ui-03-typed.xml"; then typed=1; break; fi
  echo "TYPE retry $attempt"
  python3 .github/scripts/tap.py class android.widget.EditText || true
  sleep 1
done
if [ "$typed" != "1" ]; then
  echo "TYPING FAILED"
  grep -o 'text="[^"]*"' "$OUT/ui-03-typed.xml" | head -n 40
  exit 1
fi
echo "TYPING OK"
adb exec-out screencap -p > "$OUT/03-typed.png"

# Close the keyboard so the chips under it can be tapped
adb shell input keyevent 4 || true
sleep 1

# Pick a repeat rule
python3 .github/scripts/tap.py text "Daily" || echo "repeat chip not found"
sleep 1

# Scroll to the checklist section and add a step
adb shell input swipe 360 1050 360 420 350 || true
sleep 1
python3 .github/scripts/tap.py text "Checklist step" || echo "checklist field not found"
sleep 1
adb shell input text "Zzstep"
sleep 0.5
adb shell input keyevent 4 || true
sleep 1
python3 .github/scripts/tap.py text "Add step" || echo "add step chip not found"
sleep 1
adb exec-out screencap -p > "$OUT/03b-checklist-typed.png"
dump ui-03b-checklist-typed.xml

# Save
python3 .github/scripts/tap.py text "Save task" || echo "save button not found"
sleep 2
adb exec-out screencap -p > "$OUT/04-added.png"
dump ui-04-added.xml

# The typed date phrase must have been detected and stripped from the title
if ! grep -q 'text="Maths workbook page 42"' "$OUT/ui-04-added.xml"; then
  echo "LIVE DATE: cleaned title not found"
  grep -o 'text="[^"]*"' "$OUT/ui-04-added.xml" | head -n 60
  exit 1
fi
if grep -qi 'text="[^"]*due tomorrow[^"]*"' "$OUT/ui-04-added.xml"; then
  echo "LIVE DATE: date phrase still in the title"
  exit 1
fi
echo "LIVE DATE OK"
if ! grep -q "Daily" "$OUT/ui-04-added.xml"; then
  echo "REPEAT: repeat badge not shown"
  grep -o 'text="[^"]*"' "$OUT/ui-04-added.xml" | head -n 60
  exit 1
fi
echo "REPEAT BADGE OK"
if ! grep -q 'text="0 of 1 steps done"' "$OUT/ui-04-added.xml"; then
  echo "CHECKLIST: progress line not found"
  grep -o 'text="[^"]*"' "$OUT/ui-04-added.xml" | head -n 80
  exit 1
fi
if ! grep -q 'text="Zzstep"' "$OUT/ui-04-added.xml"; then
  echo "CHECKLIST: step text not found"
  grep -o 'text="[^"]*"' "$OUT/ui-04-added.xml" | head -n 80
  exit 1
fi
echo "CHECKLIST ADDED OK"

# Tick the step on the card
python3 .github/scripts/tap.py text "Zzstep" || echo "step row not found"
sleep 1.5
adb exec-out screencap -p > "$OUT/04b-step-ticked.png"
dump ui-04b-step-ticked.xml
if ! grep -q 'text="1 of 1 steps done"' "$OUT/ui-04b-step-ticked.xml"; then
  echo "CHECKLIST: step tick did not update"
  grep -o 'text="[^"]*"' "$OUT/ui-04b-step-ticked.xml" | head -n 80
  exit 1
fi
echo "CHECKLIST TICK OK"
if ! grep -q 'text="All steps done"' "$OUT/ui-04b-step-ticked.xml"; then
  echo "CHECKLIST: All steps done message missing"
  grep -o 'text="[^"]*"' "$OUT/ui-04b-step-ticked.xml" | head -n 80
  exit 1
fi
echo "ALL STEPS DONE MESSAGE OK"

# Long-press the task for the Quick actions menu
python3 .github/scripts/tap.py longpress text "Maths workbook page 42" || echo "longpress failed"
sleep 2
adb exec-out screencap -p > "$OUT/04c-quick-menu.png"
dump ui-04c-quick-menu.xml
if ! grep -q 'text="Quick actions"' "$OUT/ui-04c-quick-menu.xml"; then
  echo "QUICK MENU: menu did not open"
  grep -o 'text="[^"]*"' "$OUT/ui-04c-quick-menu.xml" | head -n 60
  exit 1
fi
echo "QUICK MENU OK"
adb shell input keyevent 4
sleep 1

# Tick it done
python3 .github/scripts/tap.py text "Mark done" || echo "mark done not found"
sleep 0.4
adb exec-out screencap -p > "$OUT/05-ticked.png"
sleep 2
adb exec-out screencap -p > "$OUT/06-after-tick.png"
dump ui-06-after-tick.xml

# A repeating task must spawn the next copy when ticked done
if ! grep -q 'text="Maths workbook page 42"' "$OUT/ui-06-after-tick.xml"; then
  echo "REPEAT: next copy missing after tick"
  grep -o 'text="[^"]*"' "$OUT/ui-06-after-tick.xml" | head -n 60
  exit 1
fi
echo "REPEAT NEXT COPY OK"

# Look around: Settings tab, Today tab, back to Inbox
python3 .github/scripts/tap.py text "Settings tab" || echo "settings tab not found"
sleep 2
adb exec-out screencap -p > "$OUT/07-settings.png"
dump ui-07-settings.xml
if ! grep -q 'text="gauntlet-test"' "$OUT/ui-07-settings.xml"; then
  echo "SYNC KEY: settings does not show gauntlet-test"
  grep -o 'text="[^"]*"' "$OUT/ui-07-settings.xml" | head -n 40
  exit 1
fi
echo "SYNC SCREEN KEY OK: gauntlet-test"
python3 .github/scripts/tap.py text "Sync now" || echo "sync now not found"
sleep 5
adb exec-out screencap -p > "$OUT/10-settings-synced.png"
dump ui-10-settings-synced.xml

if grep -q "401" "$OUT/ui-10-settings-synced.xml"; then
  echo "SYNC 401 FOUND"
  grep -o 'text="[^"]*"' "$OUT/ui-10-settings-synced.xml" | head -n 40
  exit 1
fi
if grep -q "Sync failed" "$OUT/ui-10-settings-synced.xml"; then
  echo "SYNC FAILED"
  grep -o 'text="[^"]*"' "$OUT/ui-10-settings-synced.xml" | head -n 40
  exit 1
fi
if ! grep -q 'text="Synced:' "$OUT/ui-10-settings-synced.xml"; then
  echo "SYNC STATUS MISSING"
  grep -o 'text="[^"]*"' "$OUT/ui-10-settings-synced.xml" | head -n 40
  exit 1
fi
echo "SYNC OK: $(grep -o 'text="Synced:[^"]*"' "$OUT/ui-10-settings-synced.xml" | head -n 1)"

python3 .github/scripts/tap.py text "Today tab" || echo "today tab not found"
sleep 2
adb exec-out screencap -p > "$OUT/08-today.png"
dump ui-08-today.xml
python3 .github/scripts/tap.py text "Inbox tab" || echo "inbox tab not found"
sleep 2
adb exec-out screencap -p > "$OUT/09-inbox-again.png"
dump ui-09-inbox-again.xml

# App shortcuts: Today and New task deep links
adb shell am start -a android.intent.action.VIEW -n com.ace.homeworkinbox/.MainActivity --es shortcut today
sleep 3
adb exec-out screencap -p > "$OUT/11-shortcut-today.png"
dump ui-11-shortcut-today.xml
if ! grep -q 'text="This week"' "$OUT/ui-11-shortcut-today.xml"; then
  echo "SHORTCUT: today screen did not open"
  grep -o 'text="[^"]*"' "$OUT/ui-11-shortcut-today.xml" | head -n 40
  exit 1
fi
echo "SHORTCUT TODAY OK"
adb shell am start -a android.intent.action.VIEW -n com.ace.homeworkinbox/.MainActivity --es shortcut new_task
sleep 3
adb exec-out screencap -p > "$OUT/12-shortcut-new-task.png"
dump ui-12-shortcut-new-task.xml
if ! grep -q 'text="New task"' "$OUT/ui-12-shortcut-new-task.xml"; then
  echo "SHORTCUT: new task sheet did not open"
  grep -o 'text="[^"]*"' "$OUT/ui-12-shortcut-new-task.xml" | head -n 40
  exit 1
fi
echo "SHORTCUT NEW TASK OK"
adb shell input keyevent 4
sleep 1

adb logcat -d > "$OUT/logcat.txt"
if grep -E "FATAL EXCEPTION|AndroidRuntime: FATAL" "$OUT/logcat.txt" >/dev/null; then
  echo "CRASH FOUND IN LOGCAT"
  grep -A 25 -E "FATAL EXCEPTION|AndroidRuntime: FATAL" "$OUT/logcat.txt" | head -n 80
  exit 1
fi
PID=$(adb shell pidof com.ace.homeworkinbox || true)
echo "PID=$PID"
if [ -z "$PID" ]; then echo "APP NOT RUNNING AT END"; exit 1; fi
# Remove every row the test key wrote so nothing lingers in Supabase
cleanup_test_rows
ls -la "$OUT"
echo "GAUNTLET PASSED"
