"""Gets the Android app from the live website the way a visitor does, on an emulator.

    python3 .github/scripts/app_download_check.py https://grably-downloader-server.vercel.app

Opens the site in Chrome, taps "Download for Android", allows installs from the browser, installs
Grably and opens it. Then shares a video link to Grably, taps Download in the popup and waits for the
video in the gallery. That covers the button, the install steps written on the page and the signed app.

Needs adb and a running emulator (.github/workflows/app-download-check.yml starts one). Google shows
only test ads on emulators, and this script never taps inside an ad. Screenshots go to
app-download-check/.
"""
import hashlib
import re
import subprocess
import sys
import time
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import NamedTuple

from live_check import SAMPLES, UA

BASE = (sys.argv[1] if len(sys.argv) > 1 else "https://grably-downloader-server.vercel.app").rstrip("/")
ROOT = Path(__file__).resolve().parents[2]
SHOTS = ROOT / "app-download-check"
APP = "com.grabbly.downloader"
CHROME = "com.android.chrome"
# Questions phones ask in between. Never answered inside Grably itself, where they could be part of an ad.
# "Wait" is for "Pixel Launcher isn't responding", which a slow emulator shows after starting.
INTERRUPTIONS = r"^(No thanks|Not now|Got it|Use without an account|Accept & continue|Allow|Wait)$"

problems = []


class Node(NamedTuple):
    text: str
    package: str
    x: int
    y: int


def adb(*args: str, timeout: int = 90) -> str:
    try:
        r = subprocess.run(["adb", *args], capture_output=True, timeout=timeout)
    except subprocess.TimeoutExpired:
        return ""
    return (r.stdout + r.stderr).decode(errors="replace").strip()


def say(text: str) -> None:
    print(text, flush=True)


def passed(text: str) -> None:
    say("PASS " + text)


def problem(text: str) -> None:
    say("FAIL " + text)
    problems.append(text)


def shot(name: str) -> None:
    SHOTS.mkdir(exist_ok=True)
    number = len(list(SHOTS.glob("*.png"))) + 1
    png = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60).stdout
    (SHOTS / f"{number:02d}-{name}.png").write_bytes(png)


