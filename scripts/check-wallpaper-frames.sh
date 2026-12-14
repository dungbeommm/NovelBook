#!/usr/bin/env bash
set -euo pipefail

package=com.novel.book.app.debug
activity="$package/com.novel.book.app.ReaderActivity"
reports=${1:-wallpaper-frames}
mkdir -p "$reports"
adb shell wm size 720x1520
adb shell wm density 280
adb shell settings put system screen_off_timeout 600000
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell pm grant "$package" android.permission.POST_NOTIFICATIONS

settings_tab=""
run_case() {
    local name=$1 kind=$2 enabled=$3 animated=$4
    adb shell am force-stop "$package"
    adb shell "run-as $package mkdir -p shared_prefs"
    printf '<map><boolean name="shown" value="true"/></map>' |
        adb shell "run-as $package sh -c 'cat > shared_prefs/quick_start.xml'"
    printf '<map><boolean name="enabled" value="%s"/><string name="kind">%s</string><boolean name="animated" value="%s"/><int name="cardBlur" value="35"/><int name="cardOpacity" value="80"/></map>' "$enabled" "$kind" "$animated" |
        adb shell "run-as $package sh -c 'cat > shared_prefs/main_wallpaper.xml'"
    printf '<map><string name="frequency">OFF</string></map>' |
        adb shell "run-as $package sh -c 'cat > shared_prefs/app_updates.xml'"
    adb logcat -c
    adb shell am start -W -n "$activity" > "$reports/$name-start.txt"
    sleep 4
    if [[ -z "$settings_tab" ]]; then
        adb shell uiautomator dump /sdcard/wallpaper-check.xml >/dev/null
        adb pull /sdcard/wallpaper-check.xml "$reports/baseline-layout.xml" >/dev/null
        settings_tab=$(python3 - "$reports/baseline-layout.xml" <<'PY'
import re
import sys
import xml.etree.ElementTree as ET

for node in ET.parse(sys.argv[1]).iter("node"):
    if "Cài đặt" in (node.get("text"), node.get("content-desc")):
        left, top, right, bottom = map(int, re.findall(r"\d+", node.attrib["bounds"]))
        print((left + right) // 2, (top + bottom) // 2)
        break
else:
    sys.exit("Could not find the Settings navigation item")
PY
)
    fi
    local tab_x tab_y
    read -r tab_x tab_y <<< "$settings_tab"
    adb shell input tap "$tab_x" "$tab_y"
    sleep 2
    adb exec-out screencap -p > "$reports/$name.png"
    adb shell dumpsys gfxinfo "$package" reset >/dev/null
    adb shell 'for i in 1 2 3 4 5; do input swipe 350 1150 350 420 340; input swipe 350 420 350 1150 340; done'
    adb shell dumpsys gfxinfo "$package" > "$reports/$name-gfxinfo.txt"
    adb logcat -d -s ReaderWallpaper AndroidRuntime > "$reports/$name-logcat.txt"
    if grep -Eq 'Could not (compile|read).*agsl|FATAL EXCEPTION' "$reports/$name-logcat.txt"; then
        cat "$reports/$name-logcat.txt"
        return 1
    fi
}

run_case baseline IMAGE false false
run_case miuix MIUIX true true
run_case milky-way MILKY_WAY true true
run_case aurora AURORA true true
run_case black-hole BLACK_HOLE true true
run_case milky-way-static MILKY_WAY true false

python3 - "$reports" <<'PY'
import re
import sys
from pathlib import Path

directory = Path(sys.argv[1])
summary = ["## Wallpaper frame measurements — Miuix Glass", "",
           "| Case | Frames | Janky frames | P95 |", "|---|---:|---:|---:|"]
for path in sorted(directory.glob("*-gfxinfo.txt")):
    output = path.read_text()
    frames = re.search(r"Total frames rendered: (\d+)", output)
    jank = re.search(r"Janky frames: ([^\n]+)", output)
    p95 = re.search(r"95th percentile: ([^\n]+)", output)
    if not frames or int(frames[1]) == 0 or not jank or not p95:
        sys.exit(f"No frame timing reported for {path.name}")
    summary.append(f"| {path.name.removesuffix('-gfxinfo.txt')} | {frames[1]} | {jank[1]} | {p95[1]} |")
text = "\n".join(summary) + "\n"
(directory / "summary.md").write_text(text)
print(text)
PY
