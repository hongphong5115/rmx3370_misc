# rmx3370_misc

[![Release](https://img.shields.io/github/v/release/hongphong5115/rmx3370_misc?label=Release&logo=github)](https://github.com/hongphong5115/rmx3370_misc/releases/latest)
[![Device](https://img.shields.io/badge/Device-Realme%20GT%20Neo%202%20(RMX3370)-blue)](https://github.com/hongphong5115/kernel_rmx3370)
[![OS](https://img.shields.io/badge/ROM-Realme%20UI%204.0%20(Android%2013)-green)](#)
[![License: MIT](https://img.shields.io/badge/License-MIT-orange)](LICENSE)

Companion userspace modules, Xposed tweaks, kernel build scripts, and Qualcomm EDL 9008 recovery utilities for **Realme GT Neo 2 (`RMX3370RU` / `bitra`)** running **Realme UI 4.0 (`RMX3370_13.1.0.1100`)**.

- **Companion Kernel:** [`hongphong5115/kernel_rmx3370`](https://github.com/hongphong5115/kernel_rmx3370)

---

## Repository Layout

| Path | Description |
| :--- | :--- |
| [`modules/realme-aio/`](modules/realme-aio/) | Zero-leak NoMount VFS module (`realme_aio v2.0.1`) disabling Soter, O1 Ultra Vision & Dolby Atmos |
| [`modules/noto-emoji-u18/`](modules/noto-emoji-u18/) | Zero-leak NoMount VFS module (`noto_emoji_u18 v2.057.2`) upgrading system & GMS `EmojiCompat` fonts to **Unicode 18.0** |
| [`modules/dev-agy/`](modules/dev-agy/) | Zero-root Vector v2.2 Xposed companion app (`com.realme`) tailored strictly for `RMX3370_13.1.0.1100 (EX01)` |
| [`scripts/`](scripts/) | One-command Windows tool bootstrap, Ubuntu WSL2 Clang 10 setup, and kernel build + KPM + AnyKernel3 packaging |
| [`anykernel/`](anykernel/) | Image-only AnyKernel3 installer script with automatic AVB 2.0 `vbmeta*` disable (`flags |= 0x02`) |
| [`tools/edl/`](tools/edl/) & [`edl/`](edl/) | Fast-polling (`0.15s`) Qualcomm EDL 9008 flasher (QPST `QSaharaServer` + `fh_loader`) and LUN 4 rescue XMLs |
| [`fixes/`](fixes/) | Sensor orientation fix (`+x, -y, -z`) for inverted Z-axis / camera after CN (`21615`) → RU (`21619`) conversion |
| [`stock/`](stock/) | Extracted stock `/proc/config.gz`, boot v2 header layout, and `mkbootimg.py` reference flags |

---

## Modules

All kernel-assisted modules use `skip_mount` + **NoMount v2.4.x** RAM-only VFS redirection — zero bind mounts, zero OverlayFS, and zero `resetprop` calls.

| Module | Artifact | Build Command |
| :--- | :--- | :--- |
| **realme_aio** (`v2.0.1`) | `realme-aio-v2.0.1.zip` | `python modules/realme-aio/build_aio.py` |
| **noto_emoji_u18** (`v2.057.2`) | `noto-emoji-u18-nomount-v2.057.2.zip` | `python modules/noto-emoji-u18/build_emoji.py` |
| **com.realme** (Vector Xposed) | `com.realme.apk` | `python modules/dev-agy/build.py` |

Prebuilt release zips and `SHA256SUMS.txt` are published in [Releases](https://github.com/hongphong5115/rmx3370_misc/releases/latest).

---

## Kernel Build Workflow

```powershell
# 1. Populate local Windows tools (platform-tools, AnyKernel3, mkbootimg, kpimg)
powershell -ExecutionPolicy Bypass -File .\scripts\setup_tools.ps1
```

```bash
# 2. Setup Ubuntu 22.04 WSL2 toolchain (ZyC Clang 10.0.1) and clone kernel_rmx3370
bash ./scripts/setup_wsl_toolchain.sh

# 3. Compile, patch with SukiSU kpimg v0xe00, and pack Image-only AnyKernel3 zip
bash ./scripts/build_and_pack.sh
```

---

## Flashing & Recovery Notes

### TWRP F2FS Safety
> [!CAUTION]
> Never write or `adb push` files to `/sdcard/` or `/data/` while booted in TWRP. Newer TWRP kernels create F2FS inodes with `i_extra_isize = 48`, which Android 13 Linux `4.19.157` rejects (`max: 36`, `EUCLEAN`).

Always flash from RAM (`/tmp/`), clean TWRP folders, and unmount `/data` before rebooting:

```powershell
adb push .\out\kernel_rmx3370-rui4-4.19.157.zip /tmp/kernel.zip
adb shell "twrp install /tmp/kernel.zip"
adb shell "rm -rf /data/media/0/TWRP /data/recovery; sync; umount /data 2>/dev/null || umount -l /data 2>/dev/null || true"
adb reboot
```

### Qualcomm EDL 9008 Rescue
Proprietary Sahara Firehose programmers are **not** distributed in this repository. Place your programmer at `tools/edl/prog_firehose_ddr4_fwupdate.elf` with QPST installed, then start polling **before** entering 9008 mode to beat the 10-second Sahara timeout:

```powershell
python .\tools\edl\edl_flash.py --search-path .\out\edl_flash --xml rawprogram_restore_stock.xml --reset
```

### CN (`21615`) → RU (`21619`) Inverted Sensor Fix
If the accelerometer Z-axis reads `-9.89` face-up and Camera renders upside-down (`icm4x6xa`), back up `/mnt/vendor/persist/sensors/registry/registry/icm4x6xa_0_platform.orient`, replace it with `fixes/icm4x6xa_0_platform.orient.fixed` (`chown system:system`, `chmod 600`, `chcon u:object_r:vendor_persist_sensors_file:s0`), and reboot.

---

## License

Released under the [MIT License](LICENSE).
