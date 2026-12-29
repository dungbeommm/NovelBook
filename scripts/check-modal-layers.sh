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
capture() {
  local name=$1 mode=$2 scenario=$3
  shift 3
  adb shell am force-stop "$package"
  adb logcat -c
  adb shell am start -W -n "$activity" --es mode "$mode" --es scenario "$scenario" "$@" | tee "$out/$name-start.txt"
  sleep 4
  for attempt in 1 2 3 4; do
    adb shell am force-stop com.google.android.apps.nexuslauncher || true
    adb shell am force-stop com.android.launcher3 || true
    sleep 1
    adb shell dumpsys window | grep -m1 mCurrentFocus > "$out/$name-focus.txt" || true
    adb exec-out screencap -p > "$out/$name.png"
    adb logcat -d -s GlassRendererProbe AndroidRuntime > "$out/$name-logcat.txt"
    if grep -Fq "FATAL EXCEPTION" "$out/$name-logcat.txt"; then cat "$out/$name-logcat.txt"; exit 1; fi
    if grep -Fq "$package" "$out/$name-focus.txt" && grep -q 'layerBounds=inner:' "$out/$name-logcat.txt" && python3 - "$out/$name.png" <<'PY_VALID'
from PIL import Image, ImageStat
import sys
im=Image.open(sys.argv[1]).convert('RGB')
w,h=im.size
assert max(ImageStat.Stat(im.crop((0,int(h*.06),w,int(h*.16)))).stddev)>12
PY_VALID
    then break; fi
    if [[ $attempt == 4 ]]; then echo "Could not capture active modal fixture $name"; exit 1; fi
    sleep 2
  done
  grep -F "mode=$mode" "$out/$name-logcat.txt"
  grep -F "layerModal=$scenario" "$out/$name-logcat.txt"
  if [[ "$name" != *fallback && "$mode" != MIUIX ]]; then
    grep -F "layerScope=true processed=true independent=true" "$out/$name-logcat.txt"
    case "$mode" in
      MIUIX_GLASS) grep -F 'drawn=Miuix' "$out/$name-logcat.txt";;
      FROSTED_GLASS) grep -F 'drawn=Frosted' "$out/$name-logcat.txt";;
      KYANT_GLASS) grep -F 'drawn=Kyant' "$out/$name-logcat.txt";;
    esac
  fi
  if grep -Fq 'FATAL EXCEPTION' "$out/$name-logcat.txt"; then exit 1; fi
}
for variant in light dark; do
  dark=false; [[ "$variant" == dark ]] && dark=true
  for mode in MIUIX MIUIX_GLASS FROSTED_GLASS KYANT_GLASS; do
    capture "sheet_${mode}_${variant}" "$mode" layerSheet --ez dark "$dark"
  done
done
for variant in light dark; do
  dark=false; [[ "$variant" == dark ]] && dark=true
  # Verify the same architecture for both floating container types.
  capture "popup_KYANT_GLASS_${variant}" KYANT_GLASS layerPopup --ez dark "$dark"
  capture "dialog_KYANT_GLASS_${variant}" KYANT_GLASS layerDialog --ez dark "$dark"
done
capture sheet_KYANT_GLASS_monet KYANT_GLASS layerSheet --ez monet true
capture sheet_KYANT_GLASS_tuned KYANT_GLASS layerSheet --ez tuned true
capture sheet_KYANT_GLASS_fallback KYANT_GLASS layerSheet --ez dark true --ez noBackdrop true
python3 - "$out" <<'PY'
import re,sys
from pathlib import Path
from PIL import Image,ImageStat
out=Path(sys.argv[1])
lines=[]
def sample(name, label):
    im=Image.open(out/f'{name}.png').convert('RGB')
    matches=re.findall(rf'layerBounds={label}:(-?\d+),(-?\d+),(-?\d+),(-?\d+)',(out/f'{name}-logcat.txt').read_text())
    assert matches, f'{name}: missing {label} bounds'
    x1,y1,x2,y2=map(int,matches[-1]); pad=12
    box=(max(x1+pad,0),max(y1+pad,0),min(x2-pad,im.width),min(y2-pad,im.height))
    assert box[2]>box[0] and box[3]>box[1], f'{name}: invalid bounds for {label}: {box}'
    crop=im.crop(box); crop.save(out/f'{name}-{label}.png')
    s=ImageStat.Stat(crop)
    return sum(s.mean)/3, sum(s.stddev)/3
modes=['MIUIX','MIUIX_GLASS','FROSTED_GLASS','KYANT_GLASS']
for mode in modes:
    light=sample(f'sheet_{mode}_light','inner'); dark=sample(f'sheet_{mode}_dark','inner')
    assert light[0]>dark[0]+30, f'{mode}: inner card fails theme brightness contrast'
    for variant in ['light','dark']:
        name=f'sheet_{mode}_{variant}'
        outer=sample(name,'outer'); inner=sample(name,'inner')
        lines.append(f'{name}: outer mean/stddev={outer[0]:.1f}/{outer[1]:.1f}, inner={inner[0]:.1f}/{inner[1]:.1f}')
for kind in ['popup','dialog']:
    light=sample(f'{kind}_KYANT_GLASS_light','inner'); dark=sample(f'{kind}_KYANT_GLASS_dark','inner')
    assert light[0]>dark[0]+30, f'{kind}: inner card fails theme brightness contrast'
    lines.append(f'{kind}: inner light {light[0]:.1f}, dark {dark[0]:.1f}')
# Production renderer reports the recipe used by the outer sheet. It must
# be the same as ordinary Liquid cards, not the wide-modal defaults.
for variant, expected in [('light',(2,12,24,.22)),('dark',(2,12,24,.27)),('tuned',(2,12,36,.374))]:
    name=f'sheet_KYANT_GLASS_{variant}'
    m=re.search(r'sharedSheetOptics=([0-9.,]+)',(out/f'{name}-logcat.txt').read_text())
    assert m, f'{name}: shared optics callback missing'
    actual=tuple(float(x) for x in m[1].split(','))
    assert len(actual)==4 and all(abs(a-b)<.002 for a,b in zip(actual,expected)), f'{name}: wrong optics {actual} expected {expected}'
    lines.append(f'{name}: outer optics {actual}, same as the shared Liquid recipe')
for name in ['sheet_KYANT_GLASS_monet','sheet_KYANT_GLASS_fallback']:
    lines.append(f'{name}: inner mean/stddev={sample(name,"inner")}')
(out/'summary.md').write_text('\n'.join(lines)+'\n')
print('\n'.join(lines))
PY
