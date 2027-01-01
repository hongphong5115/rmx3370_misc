# Using the project with an AI assistant

**English** · [Vietnamese](vi/AI.md)

[AGENTS.md](../AGENTS.md) is the starting point. It explains the target, how to work on a change and which checks to verify. It is plain Markdown and can be read as text. You do not need an old conversation, account settings or a special command to use it.

## Give the assistant the right context

| What the assistant can access | How to start |
| --- | --- |
| A local or remote workspace | Open the folder containing `AGENTS.md`. Start a new session. If the client does not load project instructions automatically, ask it to open the file. |
| Selected files | Attach `AGENTS.md` and the relevant source files or diff. For release work include [the checklist](../.github/RELEASING.md). |
| A browser or mobile chat | Open [AGENTS.md](../AGENTS.md) on GitHub, choose **Raw** and copy the text. A link alone may be inaccessible. |
| Text input or an API only | Provide the guide as project context, followed by the task and relevant excerpts. Include the revision if known. Keep private data and credentials out of prompts. |
| A client with reusable skills | The optional [GitHub workflow guide](../.agents/skills/rmx3370-github/SKILL.md) covers reviews, builds and releases. The same file works as ordinary text. |

Open each RMX3370 project separately. Use the instructions from the revision you are working on. A client cannot inspect your checkout, run a build or publish anything just because it has read a file.

## Try a read-only request

```text
Read AGENTS.md or the attached instructions. Identify the project, branch
and commit you can verify. Name the three required release checks and
explain which actions need permission. If you cannot see the repository,
say what is missing. Do not edit files, run workflows, publish or use a device.
```

For RMX3370 Toolkit the checks are **Documentation**, **NoMount modules** and **Vector APK**. A debug build verifies the app build process. It still needs a separate signing review before distribution.

## Choose a workspace

A regular clone is suitable for review on Linux, Windows and macOS. Run this command in an unused parent directory from Bash, PowerShell or zsh.

```sh
git clone https://github.com/hongphong5115/rmx3370_misc.git
```

| Environment | Recommended setup |
| --- | --- |
| Linux | Use [module builds](../modules/README.md) for the ZIPs and app. The Android build needs a JDK, the SDK and the specified API JAR. |
| Windows | Read or edit in a normal checkout. Use Windows PowerShell for Windows-specific host tools. If a builder expects another WSL distribution name, run the builder inside Linux. |
| macOS | A regular checkout supports documentation and source review. For runner-equivalent ZIP and APK checks use a Linux environment or GitHub Actions. |
| Remote IDE, container or CI | Check the SDK, JDK and shell available in the workspace. Use disposable test signing only. Keep production credentials off runners. |

A fresh machine can produce a valid APK with a different signer. Verify the signing identity against the previous release before distributing an update. The [verification guide](VERIFY.md) explains why locally built artifacts can differ.

## Verify a change

Check [Contributing](../.github/CONTRIBUTING.md) for local tests. To inspect remote checks, open [Actions](https://github.com/hongphong5115/rmx3370_misc/actions). If Python 3.10+ and an authenticated GitHub CLI are available, you can also run this optional [read-only script](../.agents/skills/rmx3370-github/scripts/preflight.py) from the repository root.

```sh
python3 .agents/skills/rmx3370-github/scripts/preflight.py --repo toolkit
```

On Windows, use `py -3` or `python` if that is your installed launcher. The script checks upstream `main`. Add `--expect` followed by a full commit SHA to reject a different tip. Use `--repo both` without `--expect` to review both projects. For another branch, inspect the run for its exact commit.

A scan can finish with open findings. A successful build alone cannot confirm behavior on a phone. Keep shared instructions in `AGENTS.md`. A clone restores tracked files. It does not restore credentials, local tools, signing keys or chat history.
