import glob
import os
import re
import shutil
import struct
import subprocess
import sys
import xml.etree.ElementTree as ET
import zipfile

ROOT = os.path.dirname(os.path.abspath(__file__))
APP_DIR = os.path.join(ROOT, "app")
BUILD_DIR = os.path.join(ROOT, "build")
OUT_APK = os.environ.get(
    "OUT_APK",
    os.path.normpath(os.path.join(ROOT, "..", "..", "out", "com.realme.apk")),
)
EXE = ".exe" if os.name == "nt" else ""


def find_sdk_tools():
    bt = next(
        (p for p in (
            os.environ.get("ANDROID_BUILD_TOOLS", ""),
            os.path.join(ROOT, "build_tools"),
            os.path.join(os.path.dirname(ROOT), "Android", "build_tools"),
            os.path.join(os.path.dirname(os.path.dirname(ROOT)), "Android", "build_tools"),
        ) if p and os.path.isdir(p)),
        None,
    )
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or ""

    tool_dir = None
    if bt and os.path.isfile(os.path.join(bt, "android-14", f"aapt2{EXE}")):
        tool_dir = os.path.join(bt, "android-14")
    elif sdk and os.path.isdir(os.path.join(sdk, "build-tools")):
        for v in sorted(os.listdir(os.path.join(sdk, "build-tools")), reverse=True):
            cand = os.path.join(sdk, "build-tools", v)
            if os.path.isfile(os.path.join(cand, f"aapt2{EXE}")) and os.path.isfile(os.path.join(cand, "lib", "d8.jar")):
                tool_dir = cand
                break
    if not tool_dir:
        sys.exit("ERROR: Android build-tools not found (set ANDROID_BUILD_TOOLS or ANDROID_HOME).")

    jars = [
        os.environ.get("ANDROID_JAR", ""),
        os.path.join(bt, "android-13", "android.jar") if bt else "",
        os.path.join(sdk, "platforms", "android-33", "android.jar") if sdk else "",
        os.path.join(sdk, "platforms", "android-34", "android.jar") if sdk else "",
    ] + (sorted(glob.glob(os.path.join(sdk, "platforms", "android-*", "android.jar")), reverse=True) if sdk else [])
    android_jar = next((p for p in jars if p and os.path.isfile(p)), None)
    api_jar = next((p for p in (os.environ.get("XPOSED_API_JAR", ""), os.path.join(bt, "api-82.jar") if bt else "", os.path.join(ROOT, "build_tools", "api-82.jar")) if p and os.path.isfile(p)), None)
    if not android_jar or not api_jar:
        sys.exit("ERROR: android.jar or Xposed api-82.jar not found.")

    keystore = next(
        (p for p in (
            os.environ.get("KEYSTORE_PATH", ""),
            os.path.join(bt, "debug.keystore") if bt else "",
            os.path.join(BUILD_DIR, "debug.keystore"),
        ) if p and os.path.isfile(p)),
        None,
    )
    return {
        "aapt2": os.path.join(tool_dir, f"aapt2{EXE}"),
        "d8_jar": os.path.join(tool_dir, "lib", "d8.jar"),
        "zipalign": os.path.join(tool_dir, f"zipalign{EXE}"),
        "apksigner_jar": os.path.join(tool_dir, "lib", "apksigner.jar"),
        "android_jar": android_jar,
        "api_jar": api_jar,
        "keystore": keystore,
    }


def run(cmd, label, echo=False):
    print(f"[{label}] running...")
    res = subprocess.run(cmd, capture_output=True, text=True)
    if res.returncode != 0:
        print(f"FAILED [{label}] (code={res.returncode})\n{res.stdout}\n{res.stderr}", file=sys.stderr)
        sys.exit(res.returncode)
    if echo and res.stdout.strip():
        print(res.stdout.rstrip())
    if echo and res.stderr.strip():
        print(res.stderr.rstrip(), file=sys.stderr)
    return res


