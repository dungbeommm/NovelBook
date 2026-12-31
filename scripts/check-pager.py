"""Opt-in [wallpaper-frames] [pager-check] comparison on the disposable CI emulator."""
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import time
import wave

PACKAGE = "com.novel.book.app.debug"
REPORT = Path("wallpaper-frames")
APK = "app/build/outputs/apk/debug/app-debug.apk"


def adb(*args, data=None):
    return subprocess.check_output(["adb", *args], input=data, timeout=90)


def shell(command):
    return adb("shell", command).decode().strip()


def field(tag, value):
    # All three Preferences DataStore fixture entries fit a one-byte length.
    assert len(value) < 128
    return bytes([tag, len(value)]) + value


def preferences(mode):
    look = {"glass": mode != "standard", "kyantGlass": mode == "liquid",
            "frostedGlass": mode == "frosted"}
    entries = {b"videoUnlocked": b"\x08\x01",
               b"miuixAppearance": field(42, json.dumps(look).encode())}
    return b"".join(field(10, field(10, k) + field(18, v)) for k, v in entries.items())


def sample_library():
    # Silent local fixtures, shared by both versions. No external media or network.
    with tempfile.TemporaryDirectory() as folder:
        for i in range(100):
            with wave.open(str(Path(folder) / f"Track-{i:03}.wav"), "wb") as audio:
                audio.setparams((1, 2, 8000, 0, "NONE", ""))
                audio.writeframes(bytes(16000))
        adb("push", folder, "/sdcard/Music/PagerTest")
    shell("for f in /sdcard/Music/PagerTest/*.wav; do am broadcast "
          "-a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file://$f >/dev/null; done")


def run_case(mode, build, directory):
    name = f"{mode}-{build}"
    # CI worktrees can have distinct debug certificates. Use identical clean
    # installs on this ephemeral emulator, retaining the shared MediaStore.
    if shell(f"pm path {PACKAGE} || true").startswith("package:"):
        adb("uninstall", PACKAGE)
    adb("install", str(Path(directory) / APK))
    shell(f"am force-stop {PACKAGE}")
    shell(f"run-as {PACKAGE} mkdir -p files/datastore shared_prefs")
    for path, data in {
        "files/datastore/nr_md3_v1.preferences_pb": preferences(mode),
        "shared_prefs/quick_start.xml": b'<map><boolean name="shown" value="true"/></map>',
        "shared_prefs/app_updates.xml": b'<map><string name="frequency">OFF</string></map>',
    }.items():
        adb("shell", f"run-as {PACKAGE} sh -c 'cat > {path}'", data=data)
    shell(f"pm grant {PACKAGE} android.permission.POST_NOTIFICATIONS")
    shell(f"pm grant {PACKAGE} android.permission.READ_MEDIA_AUDIO")
    adb("logcat", "-c")
    shell(f"am start -W -n {PACKAGE}/com.novel.book.app.ReaderActivity")
    time.sleep(12)
    # 720x1520, gestural navigation. Film and Settings expand the dock.
    taps = "input tap 180 1420; input tap 290 1420; input tap 400 1420; input tap 580 1420; input tap 95 1420"
    # Warm the five roots separately so shader compilation and the cold start
    # are not part of the rapid input measurement.
    for tap in taps.split("; "):
        shell(tap)
        time.sleep(2)
    time.sleep(3)
    (REPORT / f"{name}-start.png").write_bytes(adb("exec-out", "screencap", "-p"))
    trace = f"/data/misc/perfetto-traces/{name}.perfetto-trace"
    if mode == "glass":
        shell(f"perfetto --background -o {trace} -t 20s -b 16mb sched freq gfx view am wm dalvik")
    shell(f"dumpsys gfxinfo {PACKAGE} reset")
    start = time.monotonic()
    shell(f"for i in 1 2 3 4 5; do {taps}; sleep 0.5; done")
    shell("for i in 1 2 3; do input swipe 630 830 80 830 150; input swipe 80 830 630 830 150; done")
    time.sleep(2)
    gfx = shell(f"dumpsys gfxinfo {PACKAGE} framestats")
    memory = shell(f"dumpsys meminfo {PACKAGE}")
    (REPORT / f"{name}-gfx.txt").write_text(gfx)
    (REPORT / f"{name}-memory.txt").write_text(memory)
    (REPORT / f"{name}-end.png").write_bytes(adb("exec-out", "screencap", "-p"))
    log = shell("logcat -d -s AndroidRuntime")
    (REPORT / f"{name}-log.txt").write_text(log)
    if mode == "glass":
        time.sleep(max(0, 22 - (time.monotonic() - start)))
        subprocess.run(["adb", "pull", trace, str(REPORT)], check=False)
    if ("FATAL EXCEPTION" in log and f"Process: {PACKAGE}," in log) or PACKAGE not in shell("dumpsys window | grep mCurrentFocus"):
        raise RuntimeError(f"Check foreground activity and log for {name}")

    def metric(pattern, text=gfx):
        match = re.search(pattern, text)
        return match[1] if match else "n/a"

    values = [name, metric(r"Total frames rendered:\s*(\d+)"), metric(r"Janky frames:\s*([^\n]+)"),
              metric(r"95th percentile:\s*(\d+ms)"), metric(r"99th percentile:\s*(\d+ms)"),
              metric(r"TOTAL PSS:\s*(\d+)", memory)]
    print("::notice::Pager frames / jank / P95 / P99 / PSS KiB " + " | ".join(values), flush=True)
    with (REPORT / "summary.md").open("a") as out:
        out.write("| " + " | ".join(values) + " |\n")


if __name__ == "__main__":
    if os.getenv("GITHUB_ACTIONS") != "true" or "1" not in (
        shell("getprop ro.kernel.qemu"), shell("getprop ro.boot.qemu")
    ):
        raise SystemExit("Requires an isolated Actions emulator")
    REPORT.mkdir(exist_ok=True)
    (REPORT / "summary.md").write_text(
        "## Pager — API 35, SwiftShader, 25 taps and 6 swipes\n\n"
        "|Case|Frames|Janky|P95|P99|PSS KiB|\n|---|---:|---:|---:|---:|---:|\n")
    shell("wm size 720x1520; wm density 280; settings put system screen_off_timeout 600000")
    shell("cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural")
    shell("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard")
    sample_library()
    for mode in ("glass", "standard", "frosted", "liquid"):
        for build, directory in zip(("before", "after"), sys.argv[1:]):
            run_case(mode, build, directory)
