# Releasing RMX3370 Toolkit

The tag identifies the collection. For example, Toolkit v1.0.0 contains Core AIO 2.0.1, Noto Emoji 2.057.2 and realme 1.3.0. See [v1.0.0](https://github.com/hongphong5115/rmx3370_misc/releases/tag/v1.0.0) for an example.

## Before creating a tag

[CI](https://github.com/hongphong5115/rmx3370_misc/actions/workflows/ci.yml) runs on pull requests to `main`, pushes to `main` and manual runs. Open the run for the **exact commit** you intend to tag. The [tag rule](https://github.com/hongphong5115/rmx3370_misc/rules/30991809) requires **Documentation**, **NoMount modules** and **Vector APK** for `v*` tags. On another branch, select **Run workflow** in CI and choose that branch before tagging.

CI builds both NoMount ZIPs and checks their contents. It also verifies a debug-signed APK, compiles the test DEX and runs `ConfigDataTest` and `PolicyTest` on the JVM. Keep release signing keys off the runner.

The documentation check validates local links, headings, GitHub configuration and the download names and SHA-256 entries in both languages. Keep the guides pointed at the current public release until the new downloads are available.

[CodeQL](https://github.com/hongphong5115/rmx3370_misc/actions/workflows/codeql.yml) scans Java, Python and GitHub Actions on the same events and once a week. Review the [security results](https://github.com/hongphong5115/rmx3370_misc/security/code-scanning) separately. [Dependabot](dependabot.yml) proposes weekly updates for actions and the Markdown parser. Review the Xposed API JAR, the JVM test dependency and the Noto font pins separately.

## Check the build

1. Decide which packages changed. Read each ZIP version from its `module.prop` and the APK version from the built manifest. Keep those versions separate from the collection tag and the required framework version.
2. Follow the [build guide](../modules/) for each package. Inspect the output filenames and package contents. Check the font revisions and upstream notices for Noto Emoji. Keep signing material and device backups private.
3. Record which tests ran and which only compiled. Check the required NoMount or Vector version, firmware region and Android version for each download.
4. Attach the intended ZIPs, APK and checksum manifest to the release. Avoid attaching local kernel images, partition dumps or EDL programmers.

## Write the notes

Use **RMX3370 Toolkit vX.Y.Z** as the title. Write the default notes in English. Put package names, download links, versions and requirements in one table. Mention any changes to ROM support, module dependencies or the app’s settings.

If there are merged pull requests, GitHub’s **Generate release notes** button uses [release.yml](release.yml) to group them. Put compatibility changes first. Summarize the effect on users, link the relevant pull requests and credit actual contributors. Add a comparison link only if an earlier tag exists.

## Verify the published files

- Download the files and `SHA256SUMS.txt` from the release. [Check each file](../docs/VERIFY.md) against the matching line and the digest shown by GitHub.
- Check the filenames, versions and hashes in the notes, README and verification guide. Check both languages. Use a versioned URL for every link that names a specific package.
- Check the download links while signed out. Verify the source tag and confirm which release GitHub marks as latest.
- If a digest differs, stop recommending the affected download and follow the [incident guide](INCIDENT_RESPONSE.md).

[Contributing](CONTRIBUTING.md) · [Published releases](https://github.com/hongphong5115/rmx3370_misc/releases)
