#!/usr/bin/env python3
"""Exercise Nodroid Search on an explicitly selected disposable Android emulator."""

import argparse
import os
import re
import subprocess
import sys
import time
import uuid
import xml.etree.ElementTree as ET


PACKAGE = "org.nodroid.search"


def check(condition, message):
    if not condition:
        raise RuntimeError(message)


def bounds(node):
    return tuple(map(int, re.findall(r"-?\d+", node.get("bounds"))))


class Emulator:
    def __init__(self, adb, serial):
        check(re.fullmatch(r"emulator-[0-9]+", serial), "Select an emulator-NNNN serial")
        self.cmd = [adb, "-s", serial, "shell"]
        self.xml = "/data/local/tmp/nodroid-{}.xml".format(uuid.uuid4().hex)
        check(any(self.shell("getprop", prop).strip() == "1"
                  for prop in ("ro.kernel.qemu", "ro.boot.qemu")), "Expected an emulator")

    def shell(self, *args):
        return subprocess.check_output(self.cmd + list(map(str, args)), text=True, timeout=30)

    def restart(self):
        result = self.shell("am", "start", "-W", "-S", "-n", PACKAGE + "/.MainActivity")
        check("Status: ok" in result, "Could not start Nodroid Search. " + result)

    def screen(self):
        # Dump to a private filename because /dev/tty is unavailable on some images.
        for _ in range(3):
            result = self.shell(f"uiautomator dump {self.xml} && cat {self.xml} ; rm -f {self.xml}")
            if "<hierarchy" in result:
                tree = ET.fromstring(result[result.index("<hierarchy"):])
                nodes = [n for n in tree.iter("node") if n.get("package") == PACKAGE]
                if nodes:
                    return nodes
            time.sleep(0.3)
        raise RuntimeError("Nodroid is not visible. Check the foreground app and lock screen.")

    def find(self, description, prefix=False):
        previous = None
        for _ in range(8):
            nodes = self.screen()
            for node in nodes:
                desc = node.get("content-desc", "")
                if desc == description or (prefix and desc.startswith(description)):
                    return node
            # Allow a second read for asynchronous proposal validation.
            current = [(n.get("content-desc"), n.get("bounds")) for n in nodes]
            if current == previous:
                break
            previous = current
            scroll = next((n for n in nodes if n.get("scrollable") == "true"), None)
            if scroll is None:
                time.sleep(0.4)
                continue
            left, top, right, bottom = bounds(scroll)
            x = (left + right) // 2
            margin = (bottom - top) // 4
            self.shell("input", "swipe", x, bottom - margin, x, top + margin, 300)
        visible = [n.get("content-desc") for n in nodes if n.get("content-desc")]
        raise RuntimeError(f"Missing {description!r}. Visible controls: {visible}")

    def tap(self, description):
        node = self.find(description)
        check(node.get("enabled") == "true", f"{description} is disabled")
        left, top, right, bottom = bounds(node)
        self.shell("input", "tap", (left + right) // 2, (top + bottom) // 2)

    def first_app(self):
        return self.find("Open ", prefix=True).get("content-desc")[len("Open "):]

    def preview_first(self, column):
        text = self.find(column).get("text", "")
        match = re.match(r"1\. (.+)", text)
        check(match, f"Expected ranked results for {column}, got {text!r}")
        return match.group(1)


def exercise(device):
    device.restart()
    device.tap("Ranking request")
    device.shell("input", "text", "Do%smy%slaundry")
    if "mInputShown=true" in device.shell("dumpsys", "input_method"):
        device.shell("input", "keyevent", "BACK")
    check(device.find("Ranking request").get("text") == "Do my laundry",
          "Could not type the unsupported request")
    device.tap("Preview")
    device.find("Request error")
    print("PASS Unsupported request rejected", flush=True)

    device.restart()
    original = device.first_app()
    device.restart()
    device.tap("Try example")
    request = device.find("Ranking request").get("text")
    device.tap("Preview")
    before = device.preview_first("Before")
    after = device.preview_first("After")
    check(before == original, f"Preview baseline {before!r} differs from {original!r}")
    check(request == f"Put {after} first", f"Preview does not follow the request {request!r}")
    check(after != original, "Example did not change the first result")
    print(f"PASS Preview shows {original!r} → {after!r}", flush=True)

    device.tap("Cancel")
    check(device.first_app() == original, "Cancel changed the search order")
    print("PASS Cancel kept the original order", flush=True)

    device.restart()
    device.tap("Try example")
    device.tap("Preview")
    check(device.preview_first("After") == after, "Repeated proposal was inconsistent")
    device.tap("Apply change")
    check(device.first_app() == after, "Applied order differs from preview")
    device.restart()
    check(device.first_app() == after, "Applied order lost after restart")
    print("PASS Applied order survives restart", flush=True)

    device.restart()
    device.tap("Undo")
    check(device.first_app() == original, "Undo did not restore original order")
    device.restart()
    check(device.first_app() == original, "Undo lost after restart")
    print("PASS Undo survives restart", flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("serial", help="Disposable test emulator, e.g. emulator-5554")
    parser.add_argument("--adb", default=os.environ.get("ADB", "adb"))
    args = parser.parse_args()
    try:
        exercise(Emulator(args.adb, args.serial))
    except (OSError, RuntimeError, subprocess.SubprocessError, ET.ParseError) as exc:
        sys.exit(f"FAIL {exc}")
