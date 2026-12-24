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
for mode in Miuix Kyant; do
  enabled=false
  [[ "$mode" != Kyant ]] || enabled=true
  adb shell am force-stop "$package"
  adb logcat -c
  adb shell am start -W -n "$activity" --ez kyant "$enabled" | tee "$out/$mode-start.txt"
  sleep 4
  adb exec-out screencap -p > "$out/$mode.png"
  adb logcat -d -s GlassRendererProbe AndroidRuntime > "$out/$mode-logcat.txt"
  cat "$out/$mode-logcat.txt"
  grep -F "drawn=$mode" "$out/$mode-logcat.txt"
  if grep -Fq 'FATAL EXCEPTION' "$out/$mode-logcat.txt"; then exit 1; fi
done
python3 - "$out" <<'PY'
from PIL import Image, ImageChops, ImageStat
from pathlib import Path
import sys
out = Path(sys.argv[1])
a, b = (Image.open(out / (m + '.png')).convert('RGB') for m in ('Miuix','Kyant'))
assert a.size == b.size
w,h = a.size
# Identical central patterned preview, excluding app/system bars.
r = (int(w*.22), int(h*.47), int(w*.78), int(h*.53))
aa, bb = a.crop(r), b.crop(r)
ac = ImageChops.difference(aa, bb)
mean = sum(ImageStat.Stat(ac).mean)/3
changed = sum(max(px)>12 for px in ac.getdata())/(ac.width*ac.height)
print(f"Glass preview mean pixel delta: {mean:.2f}; fraction visibly changed: {changed:.3%}")
(out/'summary.md').write_text(f"Mean RGB difference {mean:.2f}; changed pixels {changed:.3%}\n")
assert mean > 2.0 and changed > 0.03, "The two live renderers are visually indistinguishable"
compare = Image.new('RGB',(aa.width*2,aa.height))
compare.paste(aa,(0,0));compare.paste(bb,(aa.width,0))
compare.save(out/'comparison.png')
PY
