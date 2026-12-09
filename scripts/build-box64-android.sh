#!/usr/bin/env bash
set -euo pipefail

: "${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME to an installed Android NDK}"
: "${BOX64_SOURCE_DIR:?Set BOX64_SOURCE_DIR to the pinned Box64 source checkout}"
: "${BOX64_BUILD_DIR:=build-box64-android}"
: "${ANDROID_API:=28}"

TOOLCHAIN="${ANDROID_NDK_HOME}/build/cmake/android.toolchain.cmake"
if [[ ! -f "${TOOLCHAIN}" ]]; then
  echo "Android NDK CMake toolchain not found: ${TOOLCHAIN}" >&2
  exit 2
fi

# Build for native Android/Bionic, not Termux. Upstream's TERMUX path adds
# libandroid-sysv-semaphore, which is not shipped by the Android NDK.
# Android's Bionic libc already provides the pthread APIs used by this build.
cmake -S "${BOX64_SOURCE_DIR}" -B "${BOX64_BUILD_DIR}" \
  -DCMAKE_TOOLCHAIN_FILE="${TOOLCHAIN}" \
  -DANDROID_ABI=arm64-v8a \
  -DANDROID_PLATFORM="android-${ANDROID_API}" \
  -DANDROID=ON \
  -DTERMUX=OFF \
  -DARM64=ON \
  -DARM_DYNAREC=ON \
  -DBOX32=OFF \
  -DBOX32_BINFMT=OFF \
  -DNO_CONF_INSTALL=ON \
  -DNO_LIB_INSTALL=ON \
  -DCMAKE_BUILD_TYPE=Release \
  -DCMAKE_C_FLAGS="-DANDROID=1" \
  -DCMAKE_CXX_FLAGS="-DANDROID=1"

cmake --build "${BOX64_BUILD_DIR}" --parallel "${BUILD_JOBS:-2}"

BOX64_BIN="${BOX64_BUILD_DIR}/box64"
if [[ ! -x "${BOX64_BIN}" ]]; then
  echo "Expected Box64 executable was not produced at ${BOX64_BIN}" >&2
  find "${BOX64_BUILD_DIR}" -maxdepth 4 -type f -name 'box64*' -print
  exit 3
fi
file "${BOX64_BIN}"
readelf -h "${BOX64_BIN}" | grep -E 'Class:|Machine:|Type:'
