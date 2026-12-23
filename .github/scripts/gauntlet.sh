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
HER_KEY=gher
cleanup_test_rows() {
  curl -s -o /dev/null -X DELETE \
    "$SB_URL/rest/v1/homework_tasks?sync_key=eq.$SYNC_KEY" \
    -H "apikey: $SB_KEY" -H "Authorization: Bearer $SB_KEY" || true
  curl -s -o /dev/null -X DELETE \
    "$SB_URL/rest/v1/homework_done?user_key=eq.$HER_KEY" \
    -H "apikey: $SB_KEY" -H "Authorization: Bearer $SB_KEY" || true
  curl -s -o /dev/null -X DELETE \
    "$SB_URL/rest/v1/homework_done?user_key=eq.$SYNC_KEY" \
    -H "apikey: $SB_KEY" -H "Authorization: Bearer $SB_KEY" || true
}
on_exit() {
  rc=$?
  if [ "$rc" != "0" ]; then
    adb logcat -d > "$OUT/logcat-fail.txt" 2>/dev/null || true
    adb shell dumpsys window > "$OUT/window-fail.txt" 2>/dev/null || true
  fi
  cleanup_test_rows
}
trap on_exit EXIT INT TERM
cleanup_test_rows

is_app_foreground() {
  adb shell dumpsys window 2>/dev/null | grep -q "mCurrentFocus=.*com.ace.homeworkinbox" && return 0
  adb shell dumpsys activity activities 2>/dev/null | grep -q "mResumedActivity.*com.ace.homeworkinbox" && return 0
  return 1
}

# The emulator launcher sometimes restarts and covers the app; bring it back.
rescue_app() {
  if ! is_app_foreground; then
    echo "APP NOT FOREGROUND, bringing it back"
    adb shell am start -n com.ace.homeworkinbox/.MainActivity >/dev/null 2>&1 || true
    sleep 2
  fi
}

dump() {
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb exec-out cat /sdcard/ui.xml > "$OUT/$1" 2>/dev/null || true
}

# Exact text of the first EditText (the title field in the add sheet)
field_text() {
  python3 - "$1" <<'PY'
import sys, xml.etree.ElementTree as ET
txt = ""
try:
    root = ET.parse(sys.argv[1]).getroot()
    for n in root.iter("node"):
        if n.attrib.get("class") == "android.widget.EditText":
            txt = n.attrib.get("text", "")
            break
except Exception:
    pass
print(txt)
PY
}

# Exact text of the EditText carrying the given content-desc
field_text_desc() {
  python3 - "$1" "$2" <<'PY'
import sys, xml.etree.ElementTree as ET
txt = ""
want = sys.argv[2]
try:
    root = ET.parse(sys.argv[1]).getroot()
    for n in root.iter("node"):
        if n.attrib.get("class") == "android.widget.EditText" and want in n.attrib.get("content-desc", ""):
            txt = n.attrib.get("text", "")
            break
except Exception:
    pass
print(txt)
PY
}

