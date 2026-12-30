"""Android integration smoke using synthetic queries and the packaged public PDFs."""
import re
import struct
import subprocess
import tempfile
from pathlib import Path
import time
import xml.etree.ElementTree as ET

PACKAGE = "com.mokhalad.ps1engineer"
REMOTE = "/sdcard/ps1-smoke.xml"


def adb(*command: str, timeout: int = 20) -> str:
    return subprocess.check_output(
        ["adb", *command], text=True, timeout=timeout, stderr=subprocess.STDOUT
    ).strip()


def screen():
    adb("shell", "rm", "-f", REMOTE)
    adb("shell", "uiautomator", "dump", REMOTE, timeout=15)
    raw = adb("exec-out", "cat", REMOTE)
    return list(ET.fromstring(raw).iter("node"))


def ui(wait_for, description: str, timeout: int = 55):
    until = time.monotonic() + timeout
    last = []
    while time.monotonic() < until:
        try:
            last = screen()
            item = next((node for node in last if wait_for(node.attrib)), None)
            if item is not None:
                return item.attrib
        except (subprocess.SubprocessError, ET.ParseError):
            pass
        time.sleep(0.8)
    observed = [node.get("text") for node in last if node.get("text")]
    raise AssertionError(f"Could not find {description!r}. Observed: {observed[:30]}")


def label(*values):
    return ui(lambda node: node.get("text") in values or node.get("content-desc") in values, repr(values))


def tap(node):
    coordinates = [int(x) for x in re.findall(r"\d+", node["bounds"])]
    x1, y1, x2, y2 = coordinates
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    time.sleep(0.4)


def enter(query):
    tap(ui(lambda node: node.get("class") == "android.widget.EditText", "search query field"))
    adb("shell", "input", "text", query)


def launch():
    adb("shell", "am", "force-stop", PACKAGE)
    adb("shell", "am", "start", "-W", "-n", f"{PACKAGE}/.MainActivity")


def blue_background_edges():
    # An incomplete ADB frame must not be mistaken for a rendering regression.
    # Retry only capture failures; return actual pixels and keep all assertions.
    last_error = None
    for attempt in range(5):
        try:
            data = subprocess.check_output(["adb", "exec-out", "screencap"], timeout=20)
            if len(data) < 12:
                raise ValueError(f"Truncated screenshot header: {len(data)} bytes")
            width, height, format_code = struct.unpack_from("<III", data)
            start = len(data) - width * height * 4
            if not (0 < width <= 8192 and 0 < height <= 8192 and
                    format_code in (1, 2) and start in (12, 16)):
                raise ValueError(f"Incomplete/invalid RGBA frame: {width}x{height}, "
                                 f"format={format_code}, bytes={len(data)}, header={start}")
            break
        except (subprocess.SubprocessError, ValueError, struct.error) as error:
            last_error = error
            print(f"Screenshot capture retry {attempt + 1}/5: {error}", flush=True)
            time.sleep(2)
    else:
        raise AssertionError(f"Persistent ADB screenshot failure: {last_error}")
    y = int(height * 0.29)

    def pixel(x):
        offset = start + (y * width + x) * 4
        return tuple(data[offset:offset + 3])

    return pixel(5), pixel(width - 6)


launch()
label("⚙ الإعدادات", "⚙ Settings")
left, right = blue_background_edges()
assert right[2] >= right[0] + 48 and right[2] > left[2] + 25, (left, right)
tap(label("القراءات", "Readings"))
time.sleep(1)
assert blue_background_edges() == (left, right), "Blue theme background moved across tabs"
print("Appearance: fresh launch uses the blue gradient, fixed across tabs.")

tap(label("الصمامات", "Valves"))
tap(label("سجل الصمامات", "Valve register"))
label("المعروض: 144 من 144", "Showing 144 of 144")
print("Stage 1: fresh valve seed contains all 144 display records.")

tap(label("المخططات", "Diagrams"))
tap(label("المخططات الفنية", "Diagrams"))
label("منطقة 36", "Zone 36")
enter("F22")
tap(label("بحث", "Search"))
ui(
    lambda n: bool(re.match(r"(?:نتائج|Matches):\s*[1-9]", n.get("text", ""))),
    "at least one whole-token diagram match",
    timeout=70,
)
print("Stage 2: on-screen search returned a reference diagram match.")

launch()
tap(label("المخططات", "Diagrams"))
tap(label("الدليل الفني", "Technical guide"))
label("1 / 8")
tap(label("بحث في الدليل", "Search guide"))
enter("tank")
tap(label("بحث", "Search"))
ui(
    lambda n: bool(re.match(r"(?:الصفحات المطابقة|Matching pages):\s*[1-9]", n.get("text", ""))),
    "a matching page from the bundled guide",
    timeout=70,
)
print("Stage 3: the bundled eight-page guide opened and returned text matches.")


# Start from a cold activity before the gallery check.
launch()
size = adb("shell", "wm", "size").splitlines()[-1]
width, height = [int(x) for x in re.search(r"(\d+)x(\d+)", size).groups()]


