# Contributing to RMX3370 Toolkit

Bug reports, documentation corrections and focused patches are welcome. Please read the [code of conduct](CODE_OF_CONDUCT.md) and use [private reporting](SECURITY.md) for security issues.

## Where to start

- [Modules](../modules/) for the ZIP builders and app tests.
- [Packaging](../scripts/) for Windows and WSL prerequisites.
- [Recovery references](../edl/) for the scope of the XML plans.

Search [existing issues](https://github.com/hongphong5115/rmx3370_misc/issues) first. For a larger change, describe the use case and affected device builds in a [feature request](https://github.com/hongphong5115/rmx3370_misc/issues/new?template=feature_request.yml) before you start coding.

For compiler or packaging errors, [report a build failure](https://github.com/hongphong5115/rmx3370_misc/issues/new?template=build_report.yml) with the source revision and the first error. [Discussions](https://github.com/hongphong5115/rmx3370_misc/discussions/categories/q-a) is the place for setup questions.

## Open a fresh clone in Antigravity

Clone the repository into a new directory. On Windows, PowerShell works for a source review. For module builds, see the [Linux and WSL requirements](../modules/README.md).

```sh
git clone https://github.com/hongphong5115/rmx3370_misc.git
```

Open `rmx3370_misc` itself as the project. Antigravity reads [AGENTS.md](../AGENTS.md) and discovers the [repository skill](../.agents/skills/rmx3370-github/SKILL.md) in the clone. Try the following read-only request in a new conversation.

```text
/rmx3370-github Identify the repository and commit. Check the module and APK jobs without changing files, starting workflows or publishing anything.
```

If the command is missing, ask the agent to read the two files linked above. The optional status script needs Python 3.10+ and an authenticated GitHub CLI. You can also use the Actions links below. Install the build tools separately and keep signing credentials outside the checkout.

## Prepare a patch

Fork the project, branch from `main` and keep unrelated changes separate. Preserve upstream attribution and the [project license](../LICENSE) and third-party notices. Keep private logs, proprietary files, signing keys and build outputs out of the patch.

```sh
git diff --check
git diff --cached --check
```

For a ZIP change, rebuild the affected package and inspect its contents. For app changes, say which tests you compiled and which you ran. For XML and installer changes, list every affected partition and explain the assumptions. A documentation change requires no device writes.

[CI](https://github.com/hongphong5115/rmx3370_misc/actions/workflows/ci.yml) checks **Documentation**, **NoMount modules** and **Vector APK** on pull requests. [CodeQL](https://github.com/hongphong5115/rmx3370_misc/actions/workflows/codeql.yml) reports security findings separately. To check the project guides locally, use Python 3.10 or later in a virtual environment. Stage any new files first so Git can resolve links to them.

```sh
python -m pip install --only-binary=:all: --require-hashes -r .github/ci/requirements.txt
python .github/ci/check_docs.py
```

## Send the pull request

Explain the behavior before and after, link the issue and list the checks you completed. Mention anything you could not test, including device behavior. For documentation changes, check links and keep translations in sync. Update stale filenames and checksums together when documenting a release.

[Release checklist](RELEASING.md) · [Get support](SUPPORT.md) · [Return to the project](../README.md)
