# Building the kernel ZIP from Windows and WSL

These scripts belong to the kernel packaging workflow. For the two NoMount ZIPs or the Vector APK, follow [module builds](../modules/).

## 1. Windows tools

Start at the toolkit repository root. Review [setup_tools.ps1](setup_tools.ps1) before running it. It downloads Android platform tools, payload-dumper-go, AnyKernel3, mkbootimg and KPM inputs into `tools/`. Several upstream references track moving branches or releases.

```powershell
.\scripts\setup_tools.ps1
```

## 2. Linux toolchain

Open Ubuntu 22.04 in WSL2 at the same checkout. [setup_wsl_toolchain.sh](setup_wsl_toolchain.sh) uses `sudo apt-get`, installs ZyC Clang 10.0.1 and clones the kernel if missing. An existing kernel checkout is reused. Record its revision before packaging.

```sh
bash scripts/setup_wsl_toolchain.sh
git -C "$HOME/realmeNeo2/kernel" rev-parse HEAD
```

## 3. Assemble the package

```sh
bash scripts/build_and_pack.sh
```

[build_and_pack.sh](build_and_pack.sh) builds `Image`, keeps an intermediate copy in `out/raw/` and replaces the output at `out/kernel_rmx3370-rui4-4.19.157.zip` by default. Use `BASE_DIR` consistently if you override the Linux workspace. Check `OUT_ZIP` before rerunning.

The [release workflow](https://github.com/hongphong5115/kernel_rmx3370/blob/main/.github/workflows/build.yml) pins inputs separately. Locally built archives can differ from release downloads. Review [what the installer writes](../anykernel/) before taking any device action.

[Toolkit overview](../README.md) · [Support](../.github/SUPPORT.md)
