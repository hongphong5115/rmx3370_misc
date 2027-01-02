# RMX3370 device and safety limits

These hardware, build and recovery limits apply on Linux, macOS and Windows with WSL2.

## 1. Bootloader, EDL and TWRP

- **Leave `xbl` and `ddr` untouched.** Never flash, erase or modify `xbl`, `xbl_config`, `ddr`, `mdmddr`, `LUN 1` or `LUN 3`.
- **Lost DeepTest token.** On RMX3370 units without an active DeepTest token, `Power + Vol Down` does not enter Fastboot or Recovery. Open TWRP from Android with `adb reboot recovery`, or write a 4096-byte `boot-recovery\0` BCB to `misc` (`LUN 0`, `start_sector=8200`) in EDL 9008 with `--reset`.
- **Shutdown hang versus boot hang.** If the screen stays black after a reboot and the host detects no ADB, Fastboot or 9008 USB device, hold `Power + Vol Up` for 8 to 12 seconds until the phone vibrates or shows the logo. Reserve EDL 9008 for boot splash hangs.
- **EDL handshake timeout.** Validate `prog_firehose_ddr4_fwupdate.elf` and image paths and sizes before entering EDL, and stop stale `QSaharaServer.exe` or `fh_loader.exe` processes. Start polling for `VID_05C6&PID_9008` every `0.15` seconds before connecting the phone, then run Sahara and Firehose in one pass.
- **Reboot after EDL flashing.** Always pass `--reset` to `fh_loader.exe` unless the owner explicitly asks to stay in EDL.
- **TWRP flashing over EDL.** Flash `recovery` (`LUN 4`, `start_sector=120218`) together with the `misc` BCB (`LUN 0`, `start_sector=8200`) in one XML session with `--reset` so `abl` boots straight into TWRP before realme UI overwrites recovery via `vendor_flash_recovery`.
- **Inspect compressed ramdisks.** Never classify a `boot` or `recovery` image from raw uncompressed strings. Check the boot header and decompress the gzip or lz4 ramdisk first.
- **Skip `userdata` in UFS dumps.** Rely on `patch0.xml` (`NUM_DISK_SECTORS-6.`) for dynamic partition expansion.
- **TWRP F2FS safety.** Never push or write files to `/sdcard/` or `/data/` while booted in TWRP. Push packages to `/tmp/`, remove `/data/media/0/TWRP` and `/data/recovery`, run `sync` and unmount `/data` before rebooting.
- **Normal kernel flashing.** Push the Image-only AnyKernel3 ZIP to `/sdcard/Download/` and verify its SHA-256 checksum so the owner can flash it in SukiSU Manager with KPM set to Kernel.

## 2. Kernel build constraints

- **Image-only AnyKernel3 ZIP.** Package only the kernel `Image` so each firmware region keeps its stock `dtb`, `dtbo` and `ramdisk`.
- **Keep `CONFIG_LTO_NONE=y`.** Enabling `CONFIG_LTO_CLANG=y` or `CONFIG_THINLTO=y` with Clang 10 and KPM `kpimg` hangs at the boot splash before `ramoops`.
- **Keep `CONFIG_JUMP_LABEL=n`.** Its `__jump_table` overlaps `kpimg`'s `tcp_init_sock` map anchor when `CONFIG_RELR=y` is set.
- **Keep `CONFIG_SHADOW_CALL_STACK=n`.** Shadow call stack conflicts with `kpimg`'s ARM64 `x18` ABI.
- **Keep `CONFIG_RANDOM_TRUST_BOOTLOADER=n`.** On Qualcomm Linux 4.19.157 with `drivers/soc/qcom/early_random.c`, `setup_machine_fdt()` sets `crng_init=1`, causing `init_random_pool()` to call `kthread_should_stop()` on PID 0 `swapper` and dereference NULL at `t=0`.

## 3. Battery and charging limits

These limits cover the dual-cell series battery (`MP2650`, `RK826` and `BQ28Z610`).

- **Voltage ceiling.** Never negotiate USB PD or PPS `VBUS` above `9400 mV` (never 15 V or 20 V).
- **Float voltage and current limits.** Never raise `MP2650 REG04 VFLOAT` above the stock `4435 mV/cell`. Keep `MP2650 REG02 <= 3500 mA` and preserve the thermal current ladder.
- **SuperDart fallback.** When `superdart_enable=1` and `RK826` exits early with `0x5a` (`VOOC_NOTIFY_NORMAL_TEMP_FULL`), do not block the 5 V fallback. On aged dual-cell packs (`SOH` around 27 to 30%, internal resistance around 450 to 540 mOhm per cell), `RK826` aborts 10 V within a second even at `1.0 A`.
- **MP2650 buck and boost handoff.** Compare capped adapter power (`Fixed 9 V / 3 A` versus `PPS <= 9.4 V`), hand off to `5 V / 3 A` boost when `VBAT >= 4.25 V` or `VBUS - 2 * VBAT < 500 mV`, reset `REG01 VINDPM` with `set_aicl_point()` before the 5 V AICL ramp and clear the 5 V latch immediately during Bypass Charging (`!chip->mmi_chg`) so gaming stays on 9 V or 9.4 V.

## 4. Userspace modules and stealth

- **Avoid `resetprop` and mount overlays.** Never call `resetprop` (it leaves `prop_area` holes in `/dev/__properties__/`) and never create overlayfs or bind mounts. Use `skip_mount`, NoMount VFS rules (`nm rule add`) and native `ctl.stop`.
- **Vector preferences.** Never store Xposed settings in `Settings.Global`. Use Vector `XSharedPreferences` (`xposedminversion=93`, `xposedsharedprefs=true`) with a payload-free `com.realme.ACTION_RELOAD` broadcast.
- **Scope and root boundaries.** Never add `com.google.android.gms` to Xposed scopes. Keep `realme_aio` free of `action.sh`, `webroot/` and helper binaries. Keep `com.realme` root-free (zero `su` calls) with the default OS icon (omit `android:icon`, `android:roundIcon` and `ic_launcher`).
- **Manual hiding lists.** Never edit `/data/adb/ksu/susfs_config` or HMA-OSS automatically. Report the exact UID from `pm list packages -U com.realme` so the owner can update hiding lists manually.
- **Target ROM scope.** Write userspace code strictly for `RMX3370_13.1.0.1100(EX01)` (`RMX3370RU`). Do not carry over CN01 hooks (`FeatureOption.isExp`, Breeno, HeyTap, `speech_assist_power_wakeup`), ColorOS 14+ classes (`FlexibleWindow*`) or unused toggles.

## 5. Wireless ADB and host shells

- **No autonomous reboot over wireless ADB.** `persist.adb.tcp.port` is empty on stock `RMX3370RU`, so wireless ADB resets on reboot. Finish pre-reboot installation and checks, then ask the owner to reboot and reconnect.
- **Windows PowerShell 5.1 quoting.** Never pass multi-line bash scripts containing `$(...)`, `$VAR` or `|` inside double-quoted PowerShell strings to `wsl` or `adb shell`. Pipe Python through a single-quoted here-string (`@' ... '@ | python -`) using `subprocess.run(..., input=script.encode())`. On Linux and macOS, run `bash` or `python3` directly.
