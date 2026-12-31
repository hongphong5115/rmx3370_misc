# Handling a report about RMX3370 Toolkit

For a suspected vulnerability, use [private reporting](https://github.com/hongphong5115/rmx3370_misc/security/advisories/new). This guide covers a report about a published file or a device risk.

## Establish what changed

1. Record the tag, asset name, download URL, time and reported SHA-256. Keep personal data and unpublished findings private.
2. Compare a fresh copy of the asset with the [checksum manifest](../docs/VERIFY.md), the GitHub asset digest and the release notes. A stale line in the notes and a changed binary require different responses.
3. Identify the affected ZIP or APK and its version. Compare the package with its builder and inputs. For recovery references, record the exact plan and partition names without collecting a user’s device dump.

## Protect users

If the package or its origin is uncertain, warn users to pause installation of that version. Avoid asking anyone to reproduce a failure that could damage a device or erase data. Keep sensitive details in the [private report](https://github.com/hongphong5115/rmx3370_misc/security/advisories/new).

## Publish a correction

If only the notes are wrong, correct them and check every link and digest again. For a changed package, document the affected version and publish a clearly identified replacement with a fresh checksum. Explain what users can verify, which firmware was tested and what remains unknown.

[Security policy](SECURITY.md) · [Release checklist](RELEASING.md)
