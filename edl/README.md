# Read the EDL plans before using them

Both XML files describe writes to UFS logical unit 4. They specify sector addresses for a particular layout. A matching model name alone cannot confirm that these addresses fit another device.

| Plan | Boot input | Other writes |
| --- | --- | --- |
| [Phase 1](rawprogram_phase1_test.xml) | `boot_phase1_stockdtb.img` | Three vbmeta images and DTBO |
| [Restore](rawprogram_restore_stock.xml) | `boot_stock.img` | Three vbmeta images and DTBO |

> [!WARNING]
> The “test” plan writes partitions. The “restore stock” plan references `*_disabled.img` for the three vbmeta inputs. Neither plan proves a complete return to stock Verified Boot.

The XML does not contain the partition images. If the layout, input files or backup provenance is uncertain, stop and use qualified device support. Keep partition dumps and identifiers private.

[Windows tool requirements](../tools/) · [Installer behavior](../anykernel/)

[Toolkit overview](../README.md) · [Support](../.github/SUPPORT.md)