def gallery_control(*values):
    for _ in range(9):
        for node in screen():
            if node.get("text") not in values:
                continue
            _, top, _, bottom = [int(x) for x in re.findall(r"\d+", node.get("bounds", ""))]
            if int(height * .10) < top < bottom < int(height * .79):
                return node.attrib
        x = str(width // 2)
        adb("shell", "input", "swipe", x, str(int(height * .75)),
            x, str(int(height * .60)), "350")
        time.sleep(.45)
    raise AssertionError(f"Gallery control never reached the unobstructed viewport: {values}")


def bottom_tab(*values):
    def anchored(node):
        if node.get("text") not in values:
            return False
        coords = re.findall(r"\d+", node.get("bounds", ""))
        return len(coords) == 4 and int(coords[1]) >= int(height * .85)

    return ui(anchored, "bottom tab " + repr(values))


tap(bottom_tab("الرئيسية", "Home"))
tap(label("⚙ الإعدادات", "⚙ Settings"))
target = gallery_control("أقواس", "Arcs")
label("أزرق عميق", "Deep Blue")
label("أمواج", "Waves")
tap(target)
gallery_control("العودة للخلفية السابقة", "Use previous background")
adb("shell", "input", "keyevent", "KEYCODE_BACK")
tap(bottom_tab("الرئيسية", "Home"))
time.sleep(1)
arcs = blue_background_edges()
assert arcs != (left, right), "Selecting the built-in Arcs photo did not change the background"
print("Appearance: Arcs renders after choosing it from the settings gallery.", flush=True)

tap(bottom_tab("القراءات", "Readings"))
time.sleep(1)
assert blue_background_edges() == arcs, "The selected photo moved across tabs"
print("Appearance: Arcs stays fixed across Home and Readings.", flush=True)

launch()
tap(bottom_tab("الرئيسية", "Home"))
time.sleep(1)
assert blue_background_edges() == arcs, "The selected wallpaper was not restored after restart"
print("Appearance: Arcs is restored after force-stop/relaunch.", flush=True)


# Exercise the same Android document picker the user sees, with no plant data.
# A static marker AND inline JavaScript interaction establish actual WebView rendering.
def open_simulator():
    launch()
    tap(label("المخططات", "Diagrams"))
    tap(label("محاكي الضخ", "Hydraulic simulator"))
    label("إعادة ضبط", "Reset")


def select_download(filename):
    # ACTION_OPEN_DOCUMENT normally opens Recent or the last visited folder.
    # Browse to Downloads if necessary; the test never injects app-private files.
    def matches(node):
        return node.get("text") == filename or node.get("content-desc") == filename

    try:
        item = ui(matches, filename, timeout=8)
    except AssertionError:
        tap(ui(lambda n: n.get("content-desc") in
               ("Show roots", "Open navigation drawer", "عرض الجذور", "فتح درج التنقل"),
               "DocumentsUI navigation drawer"))
        tap(label("Downloads", "التنزيلات", "عمليات التنزيل"))
        item = ui(matches, filename, timeout=35)
    tap(item)


fixture = """<!doctype html><html><head><meta charset="utf-8">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'">
<meta name="viewport" content="width=device-width,initial-scale=1">
</head><body style="background:#fff;color:#111">
<p>PS1 offline test ready</p><button id="action">Run local test</button>
<p id="result">Waiting</p><p id="network">Checking offline boundary</p>
<script>fetch('https://example.invalid/ps1-smoke').then(() => {
  document.getElementById('network').textContent = 'Unexpected network access';
}).catch(() => { document.getElementById('network').textContent = 'Network access blocked'; });
document.getElementById('action').onclick = () => {
  document.getElementById('result').textContent = 'PS1 local test passed';
};</script></body></html>"""
with tempfile.TemporaryDirectory() as tmp:
    good = Path(tmp, "ps1-smoke-simulator.html")
    invalid = Path(tmp, "ps1-smoke-invalid.html")
    good.write_text(fixture, encoding="utf-8")
    invalid.write_text("<html><body>Invalid fixture</body></html>", encoding="utf-8")
    adb("shell", "mkdir", "-p", "/sdcard/Download")
    for f in (good, invalid):
        adb("push", str(f), "/sdcard/Download/" + f.name)
        adb("shell", "am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE",
            "-d", "file:///sdcard/Download/" + f.name)
    open_simulator()
    tap(label("استيراد المحاكي", "Import simulator"))
    select_download(good.name)
    label("PS1 offline test ready")
    label("Network access blocked")
    tap(label("Run local test"))
    label("PS1 local test passed")
    print("Simulator: user document picker, validated import, render and offline scripting passed.", flush=True)

    tap(label("إعادة ضبط", "Reset"))
    label("Waiting")
    tap(label("استبدال المحاكي", "Replace simulator"))
    select_download(invalid.name)
    ui(lambda n: "تعذر فتح الملف" in n.get("text", "") or
       "Could not open the file" in n.get("text", ""), "invalid replacement warning")
    label("PS1 offline test ready")

    # Delete the external source: launch must use the stored, validated private copy.
    adb("shell", "rm", "-f", "/sdcard/Download/" + good.name)
    open_simulator()
    label("PS1 offline test ready")
    tap(label("Run local test"))
    label("PS1 local test passed")
    adb("shell", "rm", "-f", "/sdcard/Download/" + invalid.name)
    print("Simulator: rejected replacement preserves previous file; saved simulator reloads offline.", flush=True)
