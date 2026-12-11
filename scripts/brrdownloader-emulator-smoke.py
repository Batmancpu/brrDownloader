"""Exercise brrDownloader's actual activity and Android DocumentsUI on a clean API 35 AVD.

The fixture is a synthetic one-page PDF generated in memory; the test needs no
subscription, private source, live publisher, or access to any real user's data.
"""
from datetime import datetime
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import time
import xml.etree.ElementTree as ET
from zoneinfo import ZoneInfo

APP = "com.mangoloads.downloader"
DOWNLOAD = "/sdcard/Download"
FOLDER = f"{DOWNLOAD}/Newspaper"
FIXTURE = "synthetic-edition.pdf"
EV = Path("emulator-evidence")
EV.mkdir(exist_ok=True)


def adb(*args, check=True, binary=False, timeout=40):
    result = subprocess.run(["adb", *args], check=check, capture_output=True, timeout=timeout)
    if binary:
        return result.stdout
    return result.stdout.decode(errors="replace").strip()


def tap_node(node):
    x, y, xx, yy = map(int, re.findall(r"\d+", node.attrib["bounds"]))
    if xx <= x or yy <= y:
        raise AssertionError(f"Node has no tappable bounds: {node.attrib}")
    adb("shell", "input", "tap", str((x + xx) // 2), str((y + yy) // 2))


def tree():
    xml_path = "/sdcard/brr-smoke-window.xml"
    adb("shell", "rm", "-f", xml_path)
    adb("shell", "uiautomator", "dump", xml_path, check=False)
    xml = adb("exec-out", "cat", xml_path, check=False)
    return ET.fromstring(xml)


def matching(root, *targets):
    for target in targets:
        for node in root.iter("node"):
            a = node.attrib
            if a.get("enabled") != "true":
                continue
            if target.casefold() in {a.get(k, "").casefold() for k in ("text", "content-desc", "resource-id")}:
                return node
    return None


def expect(*labels, tap=False, scroll=False, seconds=24):
    deadline = time.monotonic() + seconds
    move = 0
    while time.monotonic() < deadline:
        try:
            root = tree()
            node = matching(root, *labels)
            if node is not None:
                if tap:
                    tap_node(node)
                return
            if scroll:
                region = next((x for x in root.iter("node") if x.get("scrollable") == "true"), None)
                if region is not None:
                    x, y, xx, yy = map(int, re.findall(r"\d+", region.get("bounds")))
                    px = str((x + xx) // 2)
                    go_down = move % 6 < 3
                    p1 = str(y + (yy-y) * (8 if go_down else 2) // 10)
                    p2 = str(y + (yy-y) * (2 if go_down else 8) // 10)
                    adb("shell", "input", "swipe", px, p1, px, p2, "420")
                    move += 1
        except ET.ParseError:
            pass
        time.sleep(0.35)
    raise AssertionError(f"Android UI did not show {labels}")


def press(*labels, **kwargs):
    expect(*labels, tap=True, **kwargs)


def wait_for(fn, label, seconds=26):
    until = time.monotonic() + seconds
    while time.monotonic() < until:
        if fn():
            return
        time.sleep(0.5)
    raise AssertionError(label)


def folder_pref(expected=None):
    xml = adb("shell", "run-as", APP, "cat", "shared_prefs/settings_v3.xml", check=False)
    try:
        node = ET.fromstring(xml).find("./string[@name='folder']")
        if node is None:
            return expected is None
        return expected is not None and expected in (node.text or "")
    except ET.ParseError:
        return expected is None


def select_folder(name):
    """Choose a folder through Android's real permission dialog."""
    press(name)
    press("Use this folder", "com.google.android.documentsui:id/action_menu_select",
          "com.android.documentsui:id/action_menu_select")
    press("Allow", "android:id/button1")


def start():
    adb("shell", "am", "start", "-W", f"{APP}/.MainActivity")
    expect("brrDownloader", "BRR Downloader", "Download", "Download today's newspapers")


def make_pdf():
    draw = b"BT /F1 18 Tf 30 160 Td (Synthetic smoke-test newspaper) Tj ET\n"
    objects = [
        b"<< /Type /Catalog /Pages 2 0 R >>",
        b"<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
        b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 250 250] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>",
        b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
        b"<< /Length %d >>\nstream\n" % len(draw) + draw + b"endstream",
    ]
    data = b"%PDF-1.4\n"
    offsets = []
    for i, body in enumerate(objects, 1):
        offsets.append(len(data))
        data += b"%d 0 obj\n%s\nendobj\n" % (i, body)
    xref = len(data)
    data += b"xref\n0 6\n0000000000 65535 f \n"
    data += b"".join(b"%010d 00000 n \n" % at for at in offsets)
    data += b"trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n%d\n%%%%EOF\n" % xref
    return data


def snapshot(name, extra=False):
    (EV / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True, check=False))
    if extra:
        try:
            (EV / f"{name}-window.xml").write_text(ET.tostring(tree(), encoding="unicode"))
        except ET.ParseError:
            pass
        (EV / "logcat.txt").write_text(adb("logcat", "-d", "-t", "220", check=False))


def main(apk):
    adb("wait-for-device")
    adb("install", "-r", apk, timeout=120)
    adb("shell", "pm", "clear", APP)
    adb("shell", "svc", "wifi", "disable")
    adb("shell", "svc", "data", "disable")
    adb("shell", "input", "keyevent", "82")
    adb("shell", "mkdir", "-p", FOLDER, f"{DOWNLOAD}/BrrWrong")
    fixture = make_pdf()
    with tempfile.TemporaryDirectory() as tmp:
        f = Path(tmp) / FIXTURE
        f.write_bytes(fixture)
        adb("push", str(f), f"{FOLDER}/{FIXTURE}")
    start()
    snapshot("home")

    # Device permission must be granted by DocumentsUI, not injected into prefs.
    press("Connect Newspaper folder", "Choose Newspaper folder", "Connect folder", scroll=True)
    select_folder("BrrWrong")
    expect("brrDownloader", "BRR Downloader", "Download", "Download today's newspapers")
    assert folder_pref() and not folder_pref("BrrWrong"), "Wrong SAF folder was accepted"

    press("Connect Newspaper folder", "Choose Newspaper folder", "Connect folder", scroll=True)
    select_folder("Newspaper")
    wait_for(lambda: folder_pref("primary%3ADownload%2FNewspaper"),
             "Download/Newspaper grant was not persisted")
    print("PASS: actual DocumentsUI grant accepted only Download/Newspaper", flush=True)

    press("Settings", scroll=True)
    press("Import an existing PDF", "Import PDF from Newspaper folder", "Import PDF", scroll=True)
    press(FIXTURE, scroll=True)
    press("The Hindu")
    # Leave the date dialog on its default (today in Asia/Kolkata).
    day = datetime.fromtimestamp(int(adb("shell", "date", "+%s")), ZoneInfo("Asia/Kolkata"))
    press("OK")
    press("Save")
    final = f"{FOLDER}/{day:%d_%m_%Y}_TH_MAN.pdf"
    saved = lambda: adb("shell", f"if test -f {final}; then echo saved; fi") == "saved"
    wait_for(saved, f"The validated PDF did not appear at {final}")
    assert adb("exec-out", "cat", final, binary=True) == fixture, "Imported PDF bytes changed"
    assert adb("exec-out", "cat", f"{FOLDER}/{FIXTURE}", binary=True) == fixture, "Import changed the source file"
    print("PASS: synthetic PDF validated, copied and named via the persisted SAF grant", flush=True)

    # A fresh process must still have the permission and list its actual results.
    adb("shell", "am", "force-stop", APP)
    start()
    assert folder_pref("primary%3ADownload%2FNewspaper")
    press("Open saved newspapers", "Saved newspapers", "Saved editions", scroll=True)
    expect(Path(final).name, scroll=True)
    snapshot("saved-editions")
    print("PASS: saved edition is visible after process restart", flush=True)


if __name__ == "__main__":
    try:
        main(sys.argv[1])
    except Exception:
        snapshot("failure", extra=True)
        raise