def screen() -> list[Node]:
    """Everything on the screen that has a text or a description."""
    for _ in range(4):
        found = re.search(r"<\?xml.*</hierarchy>", adb("exec-out", "uiautomator", "dump", "/dev/tty"), re.S)
        if found:
            break
        time.sleep(1)
    else:
        return []
    nodes = []
    for n in ET.fromstring(found.group(0)).iter("node"):
        text = (n.get("text") or n.get("content-desc") or "").strip()
        x1, y1, x2, y2 = map(int, re.findall(r"-?\d+", n.get("bounds")))
        if text and x2 > x1 and y2 > y1:
            nodes.append(Node(text, n.get("package") or "", (x1 + x2) // 2, (y1 + y2) // 2))
    return nodes


def texts(nodes: list[Node]) -> str:
    return " | ".join(dict.fromkeys(n.text[:120] for n in nodes))


def find(nodes: list[Node], pattern: str, package: str = "") -> Node | None:
    return next((n for n in nodes if re.search(pattern, n.text) and package in n.package), None)


def tap(node: Node) -> None:
    adb("shell", "input", "tap", str(node.x), str(node.y))


def wait_for(pattern: str, package: str = "", seconds: int = 60) -> Node | None:
    """The first thing on the screen that matches. Answers unrelated questions on the way."""
    end = time.monotonic() + seconds
    nodes: list[Node] = []
    while time.monotonic() < end:
        nodes = screen()
        if node := find(nodes, pattern, package):
            return node
        question = next((n for n in nodes if re.search(INTERRUPTIONS, n.text) and n.package != APP), None)
        if question:
            say(f"     (answering {question.text!r} from {question.package})")
            tap(question)
        time.sleep(1)
    say(f"     Waited {seconds}s for {pattern!r}. On the screen: {texts(nodes)[:1500]}")
    return None


class Stop(Exception):
    """A step that the ones after it need didn't work."""


def need(node: Node | None, step: str) -> Node:
    if node is None:
        shot("stopped")
        raise Stop(step)
    passed(step)
    return node


def fetch(address: str) -> bytes:
    with urllib.request.urlopen(urllib.request.Request(address, headers=UA), timeout=120) as r:
        return r.read()


def crashes() -> str:
    """What the phone logged if Grably crashed or stopped responding."""
    log = adb("logcat", "-d", "-b", "crash")
    frozen = [ln for ln in adb("logcat", "-d", "-b", "events", "-s", "am_anr").splitlines() if APP in ln]
    return (log if APP in log else "") + "\n".join(frozen)


def check_running(step: str) -> None:
    resumed = adb("shell", "dumpsys activity activities | grep -E 'ResumedActivity'")
    if crash := crashes():
        problem(f"{step}: the app crashed\n{crash[-3000:]}")
    elif APP not in resumed:
        problem(f"{step}: the app isn't on the screen any more ({resumed[:300]})")
    else:
        passed(f"{step}: open, no crash")


def main() -> None:
    # The file behind the button is the newest one in public/download
    newest = max((ROOT / "public" / "download").glob("Grably-*.apk"),
                 key=lambda p: [int(x) for x in re.findall(r"\d+", p.name)])
    version = newest.stem.removeprefix("Grably-")
    link = re.search(r'href="(download/[^"]+\.apk)"', fetch(BASE + "/").decode())
    if link and link.group(1) == f"download/{newest.name}":
        passed(f"the home page's button leads to {link.group(1)}")
    else:
        problem(f"the home page's button leads to {link.group(1) if link else 'nothing'}, expected {newest.name}")
    same = hashlib.sha256(fetch(f"{BASE}/download/{newest.name}")).digest() == hashlib.sha256(newest.read_bytes()).digest()
    (passed if same else problem)(f"the live {newest.name} is the file in public/download, byte for byte")

    phone = adb("shell", "getprop ro.build.version.release") + ", " + adb("shell", "getprop ro.product.model")
    say(f"\nOn a phone with Android {phone}")
    adb("uninstall", APP)
    adb("shell", "settings", "put", "global", "hide_error_dialogs", "1")
    for _ in range(12):  # until the home screen has loaded and nothing covers it
        time.sleep(5)
        if not (busy := find(screen(), r"isn't responding")):
            break
        say(f"     (the emulator is still starting: {busy.text})")
        if wait := find(screen(), r"^(Wait|Close app)$"):
            tap(wait)
    adb("logcat", "-b", "all", "-c")
    # Skip Chrome's welcome screens, as on a phone that has been used before
    adb("shell", "echo 'chrome --disable-fre --no-first-run --no-default-browser-check' > /data/local/tmp/chrome-command-line")
    adb("shell", "am", "set-debug-app", "--persistent", CHROME)

    get_the_file(link, newest)
    install(version)
    use_it()


def get_the_file(link, newest: Path) -> None:
    address = BASE + "/" if link else f"{BASE}/download/{newest.name}"
    started = adb("shell", "am", "start", "-W", "-a", "android.intent.action.VIEW", "-d", address, "-p", CHROME)
    if "Status: ok" not in started:
        say(f"     Starting Chrome: {started[:600]}")
    if link:
        need(wait_for(r"^Paste a video link to download it", CHROME, 90), "the website opens in Chrome")
        shot("website")
        button = None
        for _ in range(5):  # a short screen may need a little scrolling
            if button := find(screen(), r"^Download for Android", CHROME):
                break
            adb("shell", "input swipe 540 1300 540 900 400")
            time.sleep(2)
        tap(need(button, "the page shows the Download for Android button"))
        time.sleep(1.5)
        shot("button-tapped")

    # Chrome asks before it keeps an app file
    if ask := wait_for(r"^(Download anyway|Keep|OK|Download)$", CHROME, 30):
        say(f"     Chrome asks: {texts(screen())[:600]}")
        shot("chrome-asks")
        tap(ask)
    opened = wait_for(r"^Open$", CHROME, 45)
    if not opened:  # its message is gone already: use Chrome's list of downloads
        menu = wait_for(r"^(Customize and control Google Chrome|More options)", CHROME, 15)
        if menu:
            tap(menu)
            if downloads := wait_for(r"^Downloads$", CHROME, 15):
                tap(downloads)
        opened = wait_for(re.escape(newest.stem), CHROME, 45)
    shot("downloaded")
    tap(need(opened, "Chrome downloads the file and offers to open it"))


def install(version: str) -> None:
    installer = "packageinstaller"
    first = need(wait_for(r"^(Settings|Install|Update)$", installer, 60), "Android opens the file")
    if first.text == "Settings":
        say(f"     Android asks: {texts(screen())[:600]}")
        shot("android-asks")
        tap(first)
        allow = need(wait_for(r"^Allow from this source", "com.android.settings", 30), "Android asks to allow installs from Chrome")
        tap(allow)
        time.sleep(2)
        shot("allowed")
        if find(screen(), r"^Allow from this source", "com.android.settings"):
            adb("shell", "input", "keyevent", "4")  # back
        first = need(wait_for(r"^(Install|Update)$", installer, 30), "back at the installer after allowing it")
    shot("install")
    tap(first)
    opened = need(wait_for(r"^Open$", installer, 120), "Grably installs")
    installed = re.search(r"versionName=(\S+)", adb("shell", "dumpsys", "package", APP))
    found = installed.group(1) if installed else "nothing"
    (passed if found == version else problem)(f"installed version {found}, the page says {version}")
    shot("installed")
    tap(opened)


def use_it() -> None:
    need(wait_for(r"^(All Videos Download|Get started|Video Downloader)", APP, 60), "Grably opens")
    shot("opened")
    if start := find(screen(), r"^Get started", APP):
        tap(start)
    time.sleep(25)  # long enough for the ads and everything else at start-up to have run
    shot("home")
    say(f"     Home: {texts(screen())[:600]}")
    check_running("after half a minute")

    # Share a video link to Grably from another app. Samples may disappear, so try a few.
    samples = [SAMPLES[p][0] for p in ("X", "Twitch", "TikTok", "Pinterest")]
    adb("shell", "input", "keyevent", "3")  # home
    for link in samples:
        adb("shell", f"am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT '{link}' "
                     f"-n {APP}/.ui.quick.QuickDownloadActivity")
        if button := wait_for(r"^Download(,|$)", APP, 60):
            break
        shot("no-video")
        adb("shell", "input", "keyevent", "4")
    say(f"     Popup: {texts(screen())[:400]}")
    shot("popup")
    tap(need(button, f"sharing {link} to Grably shows the popup with the Download button"))
    time.sleep(2)
    shot("popup-downloading")
    saved = ""
    for _ in range(45):
        listing = adb("shell", "ls -l /sdcard/Movies/Grably/ 2>/dev/null")
        done = [ln for ln in listing.splitlines() if ln.endswith(".mp4") and ".pending" not in ln]
        if done:
            saved = done[0]
            break
        if question := find(screen(), INTERRUPTIONS, "permissioncontroller"):
            tap(question)
        time.sleep(2)
    if not saved:
        problem("the shared video didn't arrive in the gallery")
    else:
        size = int(saved.split()[4])
        (passed if size > 50_000 else problem)(f"the video is in the gallery ({size:,} bytes)")
    if crash := crashes():
        problem(f"the app crashed\n{crash[-3000:]}")


if __name__ == "__main__":
    try:
        main()
    except Stop as step:
        problem(f"stopped, this didn't happen: {step}")
        if crash := crashes():
            say(crash[-3000:])
    if problems:
        say("\nBroken:\n" + "\n".join(f"- {p}" for p in problems))
        sys.exit(1)
    say("\nThe website's download button works from start to finish")
