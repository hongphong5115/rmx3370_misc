# Fresh OS and AI Workspace Migration Guide

This private repository bundles all lightweight, irreplaceable files needed to resume RMX3370 development immediately after cloning on a fresh OS:

- `tools/edl/prog_firehose_ddr4_fwupdate.elf` — Qualcomm SM8250 DDR4 Firehose loader (auto-detected by `tools/edl/edl_flash.py`).
- `modules/dev-agy/build_tools/debug.keystore` and `api-82.jar` — original `com.realme` signing key (preserves app UID and preferences on upgrade) and Xposed API jar (auto-detected by `modules/dev-agy/build.py`).
- `edl/ru_ex01/` — verified `RMX3370_13.1.0.1100(EX01)` EDL `rawprogram*.xml`, `patch0.xml`, `read_gpt_lun*.xml`, and stock `lun4_vbmeta*.img`.
- `.agents/rules/rmx3370-device-safety.md` and `.agents/skills/*` — full hardware, EDL, kernel, EX01 module, Xposed, and GitHub guardrails.

> Keep full UFS dumps (`lun0_super.img`, `lun4_boot.img`, `lun4_recovery.img`, `lun4_dtbo.img`, ~24 GB total) on offline storage or a separate drive partition that is not formatted during OS reinstall.

## Quick Setup After Cloning

1. Clone both repositories (keep `kernel_rmx3370` on a case-sensitive Linux/WSL2 ext4 filesystem):
   ```bash
   git clone https://github.com/hongphong5115/rmx3370_misc.git
   git clone https://github.com/hongphong5115/kernel_rmx3370.git
   ```
2. Install host tools:
   - **Common:** `git`, `gh` (`gh auth login`), `python3`, `adb` (Android `platform-tools`), JDK 17 + Android SDK (`platforms;android-33` and `build-tools;34.0.0`).
   - **Windows EDL 9008:** QPST 2.7 (`QSaharaServer.exe`, `fh_loader.exe`) + Qualcomm 9008 USB driver.
   - **Linux EDL 9008:** `bkerler/edl` + Qualcomm `05c6:9008` udev rules.
   - **Local kernel builds (optional; GitHub Actions builds automatically):** Ubuntu 22.04/24.04 (native Linux or WSL2) + `scripts/setup_wsl_toolchain.sh`.
3. Verify immediately after cloning:
   ```bash
   python3 modules/realme-aio/build_aio.py
   python3 modules/dev-agy/build.py   # auto-uses bundled debug.keystore & api-82.jar when ANDROID_HOME is set
   ```
