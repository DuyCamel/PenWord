"""Exercise PenWord with synthetic touch input on a dedicated offline AVD."""

import argparse
import re
import subprocess
import time
import xml.etree.ElementTree as ET


PACKAGE = "com.duycamel.penword"


def check(condition, message):
    if not condition:
        raise RuntimeError(message)


class PenWord:
    def __init__(self, serial):
        check(re.fullmatch(r"emulator-\d+", serial), "Expected an explicit emulator serial")
        self.serial = serial
        check(self.shell("getprop ro.kernel.qemu") == "1", "Expected a dedicated emulator")

    def shell(self, command):
        return subprocess.check_output(
            ["adb", "-s", self.serial, "shell", command],
            timeout=30,
        ).decode("utf-8").strip()

    def offline(self):
        check(self.shell("settings get global airplane_mode_on") == "1"
              and self.shell("settings get global wifi_on") == "0",
              "Enable airplane mode and disable Wi-Fi on the test AVD")

    def screen(self, label):
        for _ in range(8):
            data = subprocess.check_output(
                ["adb", "-s", self.serial, "exec-out", "uiautomator", "dump", "/dev/tty"],
                timeout=30,
            ).decode("utf-8")
            end = data.find("</hierarchy>")
            if end >= 0:
                tree = ET.fromstring(data[:end + len("</hierarchy>")])
                nodes = list(tree.iter("node"))
                check(all(n.get("package") == PACKAGE for n in nodes), "Unexpected foreground app")
                if any(n.get("text") == label for n in nodes):
                    return nodes
            time.sleep(0.5)
        raise RuntimeError(f"Timed out waiting for {label}")

    def restart(self):
        self.shell(f"am force-stop {PACKAGE} && am start -W -n {PACKAGE}/.MainActivity")
        return self.screen("Đã sẵn sàng nhận dạng tiếng Việt ngoại tuyến.")

    def add_line(self, nodes):
        pad = next(n for n in nodes if n.get("content-desc") == "Vùng nét viết")
        left, top, right, bottom = bounds(pad)
        x = left + (right - left) // 4
        y = top + (bottom - top) // 4
        h = (bottom - top) // 12
        self.shell(f"input swipe {x} {y} {x} {y + 3*h} 300; input tap {x} {y-h}; "
                   + tap(nodes, "Chốt dòng"))
        review = self.screen("Duyệt dòng nhận dạng")
        text = editor(review)
        check(text.strip() and "\n" not in text, "Missing candidate")
        self.shell(tap(review, "CHỐT DÒNG"))
        return text, self.screen("Đã lưu trên máy.")


def editor(nodes):
    return next(n.get("text") for n in nodes if n.get("class") == "android.widget.EditText")


def bounds(node):
    return list(map(int, re.findall(r"\d+", node.get("bounds"))))


def tap(nodes, label):
    button = next(n for n in nodes if n.get("text") == label and n.get("enabled") == "true")
    left, top, right, bottom = bounds(button)
    return f"input tap {(left+right)//2} {(top+bottom)//2}"


def run(device, seconds):
    device.offline()
    nodes = device.screen("Chốt dòng")
    check(any(n.get("text", "").startswith("☰ A13 · ") for n in nodes)
          and editor(nodes) == "Viết bên dưới hoặc nhập bài ở đây…",
          "Open a new empty lesson with title A13 and no subject")
    start = time.monotonic()
    lines = []
    while time.monotonic() - start < seconds:
        device.offline()
        text, nodes = device.add_line(nodes)
        lines.append(text)
        check(editor(nodes) == "\n".join(lines), "Committed text mismatch")
        if len(lines) % 10 == 0:
            nodes = device.restart()
            check(editor(nodes) == "\n".join(lines), "Restored text mismatch")
        memory = device.shell(f"dumpsys meminfo {PACKAGE}")
        pss = re.search(r"TOTAL PSS:\s*(\d+)", memory)
        print(f"elapsed={time.monotonic()-start:.1f} lines={len(lines)} "
              f"pss_kib={pss[1] if pss else 'unknown'}", flush=True)
    check(editor(device.restart()) == "\n".join(lines), "Final text mismatch")
    print(f"Verified {len(lines)} lines after restart. Export to a new DOCX and check in Word.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--seconds", type=int, default=900)
    args = parser.parse_args()
    if args.seconds < 1:
        parser.error("--seconds must be positive")
    run(PenWord(args.serial), args.seconds)
