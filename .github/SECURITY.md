# Security policy

**[Report a vulnerability privately](https://github.com/hongphong5115/rmx3370_misc/security/advisories/new)** · [GitHub Security](https://github.com/hongphong5115/rmx3370_misc/security)

If a bug could expose data, grant unintended access or damage a device, use the private form above. Keep sensitive details out of public issues.

## What to report here

This repository covers the companion modules, app, packaging scripts, recovery utility and release files. Send kernel source and kernel release issues to the [kernel security page](https://github.com/hongphong5115/kernel_rmx3370/security).

Start with the [latest published release](https://github.com/hongphong5115/rmx3370_misc/releases/latest) or a specific commit on `main`. For an older version, give its exact tag and say whether newer builds are affected if already known. No long-term maintenance or response deadline is guaranteed.

## What to include

1. Identify the affected file, version or commit and the scope of the impact.
2. Give the model, firmware region and build if relevant. For a downloaded file, include its name and SHA-256.
3. Describe the expected behavior, the observed result and safe steps to confirm the issue. Stop before any step that risks data loss.
4. Remove serial numbers, IMEIs, tokens, account details, credentials, signing material and unrelated log lines.

If the form is unavailable, sign in and check the [Security tab](https://github.com/hongphong5115/rmx3370_misc/security). You can ask the maintainer for a private contact in a public issue without disclosing any technical details. For an ordinary bug, use the [bug report](https://github.com/hongphong5115/rmx3370_misc/issues/new?template=bug_report.yml).

## Device and download checks

Module ZIPs, the Vector APK and recovery tools have different privileges. Review the [installer](../anykernel/) and [partition plans](../edl/) before evaluating a device change. Do not rewrite sensor data or run an EDL plan just to collect a diagnostic log.

[Verify the download](https://github.com/hongphong5115/rmx3370_misc/blob/main/docs/VERIFY.md) before installation. A matching checksum confirms that the file matches the published bytes. Check device compatibility separately. If the checksum differs, do not install the file.
