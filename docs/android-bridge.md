# Android shell and native bridge

The first Android milestone provides a small Kotlin activity, a Storage Access Framework folder picker, and a JNI bridge into a native ARM64 library.

## Current behavior

- Android requests read access to the user-selected game directory through SAF.
- The app checks for `NSUNSR.exe` directly inside the selected directory.
- JNI reports the selection result from native code.
- The APK is restricted to `arm64-v8a`.

## Deliberate limitation

The selected folder is represented by a SAF content URI. It is not converted into a guessed filesystem path and is not copied into private storage. This keeps large game folders in place and respects Android scoped storage.

The current bridge validates selection only. It does not launch the executable. Box64, Wine, graphics translation, audio, and input runtime integration remain separate milestones.

## Build

Open the repository in Android Studio or run:

```sh
gradle :app:assembleDebug
```

The GitHub Actions workflow builds and uploads a debug APK artifact.
