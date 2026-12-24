# Zei3D

Android-first 3D creation suite.

## Product target

Zei3D targets complete Blender feature parity on Android. The scope includes all Blender workspaces, editors, object types, modeling and sculpting tools, modifiers, Geometry Nodes, UV, materials/shaders, animation/rigging, physics/simulation, rendering, compositing, video editing, motion tracking, Python API, extensions, import/export, and native project workflows. The interface and input model will be adapted for touch without intentionally removing Blender functionality.

A feature is not implemented merely because a control or icon is visible. It must invoke the real Blender operation and pass functional tests on supported Android hardware. The 100% target is a project requirement, not a claim that the current build already provides it.

## Blender source and Android runtime

The Android ARM64/Vulkan Blender source is pinned as a Git submodule at `third_party/blender`:

- Repository: https://github.com/simfeo/blender
- Release: `v5.3.0-android.20261130` (Wide Support ARM64)
- Pinned source commit: `ee5957e36dc9330f84fa0b8569748f98b05233d9`
- Verified donor APK SHA-256: `0ab0d8455f05c927a8cdeed0426171a2222a9ae98d01768f62287507f2748e1b`
- License: GPL-3.0-or-later; preserve Blender and third-party notices/source obligations.

Initialize it with:

    git submodule update --init --recursive third_party/blender

The Android workflow stages the donor's published Full Standard ARM64 APK runtime after checking its SHA-256, then packages the original native libraries and Blender runtime assets into the Zei3D APK. This is binary runtime packaging; it is not a reproducible native rebuild of Blender from source.

The donor runtime uses Android NativeActivity with its own Vulkan/GHOST event and rendering lifecycle. Zei3D currently launches that activity separately from its Kotlin/Compose workspace. It is **not yet embedded in the Compose editor**, and the Compose editor's cube-only native library is not Blender.

The donor release was validated upstream on a Galaxy S24 Ultra. Startup, Vulkan viewport rendering, touch behavior, file operations, and compatibility on the Zei3D target phone still require direct device testing. Do not assume that successful APK packaging proves the engine or viewport works on a particular device.

See [docs/BLENDER_CORE_INTEGRATION.md](docs/BLENDER_CORE_INTEGRATION.md) for architecture, build requirements, risks, and acceptance gates.

## Current implementation status

Implemented in the current integration branch:

- Kotlin + Jetpack Compose Zei3D application shell and project UI.
- Separate C++ geometry library and minimal JNI bridge (currently cube geometry only).
- Blender 5.3.0 Wide Support ARM64 runtime staging and Gradle packaging path in GitHub Actions.
- Donor Blender NativeActivity registration and a guarded launcher entry in the Zei3D home screen (Android API 31+ when runtime files are staged).
- A `.blend` document picker that forwards the selected document URI to the donor activity's native open-file path.
- Original Blender SVG icon asset sync and static mapping validation pipeline.

Not yet proven or implemented:

- Blender startup and Vulkan viewport rendering on the target phone.
- One-finger orbit, two-finger pan/zoom, touch gizmos, keyboard, resize, pause/resume, and low-memory lifecycle behavior in Zei3D.
- An embedded Blender viewport inside the Compose workspace.
- A JNI bridge for Blender scene data, operators, undo/redo, and native save/recovery.
- Verified `.blend` open-edit-save-close-reopen round trips.
- Complete Blender feature parity and operation-level regression tests.

Icon asset validation is not proof that every icon renders correctly in the installed app or that its corresponding operation works. Likewise, a large APK or the presence of `libblender.so` is not runtime or integration proof.

## Build

Requirements: JDK 17, Android SDK/Build Tools, Android NDK 28.2.13676358, CMake 3.22.1 for the Zei3D shell, and Gradle 8.13.

    gradle :app:assembleDebug

The Android GitHub Actions workflow stages the verified donor runtime before building. A local build must provide the staged files under `third_party/blender_build_android/android_apk_stage_full` if the Blender runtime is expected to be included.

For phone-only development, push this folder to GitHub, open Actions, and download the APK artifact from a completed workflow run. A queued or running workflow is not a successful build.

## Integration milestones

1. Pin and audit the Android ARM64/Vulkan Blender source and its dependencies.
2. Stage or reproducibly build the Blender runtime for ARM64.
3. Prove Blender startup, Python initialization, Vulkan viewport rendering, input, and file operations on Android devices.
4. Integrate the native Blender lifecycle, surface, and input with the Zei3D app shell.
5. Bridge Blender scene data, operators, `.blend` projects, and undo/redo to the Zei3D mobile UI.
6. Port the complete editor/workspace surface and touch interaction model.
7. Validate every Blender subsystem against automated tests and on-device regression suites.

Do not claim a milestone complete until its code, build, and required runtime tests pass. Keep integration work on `feature/blender-core-integration`; do not modify `main` without explicit permission.
