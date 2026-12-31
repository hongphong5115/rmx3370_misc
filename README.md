# RMX3370 Toolkit

**English** · [Vietnamese](README.vi.md)

<a href="https://github.com/hongphong5115/rmx3370_misc/releases/latest"><img src="https://img.shields.io/github/v/release/hongphong5115/rmx3370_misc?label=release&amp;color=2878b5&amp;style=flat-square&amp;labelColor=242935" alt="Release"></a>
<a href="https://github.com/hongphong5115/rmx3370_misc/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/hongphong5115/rmx3370_misc/ci.yml?branch=main&amp;label=CI&amp;style=flat-square&amp;labelColor=242935" alt="CI"></a>
<a href="https://github.com/hongphong5115/rmx3370_misc/actions/workflows/codeql.yml"><img src="https://img.shields.io/github/actions/workflow/status/hongphong5115/rmx3370_misc/codeql.yml?branch=main&amp;label=CodeQL&amp;style=flat-square&amp;labelColor=242935" alt="CodeQL"></a>
<a href="https://github.com/hongphong5115/rmx3370_misc/tree/main/modules"><img src="https://img.shields.io/badge/Android-13-4c8b6e?logo=android&amp;logoColor=white&amp;style=flat-square&amp;labelColor=242935" alt="Android 13"></a>
<a href="modules/dev-agy/README.md"><img src="https://img.shields.io/badge/realme_UI-4.0-2878b5?label=realme%20UI&amp;style=flat-square&amp;labelColor=242935" alt="realme UI 4.0"></a>
<a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-677484?label=license&amp;style=flat-square&amp;labelColor=242935" alt="MIT"></a>

Two NoMount modules and a Vector app for the **realme GT Neo 2** (`RMX3370`, `bitra`). You can install each package on its own. The repository also contains the Windows and WSL scripts for building a kernel ZIP.

