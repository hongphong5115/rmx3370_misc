# Stock reference files

| File | What to compare |
| --- | --- |
| [boot_info.txt](boot_info.txt) | Parsed header version 2, 4096-byte pages and load addresses |
| [Example arguments](boot_mkbootimg_args.example.txt) | How header fields map to `mkbootimg` options |
| [stock.config](stock.config) | Configuration captured for comparison with a kernel build |
| [Sensor profile](icm4x6xa_0_platform.orient.bak) | The original axis mapping in the [orientation comparison](../fixes/) |

The sample header records OS version `12.0.0` and patch level `2024-10`. These are fields in one boot image. Check Android Settings for the installed ROM and full build number before comparing with the Android 13 project target.

The sample paths refer to local files excluded by [.gitignore](../.gitignore). This directory contains reference data only. Keep original partition images and personal backups outside public reports.

[Toolkit overview](../README.md) · [Support](../.github/SUPPORT.md)
