
# Zei3D

Android-first 3D creation suite. The project is independent from Nexora.

## Product target

Zei3D targets complete Blender feature parity on Android. The scope includes all Blender workspaces, editors, object types, modeling and sculpting tools, modifiers, Geometry Nodes, UV, materials/shaders, animation/rigging, physics/simulation, rendering, compositing, video editing, motion tracking, Python API, extensions, import/export, and native project workflows. The interface and input model will be adapted for touch without intentionally removing Blender functionality.

A feature is not implemented merely because a control is visible. It must execute the real operation and pass functional tests on supported Android hardware. The 100% target is a project requirement, not a claim that the current build already provides it.

## Blender source integration

The Android ARM64/Vulkan Blender source is now pinned as a Git submodule at `third_party/blender`:

- Repository: https://github.com/Wanderson-Magalhaes/blender_for_android
- Pinned commit: `741f7f79bb3853b348abecc1dde0b0ab15ce0f94` (Blender 5.3.1 Android line)
- License: GPL-3.0-or-later; preserve Blender and third-party notices/source obligations.

Initialize it with:

    git submodule update --init --recursive third_party/blender

This is a source pin, **not** a compiled runtime integration. The donor describes itself as an unofficial study fork that is not actively maintained and has only been validated on a Galaxy S24 Ultra. Zei3D must independently build and test it on the target device before relying on it.

See docs/BLENDER_CORE_INTEGRATION.md for architecture, build requirements, risks, and acceptance gates.

## Current bootstrap

- Kotlin + Jetpack Compose application shell.
- Dark/light theme toggle and Blender SVG icon pipeline.
- Separate C++ geometry library and minimal JNI bridge (currently cube geometry only).
- GitHub Actions builds a debug APK and uploads it as an artifact.
- Blender source is pinned as a submodule, but Blender Core is not yet compiled or linked into the Zei3D APK.

## Build

Requirements: JDK 17, Android SDK/Build Tools, Android NDK, CMake 3.22.1 for the current Zei3D shell, and Gradle 8.13.

    gradle :app:assembleDebug

For phone-only development, push this folder to GitHub, open Actions, run Android debug APK, then download the APK artifact from the completed workflow run.

## Integration milestones

1. Pin and audit the Android ARM64/Vulkan Blender source and its dependencies.
2. Build the Blender runtime and dependencies reproducibly for ARM64.
3. Integrate the native Blender runtime with the Zei3D Android lifecycle and viewport surface.
4. Bridge Blender scene data, operators, .blend projects, and undo/redo to the Zei3D mobile UI.
5. Port the complete editor/workspace surface and touch interaction model.
6. Validate every Blender subsystem against automated tests and on-device regression suites.

Do not claim a milestone complete until its code, build, and required runtime tests pass.
