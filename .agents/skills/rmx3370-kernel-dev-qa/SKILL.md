---
name: rmx3370-kernel-dev-qa
description: >-
  Build, configure, backport, and live-test Linux 4.19.157 kernels for Realme GT
  Neo 2 (RMX3370 / SM8250, Realme UI 4.0) with SukiSU-Nova, SUSFS, NoMount v2.4.1,
  and KPM (kpimg v0xe00) across Linux, macOS (Linux VM/container), and Windows+WSL2.
---

# RMX3370 Kernel Development and Hardware QA Runbook

## 1. Environment and Build Procedure (OS-Agnostic)
- **Kernel repository:** `hongphong5115/kernel_rmx3370` (`main`)
- **Toolkit repository:** `hongphong5115/rmx3370_misc` (`main`)
- **Filesystem:** Always clone and build on a case-sensitive POSIX filesystem (native Linux ext4/btrfs/xfs, or WSL2 ext4 — never NTFS or case-insensitive APFS).
- **Toolchain:** ZyC Clang `10.0.1` + LLD `10.0.1` + `aarch64-linux-gnu-` / `arm-linux-gnueabi-` binutils (`scripts/setup_wsl_toolchain.sh` in `rmx3370_misc` works on Ubuntu/Debian 22.04/24.04).
- **KPM patching:** `kptools-linux` + `kpimg` (`v0xe00`) from `SukiSU-Nova/SukiSU_patch`.
- **Stock baseline config:** `stock/stock.config` in `rmx3370_misc`.

```bash
export PATH="$CLANG_DIR/bin:$PATH"
MAKE_FLAGS=(
  O=out ARCH=arm64 CC=clang LD=ld.lld
  AR=llvm-ar NM=llvm-nm OBJCOPY=llvm-objcopy OBJDUMP=llvm-objdump STRIP=llvm-strip
  CROSS_COMPILE=aarch64-linux-gnu- CROSS_COMPILE_ARM32=arm-linux-gnueabi-
)

make "${MAKE_FLAGS[@]}" vendor/kona-perf_defconfig
make "${MAKE_FLAGS[@]}" olddefconfig
# Required for SukiSU-Nova KSU_PREINIT static aarch64 nolibc runner.elf
make "${MAKE_FLAGS[@]}" headers_install
test -f out/usr/include/linux/unistd.h

export KBUILD_BUILD_VERSION="1"
export KBUILD_BUILD_TIMESTAMP="Mon Oct 14 18:50:16 CST 2024"
export KBUILD_BUILD_USER="root"
export KBUILD_BUILD_HOST="dg02-pool06-kvm9"
export KBUILD_BUILD_COMPILER="clang version 10.0.7 for Android NDK, GNU ld (binutils-2.27-bd24d23f) 2.27.0.20170315"

make -j"$(nproc)" "${MAKE_FLAGS[@]}" Image

./kptools-linux -p -i out/arch/arm64/boot/Image -k kpimg -o oImage
./kptools-linux -l -i oImage   # expect patched=true, version=0xe00
```

## 2. RMX3370 Linux 4.19.157 Engineering Pitfalls

### Early-Boot and Compiler Constraints
- Keep `CONFIG_LTO_NONE=y`, `CONFIG_JUMP_LABEL=n`, `CONFIG_SHADOW_CALL_STACK=n`, and `CONFIG_RANDOM_TRUST_BOOTLOADER=n`.
- Clang `10.0.1` rejects `-mtune=cortex-a77` (use `cortex-a55`, `cortex-a75`, `cortex-a76`, or `kryo`) and `-Wunused-but-set-variable` (guard with `$(call cc-option,...)`).
- Always `rm -rf out` before changing LTO or linker flags so stale objects never mix.

