# Local tools and recovery dependencies

The tracked Windows utility is [edl_flash.py](edl/edl_flash.py). It uses the Windows registry, QPST’s `QSaharaServer.exe` and `fh_loader.exe`. The default search location for those programs is `C:\Program Files (x86)\Qualcomm\QPST\bin`.

[Windows setup](../scripts/setup_tools.ps1) populates Android platform tools, payload-dumper-go, AnyKernel3, mkbootimg and KPM files. QPST, device-specific Firehose programmers and stock partition images are **not included**.

> [!CAUTION]
> The EDL utility can write raw partitions. Read the [XML comparison](../edl/) before evaluating a recovery plan. A recognized USB port does not confirm that a programmer or partition layout is compatible.

For a tooling report, include the stage that failed and the redacted tool error. Keep programmers, raw storage traces and unique identifiers private.

[Toolkit overview](../README.md) · [Support](../.github/SUPPORT.md)
