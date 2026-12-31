#!/usr/bin/env bash
set -euo pipefail

# Reuse this existing emulator verification job for renderer-specific commits.
if git log -1 --format=%B | grep -Fq '[pager-check]'; then
    # Compare the two x86_64 builds in the same disposable CI emulator.
    test "${GITHUB_ACTIONS:-}" = true
    # Ignore harness-only follow-ups when picking the previous app revision.
    git fetch --depth=8 origin "$GITHUB_SHA"
    candidate=$(git log -1 --format=%H -- app/src)
    test -n "$candidate"
    baseline=$(git log -1 --format='%(trailers:key=Pager-Base,valueonly)' | head -n 1)
    if [[ ! "$baseline" =~ ^[a-f0-9]{40}$ ]]; then baseline="$candidate^1"; fi
    git merge-base --is-ancestor "$baseline" HEAD
    git worktree add --detach "$RUNNER_TEMP/pager-before" "$baseline"
    (cd "$RUNNER_TEMP/pager-before" && ./gradlew -PreaderAbi=x86_64 :app:assembleDebug)
    exec python3 scripts/check-pager.py "$RUNNER_TEMP/pager-before" .
fi
if git log -1 --format=%B | grep -Fq '[modal-layers-check]'; then
    out="${1:-wallpaper-frames}"
    python3 -m pip install --only-binary=:all: pillow
    result=0
    bash scripts/check-modal-layers.sh "$out/layers" || result=1
    bash scripts/check-search-fab.sh "$out/search" || result=1
    find "$out" -mindepth 2 -name summary.md -exec cat {} + > "$out/summary.md"
    exit "$result"
fi
if git log -1 --format=%B | grep -Fq '[search-fab-check]'; then
    out="${1:-wallpaper-frames}"
    python3 -m pip install --only-binary=:all: pillow
    # Separate exit statuses so an emulator screenshot failure in an earlier
    # fixture does not skip independent interaction coverage.
    result=0
    bash scripts/check-search-fab.sh "$out/search" || result=1
    bash scripts/check-interface-materials.sh "$out/materials" || result=1
    bash scripts/check-dock-modals.sh "$out/dock-modals" || result=1
    find "$out" -mindepth 2 -name summary.md -exec cat {} + > "$out/summary.md"
    exit "$result"
fi
if git log -1 --format=%B | grep -Fq '[dock-modal-check]'; then
    python3 -m pip install --only-binary=:all: pillow
    exec bash scripts/check-dock-modals.sh "${1:-wallpaper-frames}"
fi
if git log -1 --format=%B | grep -Fq '[interface-material-check]'; then
    python3 -m pip install --only-binary=:all: pillow
    exec bash scripts/check-interface-materials.sh "${1:-wallpaper-frames}"
fi
if git log -1 --format=%B | grep -Fq '[glass-render-check]'; then
    python3 -m pip install --only-binary=:all: pillow
    exec bash scripts/check-glass-renderers.sh "${1:-wallpaper-frames}"
fi

package=com.novel.book.app.debug
activity="$package/com.novel.book.app.ReaderActivity"
reports=${1:-wallpaper-frames}
mkdir -p "$reports"
adb shell wm size 720x1520
adb shell wm density 280
adb shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural
adb shell settings put system screen_off_timeout 600000
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell pm grant "$package" android.permission.POST_NOTIFICATIONS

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
    cat "$reports/$name-start.txt"
    grep -F 'Status: ok' "$reports/$name-start.txt"
    sleep 5
    adb exec-out screencap -p > "$reports/$name-home.png"
    # The portrait 720×1520 fixture places Settings in the third dock slot.
    adb shell input tap 440 1433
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