### OPLUS Charging (`OPLUS_CHG`, `MP2650`, `usbpd0`, `RK826`)
- **Kconfig placement:** `drivers/power/oplus/v1/` files are symlinks to `drivers/power/oplus/`, and `v1/Kconfig` is gated by `if OPLUS_CHARGER` (unset on RMX3370, which uses `CONFIG_OPLUS_SM8250_CHARGER=y`). Place new charger Kconfigs in `drivers/power/Kconfig` outside `if OPLUS_CHARGER` or `olddefconfig` drops them silently.
- **Single-TU builds:** Build `drivers/power/oplus/v1/oplus_charger.o` (not `drivers/power/oplus/*.o`) so `v1/Makefile` include flags apply.
- **Zero-sysfs MAX Charging architecture:**
  - `/sys/kernel/fast_charge/` is intentionally absent (hard-wired from boot).
  - `include/linux/oplus_custom_charge.h`: `OPLUS_FC_PD_PPS_VBUS_MV=9400`, `OPLUS_FC_PD_TO_5V_VBATT_MV=4250`, `OPLUS_FC_PD_TO_9V_VBATT_MV=4050` (`200 mV` hysteresis), `OPLUS_FC_PD_MIN_HEADROOM_MV=500`.
  - `drivers/usb/pd/policy_engine.c`: `oplus_pdo_prefer_pps(pps_vbus_mv)` compares capped adapter power `(u64)pps_vbus_mv * best_pps_ma >= (u64)9000 * best_fixed9_ma`, independent of dynamic thermal tiers so PD mode never flaps.
  - `drivers/power/oplus/oplus_charger.c` and `charger_ic/oplus_battery_msm8250.c`: `oplus_fc_update_pd_vbat_5v_latch()` runs once per 5s `update_work` tick to hand off from 9V Buck to `5V/3A` Boost when `VBAT >= 4.25V` or `VBUS - 2*VBAT < 500 mV` (preventing `MP2650` `~1 Hz` Hi-Z oscillation `REG48 bit0=1` on high-resistance cables or aged 2S cells). It clears immediately when `!chip->mmi_chg` (Bypass Charging) so gaming stays at `9V/9.4V`, and `oplus_chg_pdqc_to_normal()` resets `set_aicl_point()` (`REG01 VINDPM` `8500 mV -> 4520 mV`) before `input_current_limit_write()`.

### SM8250 Display (`techpack/display/msm/sde/`)
- Add display Kconfigs in `drivers/gpu/drm/msm/Kconfig`.
- **Hard-disabled SDE LTM (`CONFIG_SDE_DISABLE_LTM=y`):** Set `sde_cfg->ltm_count = 0`, skip `SDE_DSPP_LTM` / `sblk->ltm.*` in `sde_dspp_parse_dt()`, and clear `MDSS_INTR_LTM_0_INTR`/`1` in `_sde_hardware_pre_caps()` (`sde_hw_catalog.c`). `libsdedrm.so` cleanly returns `-95` (`-EOPNOTSUPP`) while preserving DC Dimming, HBM, PCC, RC, and VRR.
- **Manual Global HBM (`CONFIG_OPLUS_UNLOCK_HBM_BACKLIGHT=y`, Samsung E4 `AMS662ZS01`):** Place the `90/10` piecewise curve strictly in `sde_connector.c` (`sde_backlight_device_update_status()`): keep `0-90%` (`1..1842`) 1:1 stock (preserving indoor Auto-Brightness) and ramp `90-100%` (`1843..2047`) into `2048..4095`. Never scale inside `dsi_panel_set_backlight()` (double-scales FOD fingerprint exit).

### Memory, Storage and Backports
- **MGLRU (`0x0003`) + `kshrink_slabd`/`multi-kswapd`:** Never overwrite `current->reclaim_state` with global `&async_reclaim_state`. Harvest via `xchg(&async_reclaim_state.reclaimed_slab, 0)` into per-thread `reclaim_state`, track explicit `kzalloc` ownership in `alloc_mm_walk()`/`free_mm_walk()`, and limit `&pgdat->mm_walk` reuse to primary `pgdat->kswapd[0]`.
- **4.19 headers:** Include local `compat.h` after kernel headers to avoid `__bitmap_set` / `struct_size` clashes.
- **`fs/ntfs3`:** Never call `sync_inode_metadata(&ni->vfs_inode, 1)` inside `ntfs_set_state()` when `dirty == NTFS_DIRTY_ERROR` (self-deadlocks on VFS `I_SYNC`).
- **ZSTD `v1.5.2`:** Keep `ZSTD_COMMON` split and 2-argument `zstd_get_params(level, estimated_src_size)` across `crypto/zstd`, `f2fs`, `squashfs`, `btrfs`, and `pstore`.
- **`zipfile` packaging:** Explicitly set `zi.compress_type = zipfile.ZIP_DEFLATED`.

