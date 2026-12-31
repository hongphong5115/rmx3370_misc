#!/usr/bin/env bash
# Build RMX3370 4.19.157 kernel, patch kpimg v0xe00 (if enabled), and package Image-only AnyKernel3 zip.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
WIN_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
BASE_DIR="${BASE_DIR:-$HOME/realmeNeo2}"
KERNEL_DIR="${KERNEL_DIR:-$BASE_DIR/kernel}"
TOOLCHAIN_DIR="${TOOLCHAIN_DIR:-$BASE_DIR/toolchain/clang-10}"
ENABLE_KPM="${ENABLE_KPM:-1}"
OUT_ZIP="${OUT_ZIP:-$WIN_ROOT/out/kernel_rmx3370-rui4-4.19.157.zip}"
KPTOOLS="$WIN_ROOT/tools/kpm/kptools-linux"
KPIMG="$WIN_ROOT/tools/kpm/kpimg"

if [ "$ENABLE_KPM" = "1" ]; then
  [ -f "$KPTOOLS" ] || { echo "ERROR: Missing $KPTOOLS (run scripts/setup_tools.ps1)" >&2; exit 1; }
  [ -f "$KPIMG" ] || { echo "ERROR: Missing $KPIMG (run scripts/setup_tools.ps1)" >&2; exit 1; }
fi
[ -d "$WIN_ROOT/tools/AnyKernel3" ] || { echo "ERROR: Missing $WIN_ROOT/tools/AnyKernel3 (run scripts/setup_tools.ps1)" >&2; exit 1; }

WORK_DIR="$(mktemp -d "${TMPDIR:-/tmp}/rmx3370_build.XXXXXX")"
cleanup() { rm -rf "$WORK_DIR"; }
trap cleanup EXIT
KPM_DIR="$WORK_DIR/kpm_build"
AK3_DIR="$WORK_DIR/ak3_pkg"

export PATH="$TOOLCHAIN_DIR/bin:$PATH"
cd "$KERNEL_DIR"

echo "[1/4] Configuring vendor/kona-perf_defconfig & installing UAPI headers (for KSU_PREINIT)..."
make O=out ARCH=arm64 CC=clang LD=ld.lld \
  AR=llvm-ar NM=llvm-nm OBJCOPY=llvm-objcopy OBJDUMP=llvm-objdump STRIP=llvm-strip \
  CROSS_COMPILE=aarch64-linux-gnu- CROSS_COMPILE_ARM32=arm-linux-gnueabi- \
  vendor/kona-perf_defconfig < /dev/null
make O=out ARCH=arm64 CC=clang LD=ld.lld \
  AR=llvm-ar NM=llvm-nm OBJCOPY=llvm-objcopy OBJDUMP=llvm-objdump STRIP=llvm-strip \
  CROSS_COMPILE=aarch64-linux-gnu- CROSS_COMPILE_ARM32=arm-linux-gnueabi- \
  olddefconfig < /dev/null
rm -f out/usr/include/linux/unistd.h out/usr/include/linux/.install
if ! make O=out ARCH=arm64 CC=clang LD=ld.lld headers_install < /dev/null; then
  echo "ERROR: headers_install failed" >&2
  exit 1
fi
test -f out/usr/include/linux/unistd.h

echo "[2/4] Building kernel Image..."
export KBUILD_BUILD_VERSION="${KBUILD_BUILD_VERSION:-1}"
export KBUILD_BUILD_TIMESTAMP="${KBUILD_BUILD_TIMESTAMP:-Mon Oct 14 18:50:16 CST 2024}"
export KBUILD_BUILD_USER="${KBUILD_BUILD_USER:-root}"
export KBUILD_BUILD_HOST="${KBUILD_BUILD_HOST:-dg02-pool06-kvm9}"
export KBUILD_BUILD_COMPILER="${KBUILD_BUILD_COMPILER:-clang version 10.0.7 for Android NDK, GNU ld (binutils-2.27-bd24d23f) 2.27.0.20170315}"
make -j"$(nproc)" O=out ARCH=arm64 CC=clang LD=ld.lld \
  AR=llvm-ar NM=llvm-nm OBJCOPY=llvm-objcopy OBJDUMP=llvm-objdump STRIP=llvm-strip \
  CROSS_COMPILE=aarch64-linux-gnu- CROSS_COMPILE_ARM32=arm-linux-gnueabi- \
  Image

IMAGE_PATH="$KERNEL_DIR/out/arch/arm64/boot/Image"
mkdir -p "$KPM_DIR" "$WIN_ROOT/out/raw"
cp "$IMAGE_PATH" "$KPM_DIR/Image"

if [ "$ENABLE_KPM" = "1" ]; then
  echo "[3/4] Patching Image with SukiSU kpimg v0xe00..."
  cp "$KPTOOLS" "$KPM_DIR/kptools-linux"
  chmod +x "$KPM_DIR/kptools-linux"
  "$KPM_DIR/kptools-linux" -p -i "$KPM_DIR/Image" -k "$KPIMG" -o "$KPM_DIR/oImage"
  "$KPM_DIR/kptools-linux" -l -i "$KPM_DIR/oImage" | grep -q "patched=true"
  "$KPM_DIR/kptools-linux" -l -i "$KPM_DIR/oImage" | grep -q "version=0xe00"
  cp "$KPM_DIR/oImage" "$WIN_ROOT/out/raw/Image-sukisu-all-ext-kpm"
  PACK_IMAGE="$KPM_DIR/oImage"
else
  echo "[3/4] Skipping kpimg patch (ENABLE_KPM=$ENABLE_KPM)..."
  cp "$KPM_DIR/Image" "$WIN_ROOT/out/raw/Image-raw"
  PACK_IMAGE="$KPM_DIR/Image"
fi

echo "[4/4] Packaging Image-only AnyKernel3 zip -> $OUT_ZIP"
cp -r "$WIN_ROOT/tools/AnyKernel3" "$AK3_DIR"
cp "$WIN_ROOT/anykernel/anykernel.sh" "$AK3_DIR/anykernel.sh"
cp "$PACK_IMAGE" "$AK3_DIR/Image"
mkdir -p "$(dirname "$OUT_ZIP")"
rm -f "$OUT_ZIP"
(cd "$AK3_DIR" && zip -r9 "$OUT_ZIP" Image anykernel.sh META-INF tools modules patch ramdisk -x "*.git*" >/dev/null)

ls -lh "$OUT_ZIP"
