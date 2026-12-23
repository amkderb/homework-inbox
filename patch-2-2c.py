import io, os, sys

def read(p):
    with io.open(p, "r", encoding="utf-8") as f:
        return f.read()

def write(p, s):
    with io.open(p, "w", encoding="utf-8", newline="\n") as f:
        f.write(s)

def rep(p, old, new, count=1):
    s = read(p)
    n = s.count(old)
    if n != count:
        print("PATCH FAIL", p, "found", n, "wanted", count, "for:", old[:70])
        sys.exit(1)
    write(p, s.replace(old, new, count))
    print("patched", p)

G = ".github/scripts/gauntlet.sh"

old_tick = '''sleep 3
adb exec-out screencap -p > "$OUT/06-after-tick.png"
dump ui-06-after-tick.xml

# A repeating task must spawn the next copy when ticked done
if ! grep -q 'text="Maths workbook page 42"' "$OUT/ui-06-after-tick.xml"; then
  echo "REPEAT: next copy missing after tick"
  grep -o 'text="[^"]*"' "$OUT/ui-06-after-tick.xml" | head -n 60
  exit 1
fi
echo "REPEAT NEXT COPY OK"
'''
new_tick = '''# A repeating task must spawn the next copy when ticked done. Wait out the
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
'''
rep(G, old_tick, new_tick)

rep(G, "adb shell input swipe 540 1500 540 600 250 || true", "adb shell input swipe 540 600 540 1500 250 || true", 2)

W = ".github/workflows/gauntlet.yml"
rep(W, '''          else
            SHORT=$(echo "$GITHUB_SHA" | cut -c1-7)
            gh release download latest -p "homeworkinbox-$SHORT.apk" -D apk -R "${{ github.repository }}" --clobber
          fi
''', '''          else
            gh release download latest -p "homeworkinbox.apk" -D apk -R "${{ github.repository }}" --clobber
          fi
''')

os.remove("patch-2-2c.py")
os.remove(".github/workflows/patch-2-2c.yml")
print("PATCH 2.2c DONE")