**[Latest release](https://github.com/hongphong5115/rmx3370_misc/releases/latest)** · [Documentation](docs/) · [RMX3370 Kernel](https://github.com/hongphong5115/kernel_rmx3370) · [Report a bug](https://github.com/hongphong5115/rmx3370_misc/issues/new?template=bug_report.yml) · [Request a feature](https://github.com/hongphong5115/rmx3370_misc/issues/new?template=feature_request.yml)

## Packages

**v1.0.0** identifies the Toolkit release. Each download has its own version and requirements. Choose the package that matches what you want to change.

[Check a file](#verify-a-download) · [Build from source](#building-from-source) · [Recovery](#flashing--recovery-notes) · [Get help](#contributing)

| Download · [v1.0.0](https://github.com/hongphong5115/rmx3370_misc/releases/tag/v1.0.0) | What you get |
| --- | --- |
| **[Noto Emoji ZIP](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/noto-emoji-u18-nomount-v2.057.2.zip)**<br>`v2.057.2` | Unicode 18 fonts for Android, EmojiCompat, flags and older renderers. [See the four font files](modules/noto-emoji-u18/build_emoji.py). |
| **[Core AIO ZIP](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/realme-aio-v2.0.1.zip)**<br>`v2.0.1` | A single profile that disables Soter, O1 Ultra Vision and Dolby Atmos together. [Review the profile](modules/realme-aio/profile/). |
| **[realme APK](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/com.realme.apk)**<br>`v1.3.0` | Set separate actions for each swipe corner, change rotation and system bars per app, or let several apps play audio at once. [Open the app guide](modules/dev-agy/README.md). |

### Before you install

- **Both ZIPs** need NoMount 2.4.x on a compatible kernel. They target Android 13 with realme UI 4.0.
- **The realme APK** (`com.realme`) targets Vector 2.2 on the RU firmware `RMX3370_13.1.0.1100(EX01)`. Open its settings from the module manager. The launcher icon is hidden by default.
- **Looking for the kernel?** The [kernel ZIP](https://github.com/hongphong5115/kernel_rmx3370/releases/latest) has its own release and checksum.

### Noto Emoji preview

<a href="https://github.com/googlefonts/noto-emoji/releases/tag/v2026-09-24-unicode18_0"><img align="right" width="84" alt="Noto Emoji, cracking face" src="https://raw.githubusercontent.com/googlefonts/noto-emoji/v2026-09-24-unicode18_0/2D/svg/emoji_u1faeb.svg"></a>

The image on the right is Google’s [Noto artwork](https://github.com/googlefonts/noto-emoji/blob/v2026-09-24-unicode18_0/2D/svg/emoji_u1faeb.svg) for *cracking face*, a character added in [Unicode Emoji 18.0](https://unicode.org/emoji/charts-18.0/emoji-released.html).

Copy **🫫** (`U+1FAEB`) into the app you want to check. A box usually means that the app or its font lacks the glyph. An app with its own emoji set may show a different design.

<br clear="right">

## Verify a download

Compare the SHA-256 of each ZIP or APK with its entry in [SHA256SUMS.txt](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/SHA256SUMS.txt). If any value differs, do not install that file.

[Windows, Linux and macOS instructions](docs/VERIFY.md) · [Release notes](https://github.com/hongphong5115/rmx3370_misc/releases/tag/v1.0.0) · [Source at v1.0.0](https://github.com/hongphong5115/rmx3370_misc/tree/v1.0.0)

## Building from source

```sh
git clone --depth 1 https://github.com/hongphong5115/rmx3370_misc.git
cd rmx3370_misc
```

For a module or APK, follow the [package build guide](modules/). The Python builders put their output in `out/`. You can compile the app tests without connecting a phone.

For a kernel ZIP, use the [Windows and WSL2 scripts](scripts/). They bring together the kernel source, toolchain and [AnyKernel3 installer](anykernel/). The [stock reference files](stock/) document one boot image layout.

## Flashing & recovery notes

> [!CAUTION]
> Both EDL plans write partitions, including the one named `test`. The restore plan uses three vbmeta images with verification disabled. Keep the original partition images for your device. Writing the wrong layout can prevent the phone from booting.

- **TWRP and F2FS.** A newer recovery can create files that Linux 4.19.157 cannot read. Avoid writing to `/data` or `/sdcard` from an incompatible recovery. The original setup kept temporary files in `/tmp`.
- **Qualcomm EDL 9008.** Compare the [partition plans](edl/) and [Windows requirements](tools/). The device-specific Firehose programmer and partition images are separate inputs.
- **Upside-down camera after a region change.** The [sensor comparison](fixes/) shows which axes differ between the two `icm4x6xa` profiles. Check the sensor model before considering a calibration change.

## Contributing

[Ask a question](https://github.com/hongphong5115/rmx3370_misc/discussions/categories/q-a) · [Report a build failure](https://github.com/hongphong5115/rmx3370_misc/issues/new?template=build_report.yml) · [Search issues](https://github.com/hongphong5115/rmx3370_misc/issues)

Tell us which package you used, the framework version, your ROM region and what happened. Include only the relevant log lines. [Send security reports privately](https://github.com/hongphong5115/rmx3370_misc/security/advisories/new).

[Contribution guide](.github/CONTRIBUTING.md) · [Support](.github/SUPPORT.md) · [Code of conduct](.github/CODE_OF_CONDUCT.md) · [Security policy](.github/SECURITY.md)

## Credits & license

This toolkit uses [NoMount](https://github.com/maxsteeel/nomount), [Google Noto Emoji](https://github.com/googlefonts/noto-emoji) and [AnyKernel3](https://github.com/osm0sis/AnyKernel3) alongside the [RMX3370 kernel](https://github.com/hongphong5115/kernel_rmx3370).

The toolkit code is available under the [MIT License](LICENSE). Third-party fonts, utilities and kernel sources retain their respective licenses.

[Upstream projects and notices](THIRD-PARTY-NOTICES.md)
