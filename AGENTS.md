# RMX3370 Toolkit

This is [hongphong5115/rmx3370_misc](https://github.com/hongphong5115/rmx3370_misc), also called Misc. The default branch is `main`. The [Kernel](https://github.com/hongphong5115/kernel_rmx3370) owns the Linux source and kernel release workflow.

## Start in the right checkout

- Open this repository root as the workspace. Antigravity can use `/rmx3370-github`. For GitHub work, read the [project skill](.agents/skills/rmx3370-github/SKILL.md) and [contribution guide](.github/CONTRIBUTING.md). The guides work without a personal agent profile.
- Verify the working tree, branch, commit and fetch and push destinations. Respect forks and local changes. An audit is read-only. A build request grants no permission to publish or write to a device.
- Discover the current SDK, JDK and Linux environment. A clone does not restore local tools, WSL distributions, signing keys or private firmware. If the module builders expect a different WSL distribution name, run them from within Linux.

## Work on the packages

- Follow the [module build guide](modules/README.md). For Core AIO and Noto Emoji, inspect the built ZIP paths, installer permissions and `module.prop`. Test archive integrity. Check the pinned font files and upstream notices. Keep module versions separate from the collection tag.
- For the Vector app, check the manifest, signing certificate, test DEX compilation and JVM results for `ConfigDataTest` and `PolicyTest` separately. [The CI test](.github/ci/test-app.sh) uses a disposable debug key. The builder can generate a key on a fresh machine. For updates, verify the intended signing identity against the previous release. Keep private keys out of Git, logs and chat.
- Review installer or XML changes as text. Identify the model, firmware assumptions, affected partitions and recovery implications. Treat [host scripts](scripts/README.md), downloaded tools and device operations as distinct tasks. Never execute a recovery plan to validate documentation.

## Before handing off

Use English for public changes. Keep Vietnamese in `README.vi.md` and `docs/vi/`. Preserve the [MIT license](LICENSE) and [third-party terms](THIRD-PARTY-NOTICES.md). Check the changed behavior and report any gaps.

For releases, match **Documentation**, **NoMount modules** and **Vector APK** to the exact candidate SHA. Follow the [release checklist](.github/RELEASING.md). The maintainer publishes the selected ZIPs, signed APK and checksum manifest. Never ship the CI debug APK.