# Tap the last node whose exact text is the target (menu rows, not card descs)
tap_exact_text() {
  python3 - "$1" <<'PY'
import re, subprocess, sys, time, xml.etree.ElementTree as ET
target = sys.argv[1]
for attempt in range(3):
    subprocess.run(["adb", "shell", "rm", "-f", "/sdcard/ui.xml"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/ui.xml"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    xml = subprocess.run(["adb", "exec-out", "cat", "/sdcard/ui.xml"], capture_output=True, text=True).stdout
    try:
        root = ET.fromstring(xml)
    except Exception:
        time.sleep(1)
        continue
    hit = None
    for n in root.iter("node"):
        if n.attrib.get("text", "") == target and n.attrib.get("content-desc", "") == "":
            hit = n
    if hit is not None:
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", hit.attrib.get("bounds", ""))
        if m:
            x = (int(m.group(1)) + int(m.group(3))) // 2
            y = (int(m.group(2)) + int(m.group(4))) // 2
            subprocess.run(["adb", "shell", "input", "tap", str(x), str(y)], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            print("TAPPED EXACT", target, "at", x, y)
            sys.exit(0)
    time.sleep(1)
print("NOT FOUND EXACT", target)
sys.exit(1)
PY
}

# True when some visible text on screen still contains the date phrase.
# The Quick add field's own hint ("Quick add: Maths page 42 due tomorrow") is skipped.
has_title_phrase() {
  python3 - "$1" "$2" <<'PY2'
import sys, xml.etree.ElementTree as ET
xml_path, phrase = sys.argv[1], sys.argv[2].lower()
found = False
try:
    root = ET.parse(xml_path).getroot()
    for n in root.iter("node"):
        t = n.attrib.get("text", "")
        if phrase in t.lower() and not t.startswith("Quick add:"):
            found = True
            break
except Exception:
    pass
sys.exit(0 if found else 1)
PY2
}

# True when some EditText has keyboard focus
field_focused() {
  python3 - "$1" <<'PY'
import sys, xml.etree.ElementTree as ET
ok = False
try:
    root = ET.parse(sys.argv[1]).getroot()
    for n in root.iter("node"):
        if n.attrib.get("class") == "android.widget.EditText" and n.attrib.get("focused") == "true":
            ok = True
            break
except Exception:
    pass
sys.exit(0 if ok else 1)
PY
}

adb wait-for-device
sleep 8
adb shell settings put global window_animation_scale 0 || true
adb shell settings put global transition_animation_scale 0 || true
adb shell settings put global animator_duration_scale 0 || true
# Keep the emulator launcher's "isn't responding" dialog from covering the app
adb shell settings put global hide_error_dialogs 1 || true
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
    <string name="profile_key">ace</string>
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

# The AOSP launcher ANRs on this emulator and pops over the app; disable it for the run
adb shell pm disable-user --user 0 com.android.launcher3 >/dev/null 2>&1 || true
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

# Quick add: one line on the home screen parses the date and adds straight away
qfield=0
for attempt in 1 2 3; do
  dismiss_anr
  if python3 .github/scripts/tap.py text "Quick add field"; then qfield=1; break; fi
  sleep 1
done
if [ "$qfield" != "1" ]; then echo "QUICK ADD: field not found"; exit 1; fi
qfocused=0
for i in $(seq 1 10); do
  dump ui-01b-quick-focus.xml
  if field_focused "$OUT/ui-01b-quick-focus.xml" && adb shell dumpsys input_method | grep -q "mInputShown=true"; then qfocused=1; break; fi
  sleep 1
done
if [ "$qfocused" != "1" ]; then
  echo "QUICK ADD: keyboard did not open, tapping again"
  adb shell input keyevent 4 || true
  sleep 1
  python3 .github/scripts/tap.py text "Quick add field" || true
  sleep 3
fi
qtyped=0
for attempt in 1 2 3 4; do
  if [ "$attempt" != "1" ]; then
    echo "QUICK TYPE retry $attempt"
    python3 .github/scripts/tap.py text "Quick add field" || true
    sleep 1
    adb shell input keycombination 113 29 >/dev/null 2>&1 || true
    sleep 0.4
    adb shell "for i in \$(seq 1 70); do input keyevent 67; done" >/dev/null 2>&1 || true
    sleep 0.4
  fi
  for part in "Science%sposter" "%sdue%stomorrow"; do
    adb shell input text "$part"
    sleep 0.7
  done
  sleep 1.0
  dump ui-01b-quick-typed.xml
  got=$(field_text "$OUT/ui-01b-quick-typed.xml")
  if [ "$got" = "Science poster due tomorrow" ]; then qtyped=1; break; fi
  echo "QUICK TYPE got: $got"
done
if [ "$qtyped" != "1" ]; then echo "QUICK ADD: typing failed"; exit 1; fi
adb exec-out screencap -p > "$OUT/01b-quick-typed.png"
python3 .github/scripts/tap.py text "Quick add task" || echo "quick add button not found"
sleep 2
if adb shell dumpsys input_method | grep -q "mInputShown=true"; then adb shell input keyevent 4 || true; fi
sleep 1
adb exec-out screencap -p > "$OUT/01c-quick-added.png"
dump ui-01c-quick-added.xml
if ! grep -q 'text="Science poster"' "$OUT/ui-01c-quick-added.xml"; then
  echo "QUICK ADD: task not added"
  grep -o 'text="[^"]*"' "$OUT/ui-01c-quick-added.xml" | head -n 60
  exit 1
fi
if has_title_phrase "$OUT/ui-01c-quick-added.xml" "due tomorrow"; then
  echo "QUICK ADD: date phrase still in title"
  exit 1
fi
echo "QUICK ADD OK"

# Open the add sheet (retry if a slow start swallowed the tap)
sheet=0
for attempt in 1 2 3; do
  dismiss_anr
  python3 .github/scripts/tap.py text "Add task" || echo "add button not found"
  sleep 2
  dismiss_anr
  adb exec-out screencap -p > "$OUT/02-add-sheet.png"
  dump ui-02-add-sheet.xml
  if grep -q 'text="Save task"' "$OUT/ui-02-add-sheet.xml"; then sheet=1; break; fi
  echo "ADD SHEET retry $attempt"
done
if [ "$sheet" != "1" ]; then
  echo "ADD SHEET: did not open"
  grep -o 'text="[^"]*"' "$OUT/ui-02-add-sheet.xml" | head -n 40
  exit 1
fi
echo "ADD SHEET OK"

# Focus the title field. The emulator IME sometimes swallows the first
# characters while it is still opening, so wait for the field to have focus
# and the keyboard to be up, clear the field, type in short chunks and check
# the field's exact text before trying again.
title_tapped=0
for attempt in 1 2 3; do
  if python3 .github/scripts/tap.py class android.widget.EditText; then title_tapped=1; break; fi
  sleep 1
done
if [ "$title_tapped" != "1" ]; then echo "TITLE FIELD: not found"; exit 1; fi
focused=0
for i in $(seq 1 10); do
  dump ui-03-focus.xml
  if field_focused "$OUT/ui-03-focus.xml" && adb shell dumpsys input_method | grep -q "mInputShown=true"; then focused=1; break; fi
  sleep 1
done
if [ "$focused" != "1" ]; then
  echo "TITLE FIELD: keyboard did not open"
  adb shell input keyevent 4 || true
  sleep 1
  python3 .github/scripts/tap.py class android.widget.EditText || true
  sleep 3
fi
clear_title() {
  adb shell input keycombination 113 29 >/dev/null 2>&1 || true
  sleep 0.4
  adb shell input keyevent 67 >/dev/null 2>&1 || true
  sleep 0.4
  dump ui-03-clear.xml
  local cur
  cur=$(field_text "$OUT/ui-03-clear.xml")
  if [ -n "$cur" ]; then
    adb shell input keyevent 123 >/dev/null 2>&1 || true
    adb shell "for i in \$(seq 1 70); do input keyevent 67; done" >/dev/null 2>&1 || true
  fi
  sleep 0.4
}
typed=0
for attempt in 1 2 3 4; do
  if [ "$attempt" != "1" ]; then
    echo "TYPE retry $attempt"
    python3 .github/scripts/tap.py class android.widget.EditText || true
    sleep 1
    clear_title
  fi
  for part in "Maths%sworkbook" "%spage%s42" "%sdue%stomorrow"; do
    adb shell input text "$part"
    sleep 0.7
  done
  sleep 1.2
  dump ui-03-typed.xml
  got=$(field_text "$OUT/ui-03-typed.xml")
  if [ "$got" = "Maths workbook page 42 due tomorrow" ]; then typed=1; break; fi
  echo "TYPE got: $got"
done
if [ "$typed" != "1" ]; then
  echo "TYPING FAILED"
  grep -o 'text="[^"]*"' "$OUT/ui-03-typed.xml" | head -n 40
  exit 1
fi
echo "TYPING OK"
adb exec-out screencap -p > "$OUT/03-typed.png"

# Close the keyboard so the chips under it can be tapped. Only send Back
# while the keyboard is really up: a stray Back with the IME hidden closes
# the whole add sheet.
if adb shell dumpsys input_method | grep -q "mInputShown=true"; then adb shell input keyevent 4 || true; fi
for i in 1 2 3 4 5; do
adb shell dumpsys input_method | grep -q "mInputShown=true" || break
sleep 1
done
sleep 0.8

# Pick a repeat rule
python3 .github/scripts/tap.py text "Daily" || echo "repeat chip not found"
sleep 1.5

# Scroll to the checklist section and add a step. One fixed swipe could leave
# the field on the very bottom edge (or miss while the sheet is settling), so
# scroll in steps and wait until the field shows up in the UI dump.
check_found=0
for attempt in 1 2 3 4 5 6; do
dump ui-03-scroll.xml
if grep -q 'content-desc="Checklist step"' "$OUT/ui-03-scroll.xml"; then check_found=1; break; fi
adb shell input swipe 60 1850 60 900 320 || true
sleep 1
done
if [ "$check_found" != "1" ]; then
echo "CHECKLIST FIELD: not found after scrolling"
grep -o 'text="[^"]*"' "$OUT/ui-03-scroll.xml" | head -n 60
exit 1
fi
python3 .github/scripts/tap.py text "Checklist step" || { echo "checklist field not found"; exit 1; }
sleep 1
adb shell input text "Zzstep"
sleep 0.5
if adb shell dumpsys input_method | grep -q "mInputShown=true"; then adb shell input keyevent 4 || true; fi
sleep 1
add_found=0
for attempt in 1 2 3 4; do
dump ui-03-scroll2.xml
if grep -q 'text="Add step"' "$OUT/ui-03-scroll2.xml"; then add_found=1; break; fi
adb shell input swipe 60 1850 60 950 320 || true
sleep 1
done
if [ "$add_found" != "1" ]; then
echo "ADD STEP: chip not found after scrolling"
grep -o 'text="[^"]*"' "$OUT/ui-03-scroll2.xml" | head -n 60
exit 1
fi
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
if has_title_phrase "$OUT/ui-04-added.xml" "due tomorrow"; then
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

# Long-press the task for the Quick actions menu (retry if the press did not register)
rescue_app
menu_ok=0
for attempt in 1 2; do
  rescue_app
  python3 .github/scripts/tap.py longpress "Maths workbook page 42" || echo "longpress failed"
  sleep 2
  adb exec-out screencap -p > "$OUT/04c-quick-menu.png"
  dump ui-04c-quick-menu.xml
  if grep -q 'text="Quick actions"' "$OUT/ui-04c-quick-menu.xml"; then menu_ok=1; break; fi
  echo "QUICK MENU retry $attempt"
  adb shell input keyevent 4 >/dev/null 2>&1 || true
  sleep 1
done
if [ "$menu_ok" != "1" ]; then
  echo "QUICK MENU: menu did not open"
  grep -o 'text="[^"]*"' "$OUT/ui-04c-quick-menu.xml" | head -n 60
  exit 1
fi
echo "QUICK MENU OK"

# Focus timer from the quick actions menu
focused_ok=0
for attempt in 1 2; do
  python3 .github/scripts/tap.py text "Focus 25 min" || echo "focus row not found"
  sleep 2
  adb exec-out screencap -p > "$OUT/04d-focus-timer.png"
  dump ui-04d-focus-timer.xml
  if grep -q 'Focus timer' "$OUT/ui-04d-focus-timer.xml" && grep -q 'text="Stop"' "$OUT/ui-04d-focus-timer.xml"; then focused_ok=1; break; fi
  echo "FOCUS TIMER retry $attempt"
  adb shell input keyevent 4 >/dev/null 2>&1 || true
  sleep 1
  rescue_app
  python3 .github/scripts/tap.py longpress text "Maths workbook page 42" || true
  sleep 2
done
if [ "$focused_ok" != "1" ]; then
  echo "FOCUS TIMER: did not start"
  grep -o 'text="[^"]*"' "$OUT/ui-04d-focus-timer.xml" | head -n 60
  exit 1
fi
echo "FOCUS TIMER OK"
python3 .github/scripts/tap.py text "Stop focus" || echo "stop focus not found"
sleep 1

# Tick it done
rescue_app
python3 .github/scripts/tap.py text "Mark done" || echo "mark done not found"
sleep 0.4
adb exec-out screencap -p > "$OUT/05-ticked.png"
# A repeating task must spawn the next copy when ticked done. Wait out the
# "Marked done" snackbar (it can sit over the new card's title) and retry.
copy_ok=0
for attempt in $(seq 1 12); do
  sleep 1
  dump ui-06-after-tick.xml
  if grep -q 'text="Maths workbook page 42"' "$OUT/ui-06-after-tick.xml"; then copy_ok=1; break; fi
done
adb exec-out screencap -p > "$OUT/06-after-tick.png"
if [ "$copy_ok" != "1" ]; then
  echo "REPEAT: next copy missing after tick"
  grep -o 'text="[^"]*"' "$OUT/ui-06-after-tick.xml" | head -n 60
  exit 1
fi
echo "REPEAT NEXT COPY OK"

# Look around: Settings tab, Today tab, back to Inbox
rescue_app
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

# ---- Shared list with a personal checklist key (2.2) ----
# Tick a shared task under a different key and prove the tick lands in
# homework_done only, never in Ace's homework_tasks done column.
kTapped=0
for attempt in 1 2 3; do
  if python3 .github/scripts/tap.py text "Checklist key field"; then kTapped=1; break; fi
  adb shell input swipe 540 600 540 1500 250 || true
  sleep 1
done
if [ "$kTapped" != "1" ]; then
  dump ui-11a-key-top.xml
  echo "KEY FIELD: not found"
  grep -o 'text="[^"]*"' "$OUT/ui-11a-key-top.xml" | head -n 40
  exit 1
fi
for i in $(seq 1 10); do
  if adb shell dumpsys input_method | grep -q "mInputShown=true"; then break; fi
  sleep 1
done
ktyped=0
for attempt in 1 2 3; do
  if [ "$attempt" != "1" ]; then
    python3 .github/scripts/tap.py text "Checklist key field" || true
    sleep 1
  fi
  adb shell input keycombination 113 29 >/dev/null 2>&1 || true
  sleep 0.4
  adb shell input keyevent 67 >/dev/null 2>&1 || true
  sleep 0.4
  if [ "$attempt" != "1" ]; then
    adb shell input keyevent 123 >/dev/null 2>&1 || true
    adb shell "for i in \$(seq 1 24); do input keyevent 67; done" >/dev/null 2>&1 || true
    sleep 0.4
  fi
  adb shell input text "$HER_KEY"
  sleep 1
  dump ui-11c-key-typed.xml
  got=$(field_text_desc "$OUT/ui-11c-key-typed.xml" "Checklist key field")
  if [ "$got" = "$HER_KEY" ] || grep -q "text=\"$HER_KEY\"" "$OUT/ui-11c-key-typed.xml"; then ktyped=1; break; fi
  echo "KEY TYPE got: $got"
done
if [ "$ktyped" != "1" ]; then echo "KEY FIELD: typing failed"; exit 1; fi
if adb shell dumpsys input_method | grep -q "mInputShown=true"; then adb shell input keyevent 4 || true; fi
sleep 1
adb exec-out screencap -p > "$OUT/11d-key-typed.png"
python3 .github/scripts/tap.py text "Save checklist key" || { echo "SAVE KEY: button not found"; exit 1; }
sleep 5
dump ui-11e-key-saved.xml
if ! adb shell "run-as com.ace.homeworkinbox cat shared_prefs/homework_prefs.xml" 2>/dev/null | grep -q ">$HER_KEY<"; then
  echo "KEY SAVE: prefs do not hold $HER_KEY"
  exit 1
fi
echo "CHECKLIST KEY SAVED: $HER_KEY"

# Reopen the app so her key is loaded from a cold start
adb shell am force-stop com.ace.homeworkinbox >/dev/null 2>&1 || true
adb shell am start -W -n com.ace.homeworkinbox/.MainActivity >/dev/null 2>&1 || true
sleep 7
dismiss_anr
adb exec-out screencap -p > "$OUT/11f-her-inbox.png"
dump ui-11f-her-inbox.xml
if ! grep -q 'text="Science poster"' "$OUT/ui-11f-her-inbox.xml"; then
  echo "HER VIEW: Science poster missing from the shared list"
  grep -o 'text="[^"]*"' "$OUT/ui-11f-her-inbox.xml" | head -n 50
  exit 1
fi
echo "HER SHARED LIST OK"

menu_ok2=0
for attempt in 1 2; do
  rescue_app
  python3 .github/scripts/tap.py longpress "Science poster" || echo "longpress Science poster failed"
  sleep 2
  dump ui-11g-her-menu.xml
  if grep -q 'text="Quick actions"' "$OUT/ui-11g-her-menu.xml"; then menu_ok2=1; break; fi
  echo "HER MENU retry $attempt"
  adb shell input keyevent 4 >/dev/null 2>&1 || true
  sleep 1
done
if [ "$menu_ok2" != "1" ]; then echo "HER MENU: did not open"; exit 1; fi
if ! tap_exact_text "Mark done"; then echo "HER TICK: Mark done row not found"; exit 1; fi
sleep 1
adb exec-out screencap -p > "$OUT/11h-her-ticks.png"

# Auto sync pushes her tick; check the status in Settings
python3 .github/scripts/tap.py text "Settings tab" || echo "settings tab not found"
sleep 7
dump ui-11i-her-synced.xml
if ! grep -q 'text="Synced:' "$OUT/ui-11i-her-synced.xml"; then
  echo "HER SYNC: no Synced status"
  grep -o 'text="[^"]*"' "$OUT/ui-11i-her-synced.xml" | head -n 40
  exit 1
fi
echo "HER SYNC OK"

SP_JSON=$(curl -s "$SB_URL/rest/v1/homework_tasks?sync_key=eq.$SYNC_KEY&title=eq.Science%20poster&select=id,done" -H "apikey: $SB_KEY" -H "Authorization: Bearer $SB_KEY")
SP_ID=$(printf '%s' "$SP_JSON" | python3 -c "import sys,json; r=json.load(sys.stdin); print(r[0]['id'] if r else '')")
SP_DONE=$(printf '%s' "$SP_JSON" | python3 -c "import sys,json; r=json.load(sys.stdin); print(str(r[0]['done']).lower() if r else '')")
if [ -z "$SP_ID" ]; then echo "SHARED DONE CHECK: Science poster not on the shared list"; echo "$SP_JSON"; exit 1; fi
if [ "$SP_DONE" != "false" ]; then
  echo "SHARED DONE CHECK: her tick changed Ace's done state (now $SP_DONE)"
  exit 1
fi
HD_JSON=$(curl -s "$SB_URL/rest/v1/homework_done?user_key=eq.$HER_KEY&task_id=eq.$SP_ID&select=done" -H "apikey: $SB_KEY" -H "Authorization: Bearer $SB_KEY")
HD_DONE=$(printf '%s' "$HD_JSON" | python3 -c "import sys,json; r=json.load(sys.stdin); print(str(r[0]['done']).lower() if r else '')")
if [ "$HD_DONE" != "true" ]; then
  echo "HER DONE ROW: missing or not true for $HER_KEY (got: $HD_JSON)"
  exit 1
fi
echo "SEPARATE CHECKLIST OK: $HER_KEY ticked it, Ace state still not done"

# Back to Ace's own key for the rest of the run
kT2=0
for attempt in 1 2 3; do
  if python3 .github/scripts/tap.py text "Checklist key field"; then kT2=1; break; fi
  adb shell input swipe 540 600 540 1500 250 || true
  sleep 1
done
if [ "$kT2" != "1" ]; then echo "ACE KEY: field not found"; exit 1; fi
for i in $(seq 1 8); do
  if adb shell dumpsys input_method | grep -q "mInputShown=true"; then break; fi
  sleep 1
done
acet=0
for attempt in 1 2 3; do
  if [ "$attempt" != "1" ]; then
    python3 .github/scripts/tap.py text "Checklist key field" || true
    sleep 1
  fi
  adb shell input keycombination 113 29 >/dev/null 2>&1 || true
  sleep 0.4
  adb shell input keyevent 67 >/dev/null 2>&1 || true
  sleep 0.4
  if [ "$attempt" != "1" ]; then
    adb shell input keyevent 123 >/dev/null 2>&1 || true
    adb shell "for i in \$(seq 1 24); do input keyevent 67; done" >/dev/null 2>&1 || true
    sleep 0.4
  fi
  adb shell input text "ace"
  sleep 1
  dump ui-11j-key-ace.xml
  got=$(field_text_desc "$OUT/ui-11j-key-ace.xml" "Checklist key field")
  if [ "$got" = "ace" ] || grep -q 'text="ace"' "$OUT/ui-11j-key-ace.xml"; then acet=1; break; fi
  echo "ACE KEY TYPE got: $got"
done
if [ "$acet" != "1" ]; then echo "ACE KEY: typing failed"; exit 1; fi
if adb shell dumpsys input_method | grep -q "mInputShown=true"; then adb shell input keyevent 4 || true; fi
sleep 1
python3 .github/scripts/tap.py text "Save checklist key" || { echo "ACE KEY: save missing"; exit 1; }
sleep 6
dump ui-11k-ace-saved.xml
if ! adb shell "run-as com.ace.homeworkinbox cat shared_prefs/homework_prefs.xml" 2>/dev/null | grep -q ">ace<"; then
  echo "ACE KEY: prefs not back to ace"
  exit 1
fi
if ! grep -q 'text="Synced:' "$OUT/ui-11k-ace-saved.xml"; then
  echo "ACE SYNC: not synced after switching back"
  grep -o 'text="[^"]*"' "$OUT/ui-11k-ace-saved.xml" | head -n 40
  exit 1
fi
echo "ACE KEY RESTORED"

rescue_app
python3 .github/scripts/tap.py text "Today tab" || echo "today tab not found"
sleep 2
adb exec-out screencap -p > "$OUT/08-today.png"
dump ui-08-today.xml
rescue_app
python3 .github/scripts/tap.py text "Inbox tab" || echo "inbox tab not found"
sleep 2
adb exec-out screencap -p > "$OUT/09-inbox-again.png"
dump ui-09-inbox-again.xml

# Stats tab: the new 2.0 progress screen opens with its cards
rescue_app
python3 .github/scripts/tap.py text "Stats tab" || echo "stats tab not found"
sleep 2
adb exec-out screencap -p > "$OUT/13-stats.png"
dump ui-13-stats.xml
if ! grep -q 'text="Best streak"' "$OUT/ui-13-stats.xml"; then
  echo "STATS: stats screen did not open"
  grep -o 'text="[^"]*"' "$OUT/ui-13-stats.xml" | head -n 40
  exit 1
fi
echo "STATS TAB OK"
rescue_app
python3 .github/scripts/tap.py text "Inbox tab" || echo "inbox tab not found"
sleep 1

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
# Only a crash of our own app fails the run; the emulator's SystemUI and launcher
# throw their own FATAL exceptions on this image.
if grep -A 3 "FATAL EXCEPTION" "$OUT/logcat.txt" | grep -q "Process: com.ace.homeworkinbox"; then
  echo "CRASH FOUND IN LOGCAT"
  grep -A 25 "FATAL EXCEPTION" "$OUT/logcat.txt" | head -n 80
  exit 1
fi
PID=$(adb shell pidof com.ace.homeworkinbox || true)
echo "PID=$PID"
if [ -z "$PID" ]; then echo "APP NOT RUNNING AT END"; exit 1; fi
# Remove every row the test key wrote so nothing lingers in Supabase
cleanup_test_rows
ls -la "$OUT"
echo "GAUNTLET PASSED"