# Contributing to RMX3370 Toolkit

Bug reports, documentation corrections and focused patches are welcome in English or Vietnamese. Please read the [code of conduct](CODE_OF_CONDUCT.md) and use [private reporting](SECURITY.md) for security issues.

## Choose a starting point

- [Modules](../modules/) for the ZIP builders and app tests.
- [Packaging](../scripts/) for Windows and WSL prerequisites.
- [Recovery references](../edl/) for the scope of the XML plans.

Search [existing issues](https://github.com/hongphong5115/rmx3370_misc/issues) first. For a larger change, describe the use case and affected device builds in a [feature request](https://github.com/hongphong5115/rmx3370_misc/issues/new?template=feature_request.yml) before investing in an implementation.

## Prepare a patch

Fork the project, branch from `main` and keep unrelated changes separate. Preserve upstream attribution and the [project license](../LICENSE) and third-party notices. Exclude private logs, proprietary blobs, signing keys and build products.

```sh
git diff --check
git diff --cached --check
```

For a ZIP change, rebuild the affected package and inspect its contents. For app changes, document whether tests were compiled or actually run. For XML and installer changes, list every affected partition and explain the assumptions. A documentation change requires no device writes.

## Send the pull request

Explain the behavior before and after, link the issue and list the checks you completed. Label anything untested, including hardware. For README or Pages edits, verify relative links, both languages and narrow screens. Update stale filenames and checksums together when documenting a release.

[Get support](SUPPORT.md) · [Return to the project](../README.md)
