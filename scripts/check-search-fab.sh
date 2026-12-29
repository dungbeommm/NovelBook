#!/usr/bin/env bash
set -euo pipefail
package=com.novel.book.app.debug
activity="$package/com.novel.book.app.GlassRendererProbeActivity"
out=${1:-wallpaper-frames}
mkdir -p "$out"
adb shell wm size 720x1520
adb shell wm density 280
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell settings put system screen_off_timeout 600000
adb shell settings put global anr_show_background 0
function hierarchy() {
  for attempt in 1 2 3; do
    adb shell rm -f /sdcard/search-fab.xml
    adb shell uiautomator dump /sdcard/search-fab.xml >/dev/null || true
    if adb exec-out cat /sdcard/search-fab.xml > "$1" && grep -q '<hierarchy' "$1"; then return 0; fi
    sleep 2
  done
  echo 'Failed to capture UI hierarchy'; return 1
}
for mode in MIUIX MIUIX_GLASS FROSTED_GLASS KYANT_GLASS; do
  adb shell am force-stop "$package"
  adb logcat -c
  adb shell am start -W -n "$activity" --es mode "$mode" --es scenario searchFab | tee "$out/$mode-start.txt"
  sleep 4
  adb shell am force-stop com.google.android.apps.nexuslauncher || true
  adb shell am force-stop com.android.launcher3 || true
  hierarchy "$out/$mode-top.xml"
  if grep -Fq 'Về đầu trang' "$out/$mode-top.xml"; then echo "FAB should be hidden at top"; exit 1; fi
  adb shell input swipe 330 1120 330 300 400
  sleep 3
  hierarchy "$out/$mode-scrolled.xml"
  coords=$(python3 - "$out/$mode-scrolled.xml" <<'PY'
import sys, re, xml.etree.ElementTree as ET
root=ET.parse(sys.argv[1]).getroot()
node=next((n for n in root.iter('node') if 'Về đầu trang' in n.get('content-desc','')), None)
assert node is not None, 'FAB absent when scrolled'
x1,y1,x2,y2=map(int,re.findall(r'\d+',node.attrib['bounds']))
print((x1+x2)//2,(y1+y2)//2)
PY
)
  adb exec-out screencap -p > "$out/$mode-fab.png"
  adb shell input tap $coords
  sleep 4
  hierarchy "$out/$mode-return.xml"
  if grep -Fq 'Về đầu trang' "$out/$mode-return.xml"; then echo "FAB should hide after return"; exit 1; fi
  adb logcat -d -s GlassRendererProbe AndroidRuntime > "$out/$mode-logcat.txt"
  grep -F "mode=$mode" "$out/$mode-logcat.txt"
  grep -F 'searchScrolled=true' "$out/$mode-logcat.txt"
  grep -F 'searchReturnCallback=0:0 expanded=false' "$out/$mode-logcat.txt"
  test "$(grep -F 'searchScrolled=' "$out/$mode-logcat.txt" | tail -1 | sed 's/.*searchScrolled=//')" = false
  case "$mode" in
    MIUIX_GLASS) grep -F 'drawn=Miuix' "$out/$mode-logcat.txt";;
    FROSTED_GLASS) grep -F 'drawn=Frosted' "$out/$mode-logcat.txt";;
    KYANT_GLASS) grep -F 'drawn=Kyant' "$out/$mode-logcat.txt";;
  esac
  if grep -Fq 'FATAL EXCEPTION' "$out/$mode-logcat.txt"; then exit 1; fi
  echo "$mode: FAB hidden at top, visible after scrolling, tap returns and hides." | tee -a "$out/summary.md"
done
adb shell am force-stop "$package"
adb logcat -c
adb shell am start -W -n "$activity" --es mode MIUIX_GLASS --es scenario sliderReset
sleep 3
hierarchy "$out/slider-default.xml"
if grep -Fq 'Khôi phục bo góc' "$out/slider-default.xml"; then echo 'Reset visible at default'; exit 1; fi
function tap_node() {
  local xml=$1 label=$2
  local coords
  coords=$(python3 - "$xml" "$label" <<'PY'
import sys, re, xml.etree.ElementTree as ET
root=ET.parse(sys.argv[1]).getroot()
node=next((n for n in root.iter('node') if sys.argv[2] in n.get('content-desc','') or sys.argv[2] == n.get('text','')), None)
assert node is not None, sys.argv[2] + ' missing'
x1,y1,x2,y2=map(int,re.findall(r'\d+',node.attrib['bounds']))
print((x1+x2)//2,(y1+y2)//2)
PY
)
  adb shell input tap $coords
}
tap_node "$out/slider-default.xml" 'Đổi giá trị'
sleep 1
hierarchy "$out/slider-changed.xml"
grep -Fq 'Khôi phục bo góc' "$out/slider-changed.xml"
adb exec-out screencap -p > "$out/slider-changed.png"
tap_node "$out/slider-changed.xml" 'Khôi phục bo góc'
sleep 1
hierarchy "$out/slider-reset.xml"
if grep -Fq 'Khôi phục bo góc' "$out/slider-reset.xml"; then echo 'Reset remains visible after tap'; exit 1; fi
adb logcat -d -s GlassRendererProbe AndroidRuntime > "$out/slider-logcat.txt"
grep -F 'sliderSaved=100' "$out/slider-logcat.txt"
if grep -Fq 'FATAL EXCEPTION' "$out/slider-logcat.txt"; then exit 1; fi
echo 'Native reset icon hidden at default, shown at 130%, tap restores to 100% and hides.' | tee -a "$out/summary.md"