## 3. Live Hardware Verification Checklist (`RMX3370RU`)
- **Do not trust `/proc/config.gz` for new features:** It is spoofed 1:1 to `stock_defconfig` (`zcat /proc/config.gz | sha256sum` = `ae25610534f3da161c1cd07067c39add4112afb62ad7665824b2aaaaab3ee226`). Verify features via runtime sysfs, `dmesg`, `logcat`, mounts, or syscalls.
- **Benign `dmesg` noise:** Ignore stock OPLUS `hung_task_enhance` stack traces for `uid_add_thread`/`uid_remove_thre` in `D`-state when auditing real `Oops:`/`BUG:` errors.
- **Boot splash hang triage:** Always inspect `/data/adb/ksu/log/dmesg.old.log` and `logcat.old.log` first — `ReZygisk v1.0.0 (515)` (`zygisk-ptrace64`) has a known intermittent fork-handoff deadlock right after `zygote64`/`zygote32` launch (userspace, not kernel).
- **2S Battery and Bypass Charging telemetry:**
  - `BQ28Z610` reports per-cell `voltage_now` (uV) and series capacity: 1-cell equivalent mAh = `2 * battery_fcc`, pack voltage = `2 * cell_mV`.
  - Direct Bypass power (`mmi_charging_enable=0`, `input_suspend=0`, `IBAT=0 mA`) = `(usb/voltage_now / 1000) * usb/input_current_now / 1_000_000` (W).
  - `MP2650` (`5-005c`) key registers: `REG00` (IINLIM), `REG01` (VINDPM), `REG02` (ICHG), `REG04` (VFLOAT), `REG13` (charge status), `REG48` (bit 0 = Hi-Z).
- **Safe RW FS / ZRAM testing under SELinux Enforcing:** Never `chcon u:object_r:system_file:s0` on a writable `loop` image (`-EIO`). Use `/sys/class/zram-control/hot_add` (`/dev/block/zram<N>`) with `-o context=u:object_r:vfat:s0`, then `umount`, `echo 1 > reset`, and `hot_remove`. Reserve `loop,ro` for 2048B-sector `iso9660`.
- **Core post-flash verification:**
  1. **Stealth & Root:** 1:1 `uname -a`, `config.gz` SHA-256, `0` `ksu_`/`susfs_`/`nomount_`/`nm_` leaks in `/proc/kallsyms`, `KP sukisu_kpm_supercall_install done: 0`, `SELinux Enforcing`, NoMount `v2.4.1` active.
  2. **Hardware & Idle:** `34/34` SLPI sensors (`dumpsys sensorservice`), `0` real Oops/BUG/Panic/EUCLEAN, `boeffla_wl_blocker` active (`0` `qcom_rx_wakelock` wakeup aborts), `wq_power_efficient=Y`, `sda=[deadline]`, `wbt_lat_usec=2000`, `/sys/kernel/fast_charge/` absent (`ENOENT`), LTM `-95` in `logcat` + `0` LTM IRQs.
  3. **Network & Memory:** `default_qdisc=fq`, `tcp_cc=bbr`, WireGuard + `fq`/`fq_codel`/`cake`/`tbf`, `iptables TTL`/`ip6tables HL`, ARM64 NEON/CE crypto `selftest: passed`, `MGLRU=0x0003`, `DAMON_RECLAIM`, `zram0 [zstd]`.
  4. **Disabled options audit:** Confirm absence of `/proc/sched_debug`, `/proc/schedstat`, `/proc/1/autogroup`, `/sys/fs/smackfs`, `/sys/kernel/security/apparmor`, `kmalloc-64/{trace,validate}`, `__list_add_valid`, `mmc_test`, `coresight`, `sig_enforce=N`, and `0` `.llvm.`/`scs_init` symbols.
