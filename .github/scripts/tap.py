#!/usr/bin/env python3
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


def dump():
    for attempt in range(3):
        subprocess.run(["adb", "shell", "rm", "-f", "/sdcard/ui.xml"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/ui.xml"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        xml = subprocess.run(["adb", "exec-out", "cat", "/sdcard/ui.xml"], capture_output=True, text=True).stdout
        if xml and "<hierarchy" in xml:
            try:
                return ET.fromstring(xml)
            except Exception:
                pass
        time.sleep(1.5)
    return None


def main():
    args = sys.argv[1:]
    mode = args[0] if len(args) > 0 else "text"
    # Accept both "tap.py longpress <text>" and the older "tap.py longpress text <text>".
    if len(args) >= 3 and args[1] in ("text", "class"):
        mode, target = args[0], args[2]
    else:
        target = args[1] if len(args) > 1 else ""
    root = dump()
    if root is None:
        print("NO UI DUMP")
        sys.exit(1)
    nodes = list(root.iter("node"))
    match = None
    for n in nodes:
        cls = n.attrib.get("class", "")
        if mode == "class":
            if cls == target:
                match = n
                break
        else:
            desc = n.attrib.get("content-desc", "")
            text = n.attrib.get("text", "")
            lab = (desc + " " + text).strip()
            if target.lower() in lab.lower():
                match = n
                if desc == target or text == target:
                    break
    if match is None:
        print("NOT FOUND:", target)
        sys.exit(2)
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", match.attrib.get("bounds", ""))
    if not m:
        print("NO BOUNDS")
        sys.exit(3)
    x = (int(m.group(1)) + int(m.group(3))) // 2
    y = (int(m.group(2)) + int(m.group(4))) // 2
    label = match.attrib.get("content-desc", "") or match.attrib.get("text", "")
    if mode == "longpress":
        print("LONGPRESS text", target, "->", label, "at", x, y)
        # A stationary motionevent DOWN held past the long-press timeout, then
        # UP, is a real finger hold. input swipe with the same start and end is
        # sometimes dropped as a no-op.
        subprocess.run(["adb", "shell", "input", "motionevent", "DOWN", str(x), str(y)], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        time.sleep(1.1)
        subprocess.run(["adb", "shell", "input", "motionevent", "UP", str(x), str(y)], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    else:
        print("TAP", mode, target, "->", label, "at", x, y)
        subprocess.run(["adb", "shell", "input", "tap", str(x), str(y)], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


if __name__ == "__main__":
    main()
