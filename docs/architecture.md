# Architecture and implementation boundaries

## Host and target

- Host: Android ARM64.
- Initial device focus: MediaTek SoCs with Mali GPUs, including Mali-G57-class devices.
- Game target: user-selected folder containing `NSUNSR.exe`.

## Runtime responsibilities

### Android shell (planned)
Owns storage access through Android's supported document/file APIs, user-facing import flow, lifecycle, and JNI calls. It must not assume unrestricted filesystem access.

### Native coordinator (current foundation)
Validates the selected game directory and reports whether the expected executable exists. It does not execute Windows binaries.

### CPU translation (planned)
A separately versioned x86-64-to-ARM64 translation component. Integration must preserve upstream license notices, record the exact upstream revision, and include device-specific validation.

### Windows compatibility (planned)
A separately versioned Windows API compatibility environment. The game prefix must be isolated from Android system files.

### Graphics (planned)
Query Vulkan and OpenGL capabilities at runtime. Select only backends supported by the actual driver. Do not treat Turnip as a Mali driver; do not assume Vulkan feature support from the GPU name alone.

### Input and audio (planned)
Map Android touch/gamepad events to a documented virtual input interface. Audio output is routed through Android-supported native audio APIs.

## First milestone acceptance criteria

- CMake configures on a clean Linux runner.
- Native core compiles with warnings treated as errors.
- Tests cover missing folder, missing executable, and executable discovery.
- CI runs on pushes, pull requests, and manual dispatch.

## Non-goals for this milestone

- No claim of game compatibility or playable performance.
- No bundled game assets, copyrighted game data, or proprietary drivers.
- No fabricated Box64/Wine APIs or placeholder runtime binaries.
