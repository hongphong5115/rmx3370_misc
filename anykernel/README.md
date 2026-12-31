# What the installer changes

[anykernel.sh](anykernel.sh) is copied into the local package by [build_and_pack.sh](../scripts/build_and_pack.sh). The [kernel release workflow](https://github.com/hongphong5115/kernel_rmx3370/blob/main/.github/workflows/build.yml) carries its own installer text. Review both copies when changing packaging.

| Item | Behavior |
| --- | --- |
| Kernel | Replaces the kernel payload in the boot image with `Image` |
| Ramdisk and device trees | The ZIP supplies no replacement ramdisk, DTB or DTBO |
| Device selection | `do.devicecheck=0` leaves the model check to the user |
| Android Verified Boot | The installer attempts to disable verification in `vbmeta`, `vbmeta_system` and `vbmeta_vendor` |

> [!CAUTION]
> Image-only describes the payload. The installer can still write several partitions and weaken boot verification. Restoring only the boot image may leave the verification state changed.

Before considering installation, verify the exact firmware and keep a known-good recovery path with original images for the affected partitions. See [Android Verified Boot](https://source.android.com/docs/security/features/verifiedboot) for the protection these checks provide.

[Toolkit overview](../README.md) · [Support](../.github/SUPPORT.md)
