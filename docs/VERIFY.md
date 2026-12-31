# Verify a download

[Back to RMX3370 Toolkit](../README.md) · [Release files](https://github.com/hongphong5115/rmx3370_misc/releases/tag/v1.0.0)

Download the package and [SHA256SUMS.txt](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/SHA256SUMS.txt) from the **same release**. Put them in one folder and open a terminal there. Run the check before extracting or installing the file.

## Published SHA-256 values · v1.0.0

```text
6351b4744de3f252c309cd2d4f5e5003d2adb05909ec34439f534e6cc111efc7  realme-aio-v2.0.1.zip
56893517ce3478e3b7ee811d2bcb955f1defca55881e6bb2541a66690d423844  noto-emoji-u18-nomount-v2.057.2.zip
72779f56c6dadd936cf389e51ac95df4415f0017c1d80f7d319a8999580b1550  com.realme.apk
```

Use the line with the exact filename. Compare all 64 characters. Uppercase and lowercase letters are equivalent.

For a different package, replace `realme-aio-v2.0.1.zip` in the examples with the name of your ZIP or APK.

## Windows PowerShell

```powershell
Get-FileHash -LiteralPath .\realme-aio-v2.0.1.zip -Algorithm SHA256 | Format-List
```

## Linux / WSL

```sh
sha256sum --ignore-missing -c SHA256SUMS.txt
```

The output should include `OK` beside every file you downloaded. The command skips packages you did not download. A missing filename in the output means that package was not checked.

## macOS

```sh
shasum -a 256 realme-aio-v2.0.1.zip
```

## If the values differ

If the hash differs, do not install the file. Confirm the version and filename, then download a fresh copy. If the mismatch persists, include both hashes in a [bug report](https://github.com/hongphong5115/rmx3370_misc/issues/new?template=bug_report.yml).

A match shows that the bytes agree with the published checksum. Check the [package requirements](../README.md#before-you-install) separately.

## Comparing a local build

The published checksums apply to files downloaded from the release. A local build can produce a different ZIP hash even when every extracted file matches. For example, zlib and zlib-ng compress the same files differently. Compare the file list, permissions and SHA-256 of each extracted file when checking a rebuild.

The [CI build](../modules/#what-ci-runs) signs the APK with a temporary debug key. Expect a different APK hash. Always verify downloads against the checksum from the same release.
