# NSR Runtime

A single-game Android runtime research project targeting **Naruto Shippuden: Ultimate Ninja Storm Revolution** (`NSUNSR.exe`) on ARM64 Android devices, with an initial focus on MediaTek and Mali GPUs.

## Project status

**Stage: Android foundation + hardware probing.** The debug APK and native-core CI build successfully. The Box64 Android cross-build is still being validated; no Box64 artifact has been accepted yet. Wine 11 and game execution are not integrated, so this is not a playable APK.

## Goals

- Dedicated launcher and runtime lifecycle for one supported game.
- ARM64 Android host with an isolated game prefix and filesystem layout.
- A documented x86-64 execution and Windows compatibility path.
- Graphics capability detection that does not assume Adreno/Turnip.
- Touchscreen and gamepad input mapping.
- Reproducible Android builds and automated native-core checks.

## Planned runtime layers

1. Android application shell and permission-safe game-folder import.
2. Native runtime coordinator and process lifecycle.
3. x86-64 translation layer (planned Box64 integration; upstream licensing and build provenance must be preserved).
4. Windows compatibility layer (planned Wine integration; no proprietary game files bundled).
5. Graphics backend selection based on device capabilities (Vulkan first where supported, with a documented fallback strategy).
6. Input, audio, logging, and diagnostics.

## Important technical boundary

This project is **not** a native ARM64 port of the Windows game. An x86-64 Windows executable requires both CPU instruction translation and a Windows compatibility layer. GPU support also depends on the device's actual Vulkan/OpenGL driver capabilities; Mali devices must not be forced onto Adreno-only Turnip paths.

## Build

The native core is developed with CMake and a C++17 toolchain. Android packaging and third-party runtime integration will be added as separate, verifiable milestones.

## Legal and asset policy

This repository contains only original project code and integration metadata. Users must provide their own legally obtained game files. Third-party components retain their original licenses and notices.

## Milestones

- [x] Establish project scope and architecture.
- [ ] Add a buildable native runtime coordinator.
- [ ] Add Android application shell and JNI bridge.
- [x] Add Vulkan GPU capability reporting (device name, vendor family, API version; runtime validation on target hardware still required).
- [ ] Integrate and validate CPU translation and Windows compatibility components.
- [ ] Implement game-folder validation for `NSUNSR.exe`.
- [x] Produce a reproducible debug APK artifact in GitHub Actions.\n- [ ] Install and test the debug APK on target hardware.
