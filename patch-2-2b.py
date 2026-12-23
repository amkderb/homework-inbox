import io, sys

def read(p):
    with io.open(p, "r", encoding="utf-8") as f:
        return f.read()

def write(p, s):
    with io.open(p, "w", encoding="utf-8", newline="\n") as f:
        f.write(s)

def rep(p, old, new):
    s = read(p)
    if s.count(old) != 1:
        print("PATCH FAIL", p, s.count(old), old[:70])
        sys.exit(1)
    write(p, s.replace(old, new, 1))
    print("patched", p)

J = "app/src/main/java/com/ace/homeworkinbox/"
rep(J + "State.kt", "    fun setProfileKey(raw: String) {", "    fun useProfileKey(raw: String) {")
rep(J + "SettingsScreen.kt", "                        state.setProfileKey(pkey)", "                        state.useProfileKey(pkey)")
rep(J + "SettingsScreen.kt", "                        state.setProfileKey(pk)", "                        state.useProfileKey(pk)")
import os
os.remove("patch-2-2b.py")
os.remove(".github/workflows/patch-2-2b.yml")
print("PATCH 2.2b DONE")