def security_gate():
    errors = []
    ns = "{http://schemas.android.com/apk/res/android}"
    manifest_path = os.path.join(APP_DIR, "AndroidManifest.xml")
    manifest = open(manifest_path, encoding="utf-8").read()
    arrays = open(os.path.join(APP_DIR, "res", "values", "arrays.xml"), encoding="utf-8").read()

    if "com.google.android.gms" in arrays:
        errors.append("arrays.xml must NOT contain com.google.android.gms")
    if re.search(r'android:(icon|roundIcon)\s*=|ic_launcher', manifest):
        errors.append("AndroidManifest.xml must NOT declare android:icon/roundIcon/ic_launcher")

    try:
        m_root = ET.fromstring(manifest)
    except ET.ParseError as e:
        errors.append(f"AndroidManifest.xml XML parse error: {e}")
        m_root = None

    if m_root is not None:
        for perm in m_root.findall("uses-permission"):
            pname = perm.attrib.get(f"{ns}name", "")
            if pname in (
                "android.permission.WRITE_EXTERNAL_STORAGE",
                "android.permission.READ_EXTERNAL_STORAGE",
                "android.permission.MANAGE_EXTERNAL_STORAGE",
            ):
                errors.append(f"Forbidden external storage permission in AndroidManifest.xml: {pname}")

        app_el = m_root.find("application")
        if app_el is None:
            errors.append("AndroidManifest.xml missing <application>")
        else:
            if app_el.attrib.get(f"{ns}allowBackup") != "false":
                errors.append("AndroidManifest.xml <application> must set android:allowBackup=\"false\"")
            if f"{ns}icon" in app_el.attrib or f"{ns}roundIcon" in app_el.attrib:
                errors.append("AndroidManifest.xml <application> must NOT declare icon/roundIcon")

            meta = {
                el.attrib.get(f"{ns}name"): el.attrib.get(f"{ns}value")
                for el in app_el.findall("meta-data")
            }
            if meta.get("xposedmodule") != "true":
                errors.append("AndroidManifest.xml missing meta-data xposedmodule=true")
            if meta.get("xposedsharedprefs") != "true":
                errors.append("AndroidManifest.xml missing meta-data xposedsharedprefs=true")
            min_ver = meta.get("xposedminversion", "")
            if not min_ver.isdigit() or int(min_ver) < 93:
                errors.append("AndroidManifest.xml requires meta-data xposedminversion >= 93")

            ota_prov = next(
                (p for p in app_el.findall("provider") if p.attrib.get(f"{ns}name") == "com.realme.config.OtaBgProvider"),
                None,
            )
            if ota_prov is None:
                errors.append("AndroidManifest.xml missing OtaBgProvider")
            elif ota_prov.attrib.get(f"{ns}permission") != "android.permission.WRITE_SECURE_SETTINGS":
                errors.append("OtaBgProvider missing android:permission=\"android.permission.WRITE_SECURE_SETTINGS\"")

    for r, _, fs in os.walk(os.path.join(APP_DIR, "res")):
        for f in fs:
            if "ic_launcher" in f:
                errors.append(f"Forbidden launcher icon resource: {f}")

    for r, _, fs in os.walk(os.path.join(APP_DIR, "src")):
        for f in fs:
            if not f.endswith(".java"):
                continue
            rel = os.path.relpath(os.path.join(r, f), ROOT)
            txt = open(os.path.join(r, f), encoding="utf-8").read()
            if "Settings.Global" in txt:
                errors.append(f"Forbidden Settings.Global in {rel}")
            if re.search(r'\b(ProcessBuilder|Runtime\.getRuntime\(\)\.exec)\b', txt):
                errors.append(f"Forbidden shell exec in {rel}")
            if re.search(r'"su"\s*[,)]|\bsu\s+-c\b', txt):
                errors.append(f"Forbidden su invocation in {rel}")
            if re.search(r'\bresetprop\b', txt):
                errors.append(f"Forbidden resetprop reference in {rel}")
            if re.search(r'\b(getExternalFilesDir|getExternalCacheDir|getExternalMediaDirs|Environment\.getExternalStorage)\b|/sdcard/', txt):
                errors.append(f"Forbidden external storage access in {rel}")

    if errors:
        for e in errors:
            print(f"SECURITY GATE FAIL: {e}", file=sys.stderr)
        sys.exit(1)
    print("[security-gate] PASS")


def strip_method_parameters_attr(class_path):
    """Strip JDK 21+ MethodParameters attributes that trigger D8 8.2.2 NPE on synthetic ctors."""
    data = open(class_path, "rb").read()
    magic, _, _, cp_count = struct.unpack_from(">IHHH", data, 0)
    if magic != 0xCAFEBABE:
        return
    pos, cp_utf8, i = 10, {}, 1
    while i < cp_count:
        tag = data[pos]; pos += 1
        if tag == 1:
            ln = struct.unpack_from(">H", data, pos)[0]; pos += 2
            cp_utf8[i] = data[pos:pos + ln].decode("utf-8", errors="replace"); pos += ln
        elif tag in (3, 4, 9, 10, 11, 12, 17, 18): pos += 4
        elif tag in (5, 6): pos += 8; i += 1
        elif tag in (7, 8, 16, 19, 20): pos += 2
        elif tag == 15: pos += 3
        else: return
        i += 1
    pos += 6
    pos += 2 + struct.unpack_from(">H", data, pos)[0] * 2
    fields_count = struct.unpack_from(">H", data, pos)[0]; pos += 2
    for _ in range(fields_count):
        pos += 6
        ac = struct.unpack_from(">H", data, pos)[0]; pos += 2
        for _ in range(ac): pos += 6 + struct.unpack_from(">I", data, pos + 2)[0]
    out = bytearray(data[:pos])
    mc = struct.unpack_from(">H", data, pos)[0]; out += data[pos:pos + 2]; pos += 2
    changed = False
    for _ in range(mc):
        out += data[pos:pos + 6]; pos += 6
        ac = struct.unpack_from(">H", data, pos)[0]; pos += 2
        kept = []
        for _ in range(ac):
            idx, ln = struct.unpack_from(">HI", data, pos)
            raw = data[pos:pos + 6 + ln]; pos += 6 + ln
            if cp_utf8.get(idx) == "MethodParameters": changed = True
            else: kept.append(raw)
        out += struct.pack(">H", len(kept))
        for a in kept: out += a
    out += data[pos:]
    if changed:
        open(class_path, "wb").write(out)


