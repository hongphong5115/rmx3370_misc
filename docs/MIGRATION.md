# Workspace migration

This private repository includes the small project files needed to resume RMX3370 work after cloning on a new machine.

## Bundled files

- `tools/edl/prog_firehose_ddr4_fwupdate.elf`. Qualcomm SM8250 DDR4 Firehose loader, detected automatically by `tools/edl/edl_flash.py`.
- `modules/dev-agy/build_tools/debug.keystore` and `api-82.jar`. Original `com.realme` signing key (preserves app UID and preferences across updates) and Xposed API JAR, detected automatically by `modules/dev-agy/build.py`.
- `edl/ru_ex01/`. Verified `RMX3370_13.1.0.1100(EX01)` EDL `rawprogram*.xml`, `patch0.xml`, `read_gpt_lun*.xml` and stock `lun4_vbmeta*.img`.
- `.agents/rules/rmx3370-device-safety.md` and `.agents/skills/*`. Hardware, EDL, kernel, EX01 module, Vector app and GitHub workflow guides.

> [!NOTE]
> Keep full UFS dumps (`lun0_super.img`, `lun4_boot.img`, `lun4_recovery.img` and `lun4_dtbo.img`, roughly 24 GB total) on offline storage or a separate partition that is not formatted during an OS reinstall.

## Setup after cloning

1. Clone both repositories. Keep `kernel_rmx3370` on a case-sensitive Linux or WSL2 ext4 filesystem:

   ```bash
   git clone https://github.com/hongphong5115/rmx3370_misc.git
   git clone https://github.com/hongphong5115/kernel_rmx3370.git
   ```

2. Install the required host tools:
   - **Common tools.** `git`, `gh` (`gh auth login`), `python3`, `adb` (Android `platform-tools`), JDK 17 and the Android SDK (`platforms;android-33` and `build-tools;34.0.0`).
   - **Windows EDL 9008.** QPST 2.7 (`QSaharaServer.exe`, `fh_loader.exe`) and the Qualcomm 9008 USB driver.
   - **Linux EDL 9008.** `bkerler/edl` and Qualcomm `05c6:9008` udev rules.
   - **Local kernel builds (optional).** Ubuntu 22.04 or 24.04 on native Linux or WSL2 with `scripts/setup_wsl_toolchain.sh`. GitHub Actions also builds kernel images automatically.

3. Verify the local package builders:

   ```bash
   python3 modules/realme-aio/build_aio.py
   python3 modules/dev-agy/build.py
   ```
