"""Smoke-test the real built UI using loopback-only assets."""
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from threading import Thread
from urllib.parse import urlparse
import os
import shutil

from playwright.sync_api import sync_playwright

root = Path(__file__).resolve().parents[1] / "dist"
assert root.is_dir()
server = ThreadingHTTPServer(("127.0.0.1", 0), partial(SimpleHTTPRequestHandler, directory=str(root)))
port = server.server_address[1]
Thread(target=server.serve_forever, daemon=True).start()


def route_local(route):
    url = urlparse(route.request.url)
    if url.hostname == "127.0.0.1" and url.port == port:
        route.continue_()
    else:
        route.abort()


try:
    with sync_playwright() as pw:
        executable = os.environ.get("PS1_CHROME") or shutil.which("google-chrome")
        browser = pw.chromium.launch(
            executable_path=executable,
            headless=True,
            args=["--no-sandbox", "--disable-dev-shm-usage"],
        )
        context = browser.new_context(
            viewport={"width": 412, "height": 892},
            locale="ar-IQ",
            service_workers="allow",
            is_mobile=True,
            has_touch=True,
        )
        # Blocking service workers via Playwright would inject a script into
        # the opaque sandbox. Use normal browser semantics and local assets.
        context.route("**/*", route_local)
        page = context.new_page()
        errors = []
        page.on("pageerror", lambda error: errors.append(str(error)))
        page.goto(f"http://127.0.0.1:{port}/", wait_until="domcontentloaded")
        page.get_by_role("tab", name="المخططات", exact=True).or_(
            page.get_by_role("tab", name="Diagrams", exact=True)
        ).click(timeout=20000)
        page.get_by_test_id("pumping-simulator-tab").click(timeout=10000)
        iframe = page.get_by_test_id("pumping-simulator-frame")
        assert iframe.get_attribute("sandbox") == "allow-scripts"
        assert iframe.get_attribute("src") == "/simulator/PS1-Simulator-RPM.html"
        frame = page.frame_locator('[data-testid="pumping-simulator-frame"]')
        theme = frame.locator("#th")
        theme.wait_for(state="visible", timeout=10000)
        before = theme.inner_text()
        theme.click(timeout=10000)
        assert before != theme.inner_text()
        page.get_by_test_id("pumping-simulator-wide").click()
        assert iframe.is_visible()
        page.get_by_test_id("pumping-simulator-wide").click()
        assert iframe.is_visible()
        page.get_by_role("button", name="الدليل الفني", exact=True).or_(
            page.get_by_role("button", name="Technical Guide", exact=True)
        ).click()
        assert iframe.count() == 0
        page.get_by_test_id("pumping-simulator-tab").click()
        theme.wait_for(state="visible")
        print("Page JS errors:", errors[:6])
        assert not errors, errors
        print("PASS: actual app tab, sandboxed local simulator, theme toggle, wide mode, guide and simulator switching.")
        browser.close()
finally:
    server.shutdown()
    server.server_close()