def main():
    security_gate()
    tools = find_sdk_tools()

    os.makedirs(BUILD_DIR, exist_ok=True)
    for sub in ("gen", "classes", "dex", "test_classes", "test_dex"):
        p = os.path.join(BUILD_DIR, sub)
        if os.path.exists(p): shutil.rmtree(p)
        os.makedirs(p, exist_ok=True)
    for pat in ("*.apk", "resources.zip"):
        for p in glob.glob(os.path.join(BUILD_DIR, pat)): os.remove(p)

    gen_dir = os.path.join(BUILD_DIR, "gen")
    cls_dir = os.path.join(BUILD_DIR, "classes")
    dex_dir = os.path.join(BUILD_DIR, "dex")
    res_zip = os.path.join(BUILD_DIR, "resources.zip")
    unaligned = os.path.join(BUILD_DIR, "unaligned.apk")
    aligned = os.path.join(BUILD_DIR, "aligned.apk")

    run([tools["aapt2"], "compile", "--dir", os.path.join(APP_DIR, "res"), "-o", res_zip], "aapt2 compile")
    run([tools["aapt2"], "link", "-I", tools["android_jar"], res_zip, "--manifest",
         os.path.join(APP_DIR, "AndroidManifest.xml"), "-o", unaligned, "--java", gen_dir, "--auto-add-overlay"], "aapt2 link")

    java_files = [os.path.join(r, f) for base in (os.path.join(APP_DIR, "src"), gen_dir)
                  for r, _, fs in os.walk(base) for f in fs if f.endswith(".java")]
    print(f"[javac] compiling {len(java_files)} Java files...")
    run(["javac", "--release", "11", "-encoding", "UTF-8", "-Xlint:all,-deprecation,-serial", "-Werror",
         "-cp", os.pathsep.join([tools["android_jar"], tools["api_jar"]]), "-d", cls_dir] + java_files, "javac", echo=True)

    cls_files = [os.path.join(r, f) for r, _, fs in os.walk(cls_dir) for f in fs if f.endswith(".class")]
    for cf in cls_files: strip_method_parameters_attr(cf)
    run(["java", "-cp", tools["d8_jar"], "com.android.tools.r8.D8", "--release", "--min-api", "33",
         "--lib", tools["android_jar"], "--output", dex_dir] + cls_files, "d8")

    with zipfile.ZipFile(unaligned, "a", compression=zipfile.ZIP_DEFLATED) as apk:
        apk.write(os.path.join(dex_dir, "classes.dex"), "classes.dex")
        for r, _, fs in os.walk(os.path.join(APP_DIR, "assets")):
            for f in fs:
                full = os.path.join(r, f)
                apk.write(full, os.path.relpath(full, APP_DIR).replace("\\", "/"))

    run([tools["zipalign"], "-f", "4", unaligned, aligned], "zipalign")

    ks = tools["keystore"]
    if not ks:
        ks = os.path.join(BUILD_DIR, "debug.keystore")
        run(["keytool", "-genkeypair", "-keystore", ks, "-storepass", "android", "-alias", "androiddebugkey",
             "-keypass", "android", "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000",
             "-dname", "CN=Android Debug,O=Android,C=US"], "keytool")

    os.makedirs(os.path.dirname(OUT_APK), exist_ok=True)
    if os.path.exists(OUT_APK): os.remove(OUT_APK)
    run(["java", "-jar", tools["apksigner_jar"], "sign", "--ks", ks,
         "--ks-pass", os.environ.get("KEYSTORE_PASS", "pass:android"),
         "--key-pass", os.environ.get("KEY_PASS", "pass:android"),
         "--ks-key-alias", os.environ.get("KEY_ALIAS", "androiddebugkey"),
         "--out", OUT_APK, aligned], "apksigner")
    run(["java", "-jar", tools["apksigner_jar"], "verify", "--verbose", OUT_APK], "apksigner verify")
    run([sys.executable, os.path.join(ROOT, "tools", "run_tests.py"), "--compile-only"], "test-compile", echo=True)
    print(f"BUILD SUCCESS: {OUT_APK} ({os.path.getsize(OUT_APK)} bytes)")


if __name__ == "__main__":
    main()
