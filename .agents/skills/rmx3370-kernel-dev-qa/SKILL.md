---
name: rmx3370-kernel-dev-qa
description: >-
  Build, configure, backport and verify Linux 4.19.157 kernels for the realme GT
  Neo 2 (RMX3370, SM8250, realme UI 4.0) with SukiSU Nova, SUSFS, NoMount 2.4.1
  and KPM (kpimg 0xe00) on Linux, macOS (Linux VM or container) and Windows with WSL2.
---

# RMX3370 kernel build and device verification

## 1. Build environment

- **Repositories.** Kernel source lives in `hongphong5115/kernel_rmx3370` (`main`). Modules, scripts and `stock/stock.config` live in `hongphong5115/rmx3370_misc` (`main`).
- **Filesystem.** Clone and build on a case-sensitive Linux filesystem (native ext4, btrfs or xfs, or WSL2 ext4). Do not use NTFS or case-insensitive APFS.
- **Toolchain.** Use ZyC Clang `10.0.1`, LLD `10.0.1` and `aarch64-linux-gnu-` / `arm-linux-gnueabi-` binutils. `scripts/setup_wsl_toolchain.sh` in `rmx3370_misc` installs this toolchain on Ubuntu or Debian 22.04 and 24.04.
- **KPM patching.** Use `kptools-linux` and `kpimg` (`0xe00`) from `SukiSU-Nova/SukiSU_patch`.

