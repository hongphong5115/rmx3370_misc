# Upstream projects and notices

The [MIT license](LICENSE) covers the Toolkit code. Upstream fonts, artwork, build tools and kernel sources retain their own notices and terms.

This guide lists the main components used by RMX3370 Toolkit. Keep the original notices with each component.

| Project | Where it is used |
| --- | --- |
| [NoMount](https://github.com/maxsteeel/nomount) | Runtime for the [Core AIO](modules/realme-aio/) and [Noto Emoji](modules/noto-emoji-u18/) modules |
| [Noto Emoji, Unicode 18.0](https://github.com/googlefonts/noto-emoji/releases/tag/v2026-09-24-unicode18_0) | The [emoji builder](modules/noto-emoji-u18/build_emoji.py) verifies the four font files against pinned SHA-256 values |
| [Android SDK](https://developer.android.com/tools) and [Xposed API](https://github.com/rovo89/XposedBridge) | Build inputs for the [realme app](modules/dev-agy/), which has its own [license file](modules/dev-agy/LICENSE) |
| [RMX3370 Kernel](https://github.com/hongphong5115/kernel_rmx3370) | Kernel source used by the [Windows and WSL scripts](scripts/). See the [kernel license](https://github.com/hongphong5115/kernel_rmx3370/blob/main/COPYING). |

## Fonts and artwork

The fonts in the Noto Emoji ZIP credit Google Inc. The upstream project publishes the [SIL Open Font License 1.1](https://github.com/googlefonts/noto-emoji/blob/v2026-09-24-unicode18_0/2D/fonts/LICENSE) with its font files. The [cracking face preview](https://github.com/googlefonts/noto-emoji/blob/v2026-09-24-unicode18_0/2D/svg/emoji_u1faeb.svg) is the upstream SVG. See [Noto Emoji’s licensing notes](https://github.com/googlefonts/noto-emoji/tree/v2026-09-24-unicode18_0#license) for image resources.

## Local tool downloads

[Windows setup](scripts/setup_tools.ps1) fetches [Android Platform Tools](https://developer.android.com/tools/releases/platform-tools), [payload-dumper-go](https://github.com/ssut/payload-dumper-go), [AnyKernel3](https://github.com/osm0sis/AnyKernel3), [mkbootimg](https://android.googlesource.com/platform/system/tools/mkbootimg/) and [SukiSU patch tools](https://github.com/SukiSU-Nova/SukiSU_patch). [WSL setup](scripts/setup_wsl_toolchain.sh) fetches [ZyC Clang](https://github.com/ZyCromerZ/Clang). Record the revisions you used if you rebuild a package.

[Project overview](README.md) · [Documentation](docs/)
