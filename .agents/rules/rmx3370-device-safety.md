# RMX3370 Device, EDL, Kernel, Charging and Stealth Guardrails

These technical guardrails apply across all operating systems (Linux, macOS, Windows/WSL2) and all AI coding agents.

## 1. Bootloader, EDL 9008 and TWRP Boundaries
- **Never touch `xbl` or `ddr`:** Never flash, erase, or modify `xbl`, `xbl_config`, `ddr`, `mdmddr`, or `LUN 1`/`LUN 3` bootloader/RAM partitions.
- **Lost DeepTest token (no hardware Recovery/Fastboot combo):** On RMX3370 units without an active DeepTest token, `Power + Vol Down` cannot enter Fastboot or Recovery. Reach TWRP only via `adb reboot recovery` (when Android OS is booted) or via Qualcomm EDL 9008 flashing a 4096-byte BCB `boot-recovery\0` into `misc` (`LUN 0`, `start_sector=8200`) with `--reset`.
- **Black-screen shutdown hang vs. splash bootloop:** If the screen stays black after Reboot and the host enumerates zero ADB/Fastboot/9008 USB devices (e.g., stuck `sync()` during shutdown), use a PMIC hard restart (`Power + Vol Up` for 8-12s until vibration/logo). Reserve EDL 9008 for splash/boot hangs.
- **Beat the 10-second EDL handshake timeout:** Validate the Firehose programmer (`prog_firehose_ddr4_fwupdate.elf`) and image paths/sizes and terminate stale EDL tools before entering EDL. Start a `0.15s` polling loop for `VID_05C6&PID_9008` first, then run Sahara + Firehose immediately in one flow.
- **Always pass `--reset` on EDL flashes** unless explicitly instructed not to reboot.
- **Beat `vendor_flash_recovery` when flashing TWRP via EDL:** Flash `recovery` (`LUN 4`, `start_sector=120218`) together with `misc` BCB (`LUN 0`, `start_sector=8200`) in a single XML/session + `--reset` so `abl` boots straight into TWRP before Realme UI overwrites recovery.
- **Decompress ramdisk before classifying `.img`:** Never classify `boot`/`recovery` images from raw uncompressed strings; inspect headers and decompress gzip/lz4 ramdisk first.
- **Skip `userdata` on full UFS dumps:** Rely on `patch0.xml` (`NUM_DISK_SECTORS-6.`) for dynamic expansion.
- **TWRP F2FS safety:** Never push or write files to `/sdcard/` or `/data/` while in TWRP. Push flashes only to `/tmp/`, remove `/data/media/0/TWRP` and `/data/recovery`, run `sync`, and `umount /data` before rebooting.
- **Normal kernel flashing workflow:** Push the Image-only AnyKernel3 `.zip` to `/sdcard/Download/` with SHA-256 verification so the user flashes it in SukiSU Manager (KPM = `Theo Kernel`).

## 2. Linux 4.19.157 + Clang 10 + KPM Early-Boot Invariants
- Distribute **Image-only AnyKernel3 `.zip`** archives to preserve each ROM region's stock `dtb`, `dtbo`, and `ramdisk`.
- **Forbidden kernel options (each causes silent early-boot hang/crash before `ramoops`):**
  - `CONFIG_LTO_CLANG=y` / `CONFIG_THINLTO=y` -> keep `CONFIG_LTO_NONE=y` (Clang 10 + `kpimg` splash hang).
  - `CONFIG_JUMP_LABEL=y` -> keep disabled (`__jump_table` overlaps `kpimg`'s `tcp_init_sock` map anchor under `CONFIG_RELR=y`).
  - `CONFIG_SHADOW_CALL_STACK=y` -> keep disabled (breaks `kpimg` ARM64 `x18` ABI).
  - `CONFIG_RANDOM_TRUST_BOOTLOADER=y` -> keep disabled (Qualcomm `early_random.c` sets `crng_init=1` in `setup_machine_fdt()`, causing `init_random_pool()` to call `kthread_should_stop()` on PID 0 `swapper` -> NULL dereference at `t=0`).

## 3. 2S Series Battery and Charging Safety (`MP2650` + `RK826` + `BQ28Z610`)
- Never negotiate USB-PD/PPS `VBUS > 9400 mV` (never 15V/20V).
- Never raise `MP2650 REG04 VFLOAT` above stock `4435 mV/cell`.
- Preserve `MP2650 REG02 <= 3500 mA` and the live thermal current ladder.
- Do not block 5V fallback when `superdart_enable=1` and `RK826` exits early with `0x5a` (`VOOC_NOTIFY_NORMAL_TEMP_FULL`) — on aged 2S packs (`SOH ~27-30%`, `R_int ~450-540 mOhm/cell`), `RK826` aborts 10V after `<1s` even at `1.0A`.
- Preserve `MP2650` buck/boost dead-band protection: compare capped adapter power (`Fixed 9V/3A` vs `PPS <= 9.4V`), auto-handoff to `5V/3A` Boost when `VBAT >= 4.25V` or `VBUS - 2*VBAT < 500 mV`, reset `REG01 VINDPM` (`set_aicl_point()`) before 5V AICL ramp, and clear the 5V latch immediately during Bypass Charging (`!chip->mmi_chg`) so gaming keeps full `9V/9.4V`.

## 4. Zero-Leak Stealth and Pure-EX01 Userspace Discipline
- Never call `resetprop` (creates `prop_area` holes in `/dev/__properties__/`).
- Never create overlayfs or bind-mounts — use `skip_mount`, NoMount VFS (`nm rule add`), and native `ctl.stop`.
- Never store Xposed config or state in `Settings.Global` — use Vector `XSharedPreferences` (`xposedminversion=93`, `xposedsharedprefs=true`) + payload-free `com.realme.ACTION_RELOAD`.
- Never add `com.google.android.gms` to Xposed/Vector scopes.
- Never add `action.sh`, `webroot/`, or helper binaries to `realme_aio`; keep `com.realme` strictly zero-root (`0` `su` calls) with default OS launcher icon (omit `android:icon`/`roundIcon` and `ic_launcher`).
- Never auto-modify `/data/adb/ksu/susfs_config` or HMA-OSS — report exact `pm list packages -U com.realme` UID so the owner updates hiding lists manually.
- Target strictly `RMX3370_13.1.0.1100(EX01)` (`RMX3370RU`) — never carry over CN01 (`FeatureOption.isExp`, Breeno, HeyTap, `speech_assist_power_wakeup`), ColorOS 14+ (`FlexibleWindow*`), or dead toggles.

## 5. Wireless ADB and Cross-OS Shell Hygiene
- **Never reboot autonomously during wireless ADB sessions:** `persist.adb.tcp.port` is empty on stock `RMX3370RU`, so wireless ADB resets on reboot. Finish pre-reboot deploy/checks and ask the owner to reboot and reconnect.
- **Windows PowerShell 5.1 shell safety:** Never pass multi-line bash scripts with `$(...)`, `$VAR`, or `|` inside double-quoted strings to `wsl` or `adb shell`; pipe Python via single-quoted here-strings (`@' ... '@ | python -`) with `subprocess.run(..., input=script.encode())`. On Linux/macOS, execute directly in native `bash`/`python3`.
