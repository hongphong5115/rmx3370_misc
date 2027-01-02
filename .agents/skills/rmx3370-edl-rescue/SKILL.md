---
name: rmx3370-edl-rescue
description: >-
  Flash, rescue and back up partitions on the realme GT Neo 2 (RMX3370, Qualcomm
  SM8250 UFS) in EDL 9008 mode on Windows (QPST 2.7) and Linux (bkerler/edl).
---

# RMX3370 Qualcomm EDL 9008 recovery guide

## 1. Prerequisites

- **Firehose loader.** Use `prog_firehose_ddr4_fwupdate.elf` (OPLUS SM8250 DDR4 programmer). Keep it out of public repositories.
- **Stock backups.** Keep offline backups of the active RU (`EX01`) and original CN partitions.
- **UFS geometry.** Always use `--memoryname=ufs --sectorsizeinbytes=4096`.
- **Protected partitions.** Never flash, erase or modify `xbl`, `xbl_config`, `ddr`, `mdmddr`, `LUN 1` or `LUN 3`.

## 2. Verified UFS sectors

All sector offsets use 4096-byte UFS sectors.

| Partition | LUN | `start_sector` | `num_partition_sectors` | Size |
| :--- | :---: | :---: | :---: | :--- |
| `misc` | `0` | `8200` | `1` (BCB) | 4 KB (entry) |
| `boot` | `4` | `79366` | `24576` | 96 MB |
| `vbmeta_system` | `4` | `104250` | `16` | 64 KB |
| `vbmeta_vendor` | `4` | `104266` | `16` | 64 KB |
| `vbmeta` | `4` | `104282` | `16` | 64 KB |
| `dtbo` | `4` | `104298` | `6144` | 24 MB |
| `recovery` | `4` | `120218` | `32768` | 128 MB |

## 3. Triage before flashing

Check `adb devices` and USB device enumeration (`VID_05C6` for Qualcomm, `VID_22D9` for realme) before starting EDL.

- **Black screen after reboot with zero USB devices.** This usually indicates a stuck `sync()` during shutdown. Hold `Power + Vol Up` for 8 to 12 seconds until the phone vibrates or shows the logo before trying EDL.
- **Stuck on the realme or Android boot splash.** Enter EDL 9008. Because the DeepTest token is lost on this unit, `Power + Vol Down` cannot open Fastboot or Recovery.
- **Post-recovery log check.** After the phone boots again, check `/data/adb/ksu/log/dmesg.old.log` and `logcat.old.log` for a `ReZygisk` `zygisk-ptrace64` deadlock before blaming the kernel.

## 4. Windows host (QPST 2.7)

1. Verify the programmer and image paths and confirm `image_size <= partition_size`. Stop any leftover `QSaharaServer.exe` or `fh_loader.exe` processes.
2. Start a `0.15`-second polling loop for `VID_05C6&PID_9008` before asking the owner to enter EDL so the handshake completes within the 10-second window.
3. Upload the programmer and flash with `--reset`:

```powershell
QSaharaServer.exe -p \.\COM<X> -s 13:<path>\prog_firehose_ddr4_fwupdate.elf
fh_loader.exe --port=\.\COM<X> --memoryname=ufs --lun=4 --start_sector=79366 --sectorsizeinbytes=4096 --sendimage="<RU_BACKUP>\lun4_boot.img" --noprompt --showpercentagecomplete --zlpawarehost=1 --reset
```

4. Delete any stray `port_trace.txt` created by `fh_loader.exe` in the working directory.

## 5. Linux host (`bkerler/edl`)

Install `bkerler/edl` and udev rules for Qualcomm `05c6:9008`. Launch the command first so it catches the device as soon as it connects:

```bash
edl --loader=/path/to/prog_firehose_ddr4_fwupdate.elf --memory=ufs w boot /path/to/RU_backup/lun4_boot.img --lun=4
edl --loader=/path/to/prog_firehose_ddr4_fwupdate.elf --memory=ufs reset
```

## 6. Boot straight into TWRP

During a normal Android boot, realme UI overwrites custom recovery through `vendor_flash_recovery`.

1. Confirm Orange State and decompress the recovery image's gzip or lz4 ramdisk to verify `twres/` or `system/bin/twrp`.
2. Create a 4096-byte BCB file `misc_boot_recovery.bin` starting with ASCII `boot-recovery` and padded with null bytes.
3. Flash both partitions in a single XML session with `--reset`:
   - `recovery`: `LUN 4`, `start_sector=120218`, `num_partition_sectors=32768`
   - `misc`: `LUN 0`, `start_sector=8200`, `num_partition_sectors=1`
4. On reset, `abl` reads `misc` and boots directly into TWRP.
5. In TWRP, push packages only to `/tmp/`, remove `/data/media/0/TWRP` and `/data/recovery`, run `sync` and unmount `/data` before rebooting.

## 7. Full firmware restore

- **Windows command.** Run `fh_loader.exe --port=\.\COM<X> --memoryname=ufs --search_path="<RU_BACKUP>" --sendxml=rawprogram_firmware_all.xml,patch0.xml --noprompt --showpercentagecomplete --zlpawarehost=1 --reset`.
- **Userdata handling.** Skip `userdata` during full UFS dumps and rely on `patch0.xml` (`NUM_DISK_SECTORS-6.`) for dynamic expansion.
