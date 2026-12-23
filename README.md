# Zei3D

Android-first 3D creation suite. 

## Current bootstrap

- Kotlin + Jetpack Compose application shell.
- Dark/light theme toggle (custom theme system is planned).
- Separate C++ geometry library.
- JNI bridge is exercised when the workspace opens; it reports native cube buffer counts.
- GitHub Actions workflow builds a debug APK and uploads it as an artifact.
- Filament is intentionally added in the viewport milestone, together with a verified dependency version; it is not needed by the current placeholder viewport.

## Build

Requirements:
- JDK 17
- Android SDK / Build Tools
- Android NDK
- CMake 3.22.1
- Gradle 8.13

Open this folder in Android Studio or build with:

```bash
gradle assembleDebug
```

For phone-only development, push this folder to a GitHub repository, open **Actions**, run **Android debug APK**, then download the `Zei3D-debug-apk` artifact from the completed workflow run. The workflow installs Android SDK/NDK/CMake and runs the build in the cloud.

## Important status

This is a source bootstrap, not a finished APK. The first workspace viewport is currently a placeholder. Filament renderer integration, camera controls, mesh upload, project persistence, and proper editable mesh topology are still pending.

## Roadmap

1. App shell and native bootstrap (current).
2. Renderer-backed viewport (Filament integration).
3. Scene graph and primitives.
4. Editable mesh topology.
5. Modeling tools and undo/redo.
6. Native project save/load.
