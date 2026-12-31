#!/usr/bin/env python3
"""Build deterministic, LF-normalized out/realme-aio-v2.0.1.zip with sh -n validation."""

from __future__ import annotations

import hashlib
import os
import re
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

MOD_DIR = Path(__file__).resolve().parent
OUT_ZIP = MOD_DIR.parent.parent / "out" / "realme-aio-v2.0.1.zip"

INCLUDE_FILES = [
    "module.prop",
    "skip_mount",
    "customize.sh",
    "post-fs-data.sh",
    "service.sh",
    "uninstall.sh",
    "profile/audio_effects.xml",
    "profile/features_dolby.xml",
]
SHELL_FILES = ["customize.sh", "post-fs-data.sh", "service.sh", "uninstall.sh"]
FORBIDDEN_PATHS = ["action.sh", "webroot", "bin", "bin/realmectl"]
FORBIDDEN_SHELL_PATTERNS = [
    ("mount", re.compile(r"(?<![A-Za-z0-9_])mount\b")),
    ("settings put", re.compile(r"\bsettings\s+put\b")),
    ("pm ", re.compile(r"(?<![A-Za-z0-9_.-])pm\s+")),
]
FIXED_ZIP_TIME = (2026, 1, 1, 0, 0, 0)


def check_forbidden_shell(rel: str, text: str) -> None:
    for lineno, raw_line in enumerate(text.splitlines(), start=1):
        code = raw_line.split("#", 1)[0]
        for label, pat in FORBIDDEN_SHELL_PATTERNS:
            if pat.search(code):
                raise SystemExit(f"ERROR: Forbidden '{label}' found in {rel}:{lineno}")


def parse_module_prop(text: str) -> dict[str, str]:
    props: dict[str, str] = {}
    for line in text.splitlines():
        if "=" in line and not line.lstrip().startswith("#"):
            k, v = line.split("=", 1)
            props[k.strip()] = v.strip()
    return props


def normalize_lf(path: Path) -> bytes:
    raw = path.read_bytes()
    if b"\r" in raw:
        raw = raw.replace(b"\r\n", b"\n").replace(b"\r", b"\n")
        path.write_bytes(raw)
    return raw


def run_sh_n(rel: str, data: bytes) -> None:
    if os.name == "nt":
        cmd = ["wsl", "-d", "realmeNeo2-ubuntu", "--", "sh", "-n"]
    else:
        cmd = [shutil.which("sh") or "/bin/sh", "-n"]
    proc = subprocess.run(cmd, input=data, capture_output=True)
    if proc.returncode != 0:
        raise SystemExit(f"ERROR: sh -n failed for {rel}:\n{proc.stderr.decode('utf-8', 'replace').strip()}")
    print(f"  sh -n OK: {rel}")


def main() -> int:
    for bad in FORBIDDEN_PATHS:
        if (MOD_DIR / bad).exists():
            raise SystemExit(f"ERROR: Forbidden path exists: {MOD_DIR / bad}")

    blobs: dict[str, bytes] = {}
    print("=== Module file & line counts ===")
    total_lines = 0
    for rel in INCLUDE_FILES:
        src = MOD_DIR / rel
        if not src.exists():
            raise SystemExit(f"ERROR: Missing required file: {src}")
        data = normalize_lf(src)
        text = data.decode("utf-8", "replace")
        if re.search(r"resetprop", text, re.IGNORECASE):
            raise SystemExit(f"ERROR: Forbidden 'resetprop' found in {rel}")
        if rel in SHELL_FILES:
            check_forbidden_shell(rel, text)
        lines = len(data.splitlines())
        total_lines += lines
        print(f"  {rel:28s} {lines:4d} lines  ({len(data)} B)")
        blobs[rel] = data
    print(f"  {'TOTAL (zip contents)':28s} {total_lines:4d} lines")

    props = parse_module_prop(blobs["module.prop"].decode("utf-8", "replace"))
    prop_ver = props.get("version", "")
    expected_zip_name = f"realme-aio-{prop_ver}.zip"
    if OUT_ZIP.name != expected_zip_name:
        raise SystemExit(
            f"ERROR: module.prop version ({prop_ver!r}) does not match OUT_ZIP ({OUT_ZIP.name!r})"
        )

    print("\n=== Shell syntax validation (sh -n) ===")
    for rel in SHELL_FILES:
        run_sh_n(rel, blobs[rel])

    OUT_ZIP.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(OUT_ZIP, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as zf:
        for rel in sorted(INCLUDE_FILES):
            zi = zipfile.ZipInfo(filename=rel, date_time=FIXED_ZIP_TIME)
            zi.compress_type = zipfile.ZIP_DEFLATED
            zi.create_system = 3
            zi.external_attr = (0o100755 if rel in SHELL_FILES else 0o100644) << 16
            zf.writestr(zi, blobs[rel])

    with zipfile.ZipFile(OUT_ZIP, "r") as zf:
        names = set(zf.namelist())
        if "skip_mount" not in names or len(zf.read("skip_mount")) != 0:
            raise SystemExit("ERROR: skip_mount missing or non-empty in built zip")
        if any(n == "action.sh" or n.startswith(("webroot/", "bin/")) or "realmectl" in n for n in names):
            raise SystemExit("ERROR: Forbidden action.sh/webroot/bin/realmectl found in built zip")
        for rel in INCLUDE_FILES:
            if b"\r" in zf.read(rel):
                raise SystemExit(f"ERROR: CR found in {rel} inside built zip")
        for zi in zf.infolist():
            if zi.compress_type != zipfile.ZIP_DEFLATED:
                raise SystemExit(f"ERROR: Non-DEFLATED entry in built zip: {zi.filename}")

    sha256 = hashlib.sha256(OUT_ZIP.read_bytes()).hexdigest()
    print(f"\n=== Built module zip ===\n  Path   : {OUT_ZIP}\n  Size   : {OUT_ZIP.stat().st_size} bytes\n  SHA256 : {sha256}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
