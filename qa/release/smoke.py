"""Android integration smoke using synthetic queries and the packaged public PDFs."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PACKAGE = "com.mokhalad.ps1engineer"
REMOTE = "/sdcard/ps1-smoke.xml"


def adb(*command: str, timeout: int = 20) -> str:
    return subprocess.check_output(
        ["adb", *command], text=True, timeout=timeout, stderr=subprocess.STDOUT
    ).strip()


def screen():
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


launch()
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
