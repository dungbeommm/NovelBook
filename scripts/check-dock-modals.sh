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
# SwiftShader can return a stale or black frame after an Activity launch.
# Require the known patterned background and, for selected screenshots,
# a changed dock region, retrying the capture without changing app state.
valid_frame() {
  python3 - "$1" "${2:-}" <<'PY_FRAME'
from PIL import Image, ImageChops, ImageStat
import sys
im=Image.open(sys.argv[1]).convert('RGB')
w,h=im.size
bg=im.crop((0,int(h*.1),w,int(h*.25)))
assert max(ImageStat.Stat(bg).stddev)>25, 'Pattern fixture is not visible'
if sys.argv[2]:
    region=(0,int(h*.45),int(w*.83),int(h*.55))
    old=Image.open(sys.argv[2]).convert('RGB')
    delta=sum(ImageStat.Stat(ImageChops.difference(im.crop(region),old.crop(region))).mean)/3
    assert delta > .5, f'Dock still showing old selection ({delta})'
PY_FRAME
}
capture_frame() {
  for attempt in 1 2 3 4 5; do
    adb exec-out screencap -p > "$1"
    if valid_frame "$1" "${2:-}"; then return 0; fi
    sleep 2
  done
  echo "Could not capture updated fixture: $1"; return 1
}
capture() {
  local name=$1 mode=$2 scenario=$3
  shift 3
  adb shell am force-stop "$package"
  adb logcat -c
  adb shell am start -W -n "$activity" --es mode "$mode" --es scenario "$scenario" "$@" | tee "$out/$name-start.txt"
  sleep 3
  adb shell am force-stop com.google.android.apps.nexuslauncher || true
  adb shell am force-stop com.android.launcher3 || true
  sleep 2
  adb shell dumpsys window | grep -m1 mCurrentFocus | tee "$out/$name-focus.txt"
  grep -F 'GlassRendererProbeActivity' "$out/$name-focus.txt"
  capture_frame "$out/$name.png"
  adb logcat -d -s GlassRendererProbe AndroidRuntime > "$out/$name-logcat.txt"
  grep -F "mode=$mode" "$out/$name-logcat.txt"
  if [[ "$scenario" != dock ]]; then grep -F "modal=$scenario" "$out/$name-logcat.txt"; fi
  if [[ "$name" != *fallback ]]; then
    case "$mode" in
      MIUIX_GLASS) grep -F 'drawn=Miuix' "$out/$name-logcat.txt";;
      FROSTED_GLASS) grep -F 'drawn=Frosted' "$out/$name-logcat.txt";;
      KYANT_GLASS) grep -F 'drawn=Kyant' "$out/$name-logcat.txt";;
    esac
  fi
  if grep -Fq 'FATAL EXCEPTION' "$out/$name-logcat.txt"; then exit 1; fi
}
capture dock KYANT_GLASS dock
dock_ok=1
# Native three-tab dock centered in the probe. Select the second tab and
# then drag the source's indicator into the third; verify navigation callbacks.
adb shell input tap 300 760
sleep 2
adb logcat -d -s GlassRendererProbe AndroidRuntime > "$out/dock-tap.txt"
grep -F 'selected=1' "$out/dock-tap.txt" || dock_ok=0
capture_frame "$out/dock-selected.png" "$out/dock.png" || dock_ok=0
adb shell input swipe 300 760 500 760 450
sleep 2
adb logcat -d -s GlassRendererProbe AndroidRuntime > "$out/dock-drag.txt"
grep -F 'selected=2' "$out/dock-drag.txt" || dock_ok=0
capture_frame "$out/dock-dragged.png" "$out/dock-selected.png" || dock_ok=0
adb shell input tap 660 760
sleep 1
adb logcat -d -s GlassRendererProbe AndroidRuntime > "$out/dock-search.txt"
grep -F 'search=true' "$out/dock-search.txt" || dock_ok=0
# Verify real theme accent: the native default is blue, Monet must use
# the active Miuix primary, and tuning must visibly change the native Dock.
capture dock_monet KYANT_GLASS dock --ez monet true
theme_primary=$(sed -n 's/.*themePrimary=\([-0-9]*\) monet=true.*/\1/p' "$out/dock_monet-logcat.txt" | tail -1)
test -n "$theme_primary"
grep -F "dockAccent=$theme_primary" "$out/dock_monet-logcat.txt"
grep -F 'dockAccent=-16742145' "$out/dock-logcat.txt" # 0xff0088ff
capture dock_tuned KYANT_GLASS dock --ez tuned true
for panel in popup sheet; do
  for mode in MIUIX_GLASS FROSTED_GLASS KYANT_GLASS; do
    capture "${panel}_${mode}" "$mode" "$panel" --ez dark true
  done
done
capture sheet_fallback KYANT_GLASS sheet --ez dark true --ez noBackdrop true
python3 - "$out" "$dock_ok" <<'PY'
from PIL import Image,ImageChops,ImageStat
from pathlib import Path
import sys
out=Path(sys.argv[1])
modes=['MIUIX_GLASS','FROSTED_GLASS','KYANT_GLASS']
lines=['Native Liquid dock tap, drag and search callbacks ' + ('passed.' if sys.argv[2]=='1' else 'failed.')]
first, selected = [Image.open(out/p).convert('RGB') for p in ('dock.png','dock-selected.png')]
w,h=first.size
region=(0,int(h*.45),int(w*.83),int(h*.55))
dock_delta=sum(ImageStat.Stat(ImageChops.difference(first.crop(region),selected.crop(region))).mean)/3
lines.append(f'Dock selection visual delta: {dock_delta:.2f}')
tuned=Image.open(out/'dock_tuned.png').convert('RGB')
tuned_delta=sum(ImageStat.Stat(ImageChops.difference(first.crop(region),tuned.crop(region))).mean)/3
lines.append(f'Shared Liquid tuning visual delta: {tuned_delta:.2f}')
assert tuned_delta > 1, 'Dock material tuning not visible'
lines.append('Dock Monet matches theme primary, standard retains Kyant blue.')
assert dock_delta > .5, 'Dock indicator did not visibly move' 
for panel in ['popup','sheet']:
    imgs=[Image.open(out/f'{panel}_{mode}.png').convert('RGB') for mode in modes]
    w,h=imgs[0].size
    # Full region around the actual panel. All modes use the same patterned page.
    area=(int(w*.12),int(h*.35 if panel=='popup' else h*.58),int(w*.88),int(h*.98))
    crops=[im.crop(area) for im in imgs]
    for i in range(3):
        for j in range(i+1,3):
            delta=sum(ImageStat.Stat(ImageChops.difference(crops[i],crops[j])).mean)/3
            lines.append(f'{panel}: {modes[i]} vs {modes[j]} mean RGB delta {delta:.2f}')
            assert delta > .3, 'outer panel renders identically'
    montage=Image.new('RGB',(crops[0].width*3,crops[0].height))
    for i,crop in enumerate(crops): montage.paste(crop,(i*crop.width,0))
    montage.save(out/f'{panel}-comparison.png')
(out/'summary.md').write_text('\n'.join(lines)+'\n')
print('\n'.join(lines))
assert sys.argv[2]=='1', 'Dock gesture callback failure'
PY
