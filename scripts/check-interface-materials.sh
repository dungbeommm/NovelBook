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
# Avoid the background Pixel Launcher ANR modal seen in run #104. This is an
# isolated test emulator; no changes to the user's Android device.
adb shell settings put global anr_show_background 0
for scenario in MIUIX MIUIX_GLASS FROSTED_GLASS KYANT_GLASS MIUIX_GLASS_DARK KYANT_GLASS_TUNED; do
  mode=$scenario
  extras=()
  case "$scenario" in
    MIUIX_GLASS_DARK) mode=MIUIX_GLASS; extras=(--ez dark true) ;;
    KYANT_GLASS_TUNED) mode=KYANT_GLASS; extras=(--ez tuned true) ;;
  esac
  adb shell am force-stop "$package"
  adb logcat -c
  adb shell am start -W -n "$activity" --es mode "$mode" "${extras[@]}" | tee "$out/$scenario-start.txt"
  sleep 3
  # Launcher must not be above the probe. The #104 screenshot was covered by
  # a Pixel Launcher ANR dialog even though both render-frame callbacks fired.
  for attempt in 1 2 3; do
    adb shell am force-stop com.google.android.apps.nexuslauncher || true
    adb shell am force-stop com.android.launcher3 || true
    sleep 2
    focus=$(adb shell dumpsys window | grep -m1 'mCurrentFocus' || true)
    printf '%s\n' "$focus" | tee "$out/$scenario-focus.txt"
    if [[ "$focus" == *GlassRendererProbeActivity* ]]; then break; fi
    adb shell am start -W -n "$activity" --es mode "$mode" "${extras[@]}" >/dev/null
  done
  adb exec-out screencap -p > "$out/$scenario.png"
  if [[ "$focus" != *GlassRendererProbeActivity* ]]; then
    echo "Unexpected focused window in isolated emulator; cannot compare screenshots."
    exit 1
  fi
  adb logcat -d -s GlassRendererProbe AndroidRuntime > "$out/$scenario-logcat.txt"
  cat "$out/$scenario-logcat.txt"
  grep -F "mode=$mode" "$out/$scenario-logcat.txt"
  case "$mode" in
    MIUIX_GLASS) grep -F 'drawn=Miuix' "$out/$scenario-logcat.txt" ;;
    FROSTED_GLASS) grep -F 'drawn=Frosted' "$out/$scenario-logcat.txt" ;;
    KYANT_GLASS) grep -F 'drawn=Kyant' "$out/$scenario-logcat.txt" ;;
  esac
  if grep -Fq 'FATAL EXCEPTION' "$out/$scenario-logcat.txt"; then exit 1; fi
done
python3 - "$out" <<'PY'
from PIL import Image, ImageChops, ImageStat
from pathlib import Path
import sys
out = Path(sys.argv[1])
modes = ['MIUIX','MIUIX_GLASS','FROSTED_GLASS','KYANT_GLASS']
images = [Image.open(out / (m+'.png')).convert('RGB') for m in modes]
w,h=images[0].size
assert all(i.size == (w,h) for i in images)
region=(int(w*.15),int(h*.35),int(w*.85),int(h*.65))
samples=[i.crop(region) for i in images]
lines=[]
for i in range(len(samples)):
    for j in range(i+1,len(samples)):
        delta=ImageChops.difference(samples[i],samples[j])
        mean=sum(ImageStat.Stat(delta).mean)/3
        changed=sum(max(px)>12 for px in delta.getdata())/(delta.width*delta.height)
        lines.append(f"{modes[i]} vs {modes[j]}: mean RGB delta {mean:.2f}, changed {changed:.2%}")
        assert mean > 1 and changed > .01, f"Visual difference is missing: {modes[i]} vs {modes[j]}"
print("\n".join(lines))
(out/'summary.md').write_text("\n".join(lines)+"\n")
comparison=Image.new('RGB',(samples[0].width*len(samples),samples[0].height))
for index, sample in enumerate(samples):comparison.paste(sample,(index*sample.width,0))
comparison.save(out/'four-modes.png')
dark = Image.open(out/'MIUIX_GLASS_DARK.png').convert('RGB')
tuned = Image.open(out/'KYANT_GLASS_TUNED.png').convert('RGB')
# Center of the lower, plain card (no wallpaper): dark glass must stay dark.
plain_region = (int(w*.28), int(h*.53), int(w*.72), int(h*.57))
dl = sum(ImageStat.Stat(dark.crop(plain_region)).mean)/3
ll = sum(ImageStat.Stat(images[1].crop(plain_region)).mean)/3
assert dl < ll - 20, f'Dark material too light: {dl:.1f} vs {ll:.1f}'
tuned_delta = sum(ImageStat.Stat(ImageChops.difference(tuned.crop(region), samples[3])).mean)/3
assert tuned_delta > 2, f'Liquid tuning not visible: {tuned_delta:.2f}'
with (out/'summary.md').open('a') as f:
    f.write(f'Dark card: {dl:.1f} vs light {ll:.1f}; tuned Liquid delta {tuned_delta:.2f}\n')
print(f'Dark card: {dl:.1f} vs light {ll:.1f}; tuned Liquid delta {tuned_delta:.2f}')

PY
