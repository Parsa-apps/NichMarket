#!/usr/bin/env python3
"""Read-only checkout launch smoke on a brand-new emulator, no store sign-in or purchase."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PKG = "com.parsaapps.nichmarket"
MARKET = "ir.mservices.market"


def adb(*args, check=True, timeout=30):
    return subprocess.run(["adb", *args], check=check, timeout=timeout,
                          text=True, capture_output=True).stdout


def dump():
    adb("shell", "rm", "-f", "/sdcard/nm-probe.xml", check=False)
    adb("shell", "uiautomator", "dump", "/sdcard/nm-probe.xml", check=False)
    raw = adb("exec-out", "cat", "/sdcard/nm-probe.xml", check=False)
    try:
        return list(ET.fromstring(raw).iter("node"))
    except ET.ParseError:
        return []


def tap_matching(nodes, phrase):
    # Only ever tap a visible target inside the test application, never Myket UI.
    for node in nodes:
        if node.attrib.get("package") != PKG:
            continue
        label = " ".join((node.attrib.get("text", ""), node.attrib.get("content-desc", "")))
        if phrase not in label:
            continue
        bounds = re.findall(r"\d+", node.attrib.get("bounds", ""))
        if len(bounds) != 4:
            continue
        x1, y1, x2, y2 = map(int, bounds)
        if x2 <= x1 or y2 <= y1:
            continue
        adb("shell", "input", "tap", str((x1+x2)//2), str((y1+y2)//2))
        return True
    return False


def sizes():
    output = adb("shell", "wm", "size")
    matches = re.findall(r"(\d+)x(\d+)", output)
    return tuple(map(int, matches[-1]))


def bring_into_view(phrase, attempts=8):
    width, height = sizes()
    for _ in range(attempts):
        nodes = dump()
        if tap_matching(nodes, phrase):
            return True
        adb("shell", "input", "swipe", str(width//2), str(int(height*.78)),
            str(width//2), str(int(height*.30)), "400")
        time.sleep(.5)
    return False


def main():
    # Explicit initialization of the official store on the clean emulator;
    # no account credentials, onboarding or store UI interactions.
    adb("shell", "monkey", "-p", MARKET, "-c", "android.intent.category.LAUNCHER",
        "1", check=False)
    time.sleep(5)
    adb("shell", "am", "start", "-W", "-n", f"{PKG}/{PKG}.MainActivity")
    time.sleep(8)
    if not bring_into_view("آزمون‌های عمومی استخدامی"):
        raise SystemExit("INCONCLUSIVE: could not locate the public category in the fresh app UI")
    time.sleep(1)
    if not bring_into_view("خرید از مایکت"):
        raise SystemExit("INCONCLUSIVE: paid package button not visible in test app")
    print("Tapped one non-consumable purchase button; NO further checkout taps.", flush=True)
    end = time.monotonic() + 40
    last_error = None
    while time.monotonic() < end:
        nodes = dump()
        top = adb("shell", "dumpsys", "activity", "activities", check=False)
        active = [line.strip() for line in top.splitlines()
                  if "mResumedActivity:" in line or "topResumedActivity=" in line]
        if any(MARKET + "/" in line for line in active) and any(
                n.attrib.get("package") == MARKET for n in nodes):
            print("OFFICIAL_STORE_UI_OPENED: Myket is foreground after tapping the signed app's buy button.")
            print("No account login, checkout confirmation, payment, receipt or restore test was performed.")
            adb("shell", "input", "keyevent", "KEYCODE_BACK", check=False)
            return
        for n in nodes:
            label = n.attrib.get("text", "")
            if n.attrib.get("package") == PKG and (
                    "اتصال به مایکت برقرار نشد" in label or
                    "خرید از مایکت انجام نشد" in label or
                    "شروع خرید مایکت ناموفق" in label or
                    "خطا در تأیید صحت خرید" in label):
                last_error = label
                # Do not keep probing checkout after explicit billing failure.
                break
        if last_error:
            raise SystemExit("APP_BILLING_ERROR: " + last_error)
        time.sleep(1)
    raise SystemExit("INCONCLUSIVE: no visible official Myket checkout within 40 seconds on this fresh, unauthed CI emulator")


if __name__ == "__main__":
    main()
