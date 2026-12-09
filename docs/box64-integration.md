# Box64 integration milestone

## Pinned upstream

- Project: [ptitSeb/box64](https://github.com/ptitSeb/box64)
- Revision: `9574ae656598c72a8d8622bf4014f497d96e22f7`
- Target: Android `arm64-v8a`, API 26+
- Build mode: ARM64 DynaRec enabled; Box32 disabled for this Android target.

The pin is recorded in `runtime/box64.lock`. Update it deliberately, review upstream changes and license notices, then run the dedicated `Box64 Android ARM64 Build` workflow.

## What this milestone does

It checks out the exact upstream source revision, cross-compiles the Box64 executable with the Android NDK, and publishes the executable with its upstream license and a SHA-256 checksum as a CI artifact. This is a reproducible CPU-translation build milestone, not yet an app-integrated runtime.

## Important integration boundary

A Box64 executable built for Android is not, by itself, enough to run a Windows game. The app still needs a supported Linux userspace/root filesystem, Wine, guest libraries, process and signal handling, and a graphics/audio/input path. Android Storage Access Framework `content://` URIs are not ordinary POSIX paths; the current folder picker only validates a top-level `NSUNSR.exe` and does not make the selected tree directly executable by Box64.

The executable artifact is deliberately kept separate from the APK until the app's native execution and filesystem strategy is validated. Do not claim game launch support from this build alone.

## Mali graphics note

Box64 is the x86-64 CPU translation component. It does not supply a GPU driver. Graphics backend selection must be implemented independently and must inspect the device's actual Vulkan/OpenGL capabilities rather than assuming Adreno/Turnip.