```bash
export PATH="$CLANG_DIR/bin:$PATH"
MAKE_FLAGS=(
  O=out ARCH=arm64 CC=clang LD=ld.lld
  AR=llvm-ar NM=llvm-nm OBJCOPY=llvm-objcopy OBJDUMP=llvm-objdump STRIP=llvm-strip
  CROSS_COMPILE=aarch64-linux-gnu- CROSS_COMPILE_ARM32=arm-linux-gnueabi-
)

make "${MAKE_FLAGS[@]}" vendor/kona-perf_defconfig
make "${MAKE_FLAGS[@]}" olddefconfig
# Required for the SukiSU Nova KSU_PREINIT static aarch64 nolibc runner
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

## 2. Kernel build and driver notes

### Compiler and early-boot constraints

- Keep `CONFIG_LTO_NONE=y`, `CONFIG_JUMP_LABEL=n`, `CONFIG_SHADOW_CALL_STACK=n` and `CONFIG_RANDOM_TRUST_BOOTLOADER=n`.
- Clang `10.0.1` rejects `-mtune=cortex-a77` (use `cortex-a55`, `cortex-a75`, `cortex-a76` or `kryo`) and `-Wunused-but-set-variable` (guard with `$(call cc-option,...)`).
- Remove `out/` before switching LTO or linker flags so stale objects are not reused.

### OPLUS charging (`OPLUS_CHG`, `MP2650`, `usbpd0`, `RK826`)

- **Kconfig placement.** Files in `drivers/power/oplus/v1/` are symlinks to `drivers/power/oplus/`, and `v1/Kconfig` is gated by `if OPLUS_CHARGER`, which is unset on RMX3370 (`CONFIG_OPLUS_SM8250_CHARGER=y`). Place new charger Kconfig options in `drivers/power/Kconfig` outside `if OPLUS_CHARGER` so `olddefconfig` keeps them.
- **Single-object builds.** Build `drivers/power/oplus/v1/oplus_charger.o` rather than `drivers/power/oplus/*.o` so `v1/Makefile` include flags apply.
- **Charging policy.** `/sys/kernel/fast_charge/` is intentionally absent because limits are compiled in. `include/linux/oplus_custom_charge.h` sets `OPLUS_FC_PD_PPS_VBUS_MV=9400`, `OPLUS_FC_PD_TO_5V_VBATT_MV=4250`, `OPLUS_FC_PD_TO_9V_VBATT_MV=4050` (200 mV hysteresis) and `OPLUS_FC_PD_MIN_HEADROOM_MV=500`.
- **PD and 5 V handoff.** `oplus_pdo_prefer_pps()` in `drivers/usb/pd/policy_engine.c` compares capped adapter power `(u64)pps_vbus_mv * best_pps_ma >= (u64)9000 * best_fixed9_ma`, independent of thermal tiers so PD mode does not oscillate. `oplus_fc_update_pd_vbat_5v_latch()` in `drivers/power/oplus/oplus_charger.c` and `charger_ic/oplus_battery_msm8250.c` runs every 5 seconds to switch from 9 V buck to `5 V / 3 A` boost when `VBAT >= 4.25 V` or `VBUS - 2 * VBAT < 500 mV`, preventing `MP2650` Hi-Z oscillation (`REG48 bit0=1`) on high-resistance cables or aged cells. It clears immediately during Bypass Charging (`!chip->mmi_chg`) so gaming stays at 9 V or 9.4 V, and `oplus_chg_pdqc_to_normal()` resets `set_aicl_point()` (`REG01 VINDPM` from `8500 mV` to `4520 mV`) before `input_current_limit_write()`.

### SM8250 display (`techpack/display/msm/sde/`)

- Place display Kconfig options in `drivers/gpu/drm/msm/Kconfig`.
- **Disabled SDE LTM (`CONFIG_SDE_DISABLE_LTM=y`).** Set `sde_cfg->ltm_count = 0`, skip `SDE_DSPP_LTM` and `sblk->ltm.*` in `sde_dspp_parse_dt()` and clear `MDSS_INTR_LTM_0_INTR` and `MDSS_INTR_LTM_1_INTR` in `_sde_hardware_pre_caps()` (`sde_hw_catalog.c`). `libsdedrm.so` returns `-95` (`-EOPNOTSUPP`) while DC Dimming, HBM, PCC, RC and VRR remain intact.
- **Manual high brightness mode (`CONFIG_OPLUS_UNLOCK_HBM_BACKLIGHT=y`).** Apply the 90/10 curve on the Samsung E4 panel (`AMS662ZS01`) strictly inside `sde_backlight_device_update_status()` in `sde_connector.c`. Keep 0 to 90% (`1..1842`) at the stock mapping so indoor auto-brightness stays unchanged, and map 90 to 100% (`1843..2047`) into `2048..4095`. Never scale inside `dsi_panel_set_backlight()`, which double-scales fingerprint exit brightness.

### Memory, storage and backports

- **MGLRU (`0x0003`) with `kshrink_slabd` and `multi-kswapd`.** Never overwrite `current->reclaim_state` with global `&async_reclaim_state`. Harvest reclaimed counts with `xchg(&async_reclaim_state.reclaimed_slab, 0)` into per-thread `reclaim_state`, track explicit `kzalloc` ownership in `alloc_mm_walk()` and `free_mm_walk()` and restrict `&pgdat->mm_walk` reuse to primary `pgdat->kswapd[0]`.
- **Header ordering.** Include local `compat.h` after kernel headers to avoid `__bitmap_set` and `struct_size` conflicts.
- **`fs/ntfs3`.** Never call `sync_inode_metadata(&ni->vfs_inode, 1)` inside `ntfs_set_state()` when `dirty == NTFS_DIRTY_ERROR`, which deadlocks on VFS `I_SYNC`.
- **ZSTD `1.5.2`.** Keep the `ZSTD_COMMON` split and two-argument `zstd_get_params(level, estimated_src_size)` across `crypto/zstd`, `f2fs`, `squashfs`, `btrfs` and `pstore`.
- **ZIP packaging.** Set `zi.compress_type = zipfile.ZIP_DEFLATED` explicitly when building AnyKernel3 archives in Python.

## 3. Device verification

- **Do not rely on `/proc/config.gz` for new options.** It is spoofed to match `stock_defconfig` (`zcat /proc/config.gz | sha256sum` equals `ae25610534f3da161c1cd07067c39add4112afb62ad7665824b2aaaaab3ee226`). Verify features through sysfs, `dmesg`, `logcat`, mounts or syscalls.
- **Benign `dmesg` noise.** Stock OPLUS `hung_task_enhance` traces for `uid_add_thread` and `uid_remove_thre` in `D` state are expected and separate from `Oops:` or `BUG:` errors.
- **Boot splash triage.** Inspect `/data/adb/ksu/log/dmesg.old.log` and `logcat.old.log` first. `ReZygisk 1.0.0 (515)` (`zygisk-ptrace64`) can intermittently deadlock right after `zygote64` and `zygote32` launch, which is a userspace issue rather than a kernel fault.
- **Battery and Bypass Charging telemetry.** `BQ28Z610` reports per-cell `voltage_now` in microvolts and series capacity (1-cell equivalent mAh is `2 * battery_fcc`, pack voltage is `2 * cell_mV`). Direct Bypass power (`mmi_charging_enable=0`, `input_suspend=0`, `IBAT=0 mA`) is `(usb/voltage_now / 1000) * usb/input_current_now / 1_000_000` in watts. Key `MP2650` (`5-005c`) registers are `REG00` (IINLIM), `REG01` (VINDPM), `REG02` (ICHG), `REG04` (VFLOAT), `REG13` (charge status) and `REG48` (bit 0 is Hi-Z).
- **Writable filesystem tests under SELinux Enforcing.** Do not run `chcon u:object_r:system_file:s0` on a writable `loop` image (`-EIO`). Create a temporary device via `/sys/class/zram-control/hot_add` (`/dev/block/zram<N>`), mount with `-o context=u:object_r:vfat:s0`, then unmount, write `1` to `reset` and call `hot_remove`. Use `loop,ro` only for 2048-byte-sector `iso9660`.
- **Post-flash checklist.**
  1. **Root and stealth.** Verify stock `uname -a`, `config.gz` SHA-256, zero `ksu_`, `susfs_`, `nomount_` or `nm_` entries in `/proc/kallsyms`, `KP sukisu_kpm_supercall_install done: 0`, SELinux Enforcing and active NoMount `2.4.1`.
  2. **Hardware and idle.** Verify `34/34` SLPI sensors in `dumpsys sensorservice`, zero real Oops, BUG, Panic or EUCLEAN messages, active `boeffla_wl_blocker` (zero `qcom_rx_wakelock` wakeup aborts), `wq_power_efficient=Y`, `sda=[deadline]`, `wbt_lat_usec=2000`, absent `/sys/kernel/fast_charge/` (`ENOENT`), LTM `-95` in `logcat` and zero LTM interrupts.
  3. **Network and memory.** Verify `default_qdisc=fq`, `tcp_cc=bbr`, WireGuard, `fq`, `fq_codel`, `cake` and `tbf`, `iptables TTL` and `ip6tables HL`, ARM64 NEON and CE crypto `selftest: passed`, `MGLRU=0x0003`, `DAMON_RECLAIM` and `zram0 [zstd]`.
  4. **Disabled debug options.** Verify the absence of `/proc/sched_debug`, `/proc/schedstat`, `/proc/1/autogroup`, `/sys/fs/smackfs`, `/sys/kernel/security/apparmor`, `kmalloc-64/{trace,validate}`, `__list_add_valid`, `mmc_test`, `coresight`, `sig_enforce=N` and any `.llvm.` or `scs_init` symbols.
