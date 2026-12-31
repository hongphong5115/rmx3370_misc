<p align="center">
  <a href="https://hongphong5115.github.io/rmx3370_misc/"><img src="docs/assets/banner.svg" width="100%" alt="RMX3370 Toolkit · realme GT Neo 2 · bitra"></a>
</p>

<p align="center">
  <strong>Modules, app tweaks and build tools for the realme GT Neo 2.</strong><br>
  <a href="https://hongphong5115.github.io/rmx3370_misc/"><strong>Explore the documentation →</strong></a> &nbsp;·&nbsp; <a href="https://github.com/hongphong5115/rmx3370_misc/releases/latest">Latest release</a> &nbsp;·&nbsp; <a href="https://github.com/hongphong5115/kernel_rmx3370">RMX3370 Kernel</a>
</p>

<p align="center">
  <a href="https://github.com/hongphong5115/rmx3370_misc/releases/latest"><img src="https://img.shields.io/github/v/release/hongphong5115/rmx3370_misc?label=release&amp;color=b7a6ff&amp;style=flat-square&amp;labelColor=242935" alt="Release"></a>
  <a href="https://github.com/hongphong5115/rmx3370_misc/tree/main/modules"><img src="https://img.shields.io/badge/Android-13-96e5c3?logo=android&amp;logoColor=white&amp;style=flat-square&amp;labelColor=242935" alt="Android 13"></a>
  <a href="modules/dev-agy/README.md"><img src="https://img.shields.io/badge/realme_UI-4.0-b7a6ff?label=realme%20UI&amp;style=flat-square&amp;labelColor=242935" alt="realme UI 4.0"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-ccd5e1?label=license&amp;style=flat-square&amp;labelColor=242935" alt="MIT"></a>
</p>

<p align="center">
  <strong>English</strong> · <a href="README.vi.md">Tiếng Việt</a> &nbsp; / &nbsp; <a href="https://github.com/hongphong5115/rmx3370_misc/issues/new?template=bug_report.yml">Report a bug</a> · <a href="https://github.com/hongphong5115/rmx3370_misc/issues/new?template=feature_request.yml">Request a feature</a>
</p>


## Packages

Want newer emoji? The **Noto Emoji ZIP** is enough. To change rotation for one app or hide the navigation bar, choose **realme** instead. Each download works independently of the other two.

[Check a file](#verify-a-download) · [Build from source](#building-from-source) · [Recovery](#flashing--recovery-notes) · [Get help](#contributing)

| Download · [v1.0.0](https://github.com/hongphong5115/rmx3370_misc/releases/tag/v1.0.0) | What you get |
| --- | --- |
| **[Noto Emoji ZIP](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/noto-emoji-u18-nomount-v2.057.2.zip)**<br>`v2.057.2` | Unicode 18 fonts for Android, EmojiCompat, flags and older renderers. [See the four font files](modules/noto-emoji-u18/build_emoji.py). |
| **[Core AIO ZIP](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/realme-aio-v2.0.1.zip)**<br>`v2.0.1` | A single profile that disables Soter, O1 Ultra Vision and Dolby Atmos together. [Review the profile](modules/realme-aio/profile/). |
| **[realme APK](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/com.realme.apk)**<br>`com.realme` | Set separate actions for each swipe corner, change rotation and system bars per app, or let several apps play audio at once. [Open the app guide](modules/dev-agy/README.md). |

### Before you install

- **Both ZIPs** need NoMount 2.4.x on a compatible kernel. They target Android 13 with realme UI 4.0.
- **The APK** targets Vector 2.2 on the RU firmware `RMX3370_13.1.0.1100(EX01)`. Open its settings from the module manager. The launcher icon is hidden by default.
- **Looking for the kernel?** The [kernel ZIP](https://github.com/hongphong5115/kernel_rmx3370/releases/latest) has its own release and checksum.

## Verify a download

[Select the ZIP or APK in your browser](https://hongphong5115.github.io/rmx3370_misc/#verify). Your browser computes its SHA-256 locally and identifies the matching v1.0.0 package. If there is no match, do not install it.

<details>
<summary>Check with Linux, WSL or Windows PowerShell</summary>

Save [SHA256SUMS.txt](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/SHA256SUMS.txt) beside the files you downloaded.

On Linux or WSL, check that each selected filename appears with `OK`.

```sh
sha256sum --ignore-missing -c SHA256SUMS.txt
```

In PowerShell, compare all 64 characters with the line for each filename.

```powershell
Get-ChildItem -File -Path *.zip,*.apk | Get-FileHash -Algorithm SHA256
```

</details>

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

- **TWRP and F2FS.** A newer recovery can create files that Linux 4.19.157 cannot read. Avoid writing to `/data` or `/sdcard` from an incompatible recovery. The original setup used `/tmp` for temporary files.
- **Qualcomm EDL 9008.** Compare the [partition plans](edl/) and [Windows requirements](tools/). The device-specific Firehose programmer and partition images are separate inputs.
- **Upside-down camera after a region change.** The [sensor comparison](fixes/) shows which axes differ between the two `icm4x6xa` profiles. Check the sensor model before considering a calibration change.

## Contributing

Tell us which package you used, the framework version, your ROM region and what happened. Include only the relevant log lines. [Send security reports privately](https://github.com/hongphong5115/rmx3370_misc/security/advisories/new).

[Contribution guide](.github/CONTRIBUTING.md) · [Support](.github/SUPPORT.md) · [Code of conduct](.github/CODE_OF_CONDUCT.md) · [Security policy](.github/SECURITY.md)

## Credits & license

This toolkit uses [NoMount](https://github.com/maxsteeel/nomount), [Google Noto Emoji](https://github.com/googlefonts/noto-emoji) and [AnyKernel3](https://github.com/osm0sis/AnyKernel3) alongside the [RMX3370 kernel](https://github.com/hongphong5115/kernel_rmx3370).

The toolkit code is available under the [MIT License](LICENSE). Third-party fonts, utilities and kernel sources retain their respective licenses.
