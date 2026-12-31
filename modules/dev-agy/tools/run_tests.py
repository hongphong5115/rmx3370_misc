import glob
import os
import shutil
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, ROOT)
from build import find_sdk_tools, strip_method_parameters_attr


def adb_cmd(*args):
    serial = os.environ.get("ANDROID_SERIAL", "").strip()
    return (["adb", "-s", serial] if serial else ["adb"]) + list(args)


def collect_classes(base):
    return sorted(os.path.join(r, f) for r, _, fs in os.walk(base) for f in fs if f.endswith(".class")) if os.path.isdir(base) else []


def main():
    tools = find_sdk_tools()
    tcls = os.path.join(ROOT, "build", "test_classes")
    tdex = os.path.join(ROOT, "build", "test_dex")
    for d in (tcls, tdex):
        if os.path.exists(d): shutil.rmtree(d)
        os.makedirs(d, exist_ok=True)

    tests = sorted(glob.glob(os.path.join(ROOT, "tests", "*Test.java")))
    app_cls = os.path.join(ROOT, "build", "classes")
    if not tests or not os.path.isdir(app_cls):
        sys.exit("ERROR: Missing tests/*Test.java or build/classes (run build.py first).")

    subprocess.run(["javac", "--release", "11", "-encoding", "UTF-8", "-Xlint:all,-deprecation,-serial", "-Werror",
                    "-cp", os.pathsep.join([tools["android_jar"], app_cls]), "-d", tcls] + tests, check=True)

    t_files = collect_classes(tcls)
    for cf in t_files: strip_method_parameters_attr(cf)
    deps = collect_classes(os.path.join(app_cls, "com", "realme", "config"))
    subprocess.run(["java", "-cp", tools["d8_jar"], "com.android.tools.r8.D8", "--min-api", "33",
                    "--lib", tools["android_jar"], "--output", tdex] + sorted(set(t_files + deps)), check=True)

    names = [os.path.splitext(os.path.basename(p))[0] for p in tests]
    dex_path = os.path.join(tdex, "classes.dex")
    if "--compile-only" in sys.argv:
        print(f"TEST DEX COMPILE OK ({len(names)} suites: {', '.join(names)})")
        return

    remote = "/data/local/tmp/realme_tests.dex"
    subprocess.run(adb_cmd("push", dex_path, remote), check=True)
    failures = 0
    try:
        for name in names:
            print(f"=== Running {name} ===")
            res = subprocess.run(adb_cmd("shell", f"dalvikvm -cp {remote} {name}"), capture_output=True, text=True)
            if res.stdout.strip(): print(res.stdout.strip())
            if res.stderr.strip(): print(res.stderr.strip(), file=sys.stderr)
            if res.returncode != 0: failures += 1
    finally:
        subprocess.run(adb_cmd("shell", f"rm -f {remote}"), capture_output=True)
    sys.exit(1 if failures else 0)


if __name__ == "__main__":
    main()
