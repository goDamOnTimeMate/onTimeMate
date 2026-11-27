"""Run the A calendar acceptance measurements on one explicitly selected USB device or emulator."""
import argparse
import hashlib
import json
import math
from pathlib import Path
import re
import subprocess
import time

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = "com.godam.tm.calendarBenchmark"
TEST = PACKAGE + ".test/androidx.test.runner.AndroidJUnitRunner"
APK = ROOT / "app/build/outputs/apk"


def measure(serial, output):
    def adb(*args, timeout=300):
        result = subprocess.run(["adb", "-s", serial, *args], capture_output=True, timeout=timeout)
        text = (result.stdout + result.stderr).decode("utf-8", "replace").strip()
        if result.returncode:
            raise RuntimeError(text)
        return text

    device = adb("shell", "getprop", "ro.product.model")
    emulator = adb("shell", "getprop", "ro.kernel.qemu") == "1"
    if not emulator and (":" in serial or "tls" in serial or "." in serial):
        raise RuntimeError("Use USB debugging; airplane mode disconnects wireless ADB.")
    day = adb("shell", "date", "+%F")
    report = {"device": device, "emulator": emulator, "api": adb("shell", "getprop", "ro.build.version.sdk"),
              "date": day, "samples_ms": {}, "retained_pids": [], "p95_ms": {}}
    if int(report["api"]) < 29:
        raise RuntimeError("Frame commit measurements require Android API 29+.")
    for apk in (APK / "calendarBenchmark/app-calendarBenchmark.apk",
                APK / "androidTest/calendarBenchmark/app-calendarBenchmark-androidTest.apk"):
        report[apk.name] = hashlib.sha256(apk.read_bytes()).hexdigest()
        adb("install", "-r", str(apk))

    def test(method):
        text = adb("shell", "am", "instrument", "-w", "-r", "-e", "date", day, "-e", "class",
                   "com.godam.tm.Calendar100Test#" + method, TEST)
        if "OK (1 test)" not in text or "INSTRUMENTATION_STATUS_CODE: -2" in text:
            raise RuntimeError(text)
        return text

    def values(text, key, count):
        found = re.findall(r"^INSTRUMENTATION_STATUS: " + key + r"=([0-9.]+)\s*$", text, re.M)
        if len(found) != count:
            raise RuntimeError(f"{key}: expected {count} samples, found {len(found)}")
        return found

    def timing(name, text, key):
        samples = list(map(float, values(text, key, 30)))
        report["samples_ms"][name] = samples
        report["p95_ms"][name] = sorted(samples)[math.ceil(0.95 * len(samples)) - 1]
        print(name, "p95 ms", report["p95_ms"][name], flush=True)

    def check_network(offline):
        for _ in range(25):
            airplane = adb("shell", "settings", "get", "global", "airplane_mode_on")
            dump = adb("shell", "dumpsys", "connectivity")
            match = re.search(r"Active default network:\s*(\S+)", dump)
            if match:
                network = match.group(1)
                if offline and airplane == "1" and network == "none":
                    return
                if not offline and airplane == "0" and network.isdigit():
                    if any(f"network{{{network}}}" in line and "VALIDATED" in line.split("Capabilities:")[-1].split("]")[0]
                           for line in dump.splitlines() if "NetworkAgentInfo{" in line and "Capabilities:" in line):
                        return
            time.sleep(1)
        raise RuntimeError(f"Required network condition unavailable (offline={offline})")

    initial = adb("shell", "settings", "get", "global", "airplane_mode_on")
    if initial != "0":
        raise RuntimeError("Start with airplane mode off and a validated default connection.")
    check_network(False)
    try:
        test("seed")
        calendar = test("calendar")
        timing("calendar", calendar, "calendar_ms")
        timing("day_select", calendar, "day_select_ms")
        check_network(False)
        timing("save_online", test("save"), "save_ms")
        check_network(False)
        adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
        check_network(True)
        timing("save_offline", test("save"), "save_ms")
        report["offline_crud_cycles"] = int(values(test("offlineCrud"), "crud", 1)[0])
        for i in range(20):
            adb("shell", "am", "force-stop", PACKAGE)
            if adb("shell", "ps", "-A", "-o", "NAME").splitlines().count(PACKAGE):
                raise RuntimeError("Target process still running after force-stop")
            pid = int(values(test("reopened"), "retained_pid", 1)[0])
            report["retained_pids"].append(pid)
            print(f"relaunch {i+1}/20: 100 records matched (PID {pid})", flush=True)
        check_network(True)
        if len(set(report["retained_pids"])) != 20:
            raise RuntimeError("Could not distinguish all 20 new processes")
        limits = {"calendar": 1500, "day_select": 100, "save_online": 1000, "save_offline": 1000}
        report["within_limits"] = {k: report["p95_ms"][k] <= v for k, v in limits.items()}
    finally:
        try:
            adb("shell", "cmd", "connectivity", "airplane-mode", "disable")
            check_network(False)
        finally:
            output.parent.mkdir(parents=True, exist_ok=True)
            output.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return all(report["within_limits"].values())


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("serial")
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    raise SystemExit(0 if measure(args.serial, args.output) else 1)
