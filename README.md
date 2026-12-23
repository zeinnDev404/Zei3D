
# Zei3D

Android-first 3D creation suite. The project is independent from Nexora.

## Product target

Zei3D targets complete Blender feature parity on Android. The scope includes all Blender workspaces, editors, object types, modeling and sculpting tools, modifiers, Geometry Nodes, UV, materials/shaders, animation/rigging, physics/simulation, rendering, compositing, video editing, motion tracking, Python API, extensions, import/export, and native project workflows. The interface and input model will be adapted for touch without intentionally removing Blender functionality.

A feature is not implemented merely because a control is visible. It must execute the real operation and pass functional tests on supported Android hardware. The 100% target is a project requirement, not a claim that the current build already provides it.

## Blender Core integration direction

The integration investigation uses the Android ARM64/Vulkan work in [Wanderson-Magalhaes/blender_for_android](https://github.com/Wanderson-Magalhaes/blender_for_android) as a donor/reference implementation, pinned for the initial audit at commit 741f7f79bb3853b348abecc1dde0b0ab15ce0f94 (Blender 5.3.1 Android line). This is an unofficial study fork, not an official Blender release, and its maintainer describes it as not actively maintained. It has only been validated on a Galaxy S24 Ultra; Zei3D must independently validate other devices.

See docs/BLENDER_CORE_INTEGRATION.md for the staged integration plan, build requirements, known risks, licensing obligations, and acceptance gates.

## Current bootstrap

- Kotlin + Jetpack Compose application shell.
- Dark/light theme toggle and Blender SVG icon pipeline.
- Separate C++ geometry library and minimal JNI bridge (currently cube geometry only).
- GitHub Actions builds a debug APK and uploads it as an artifact.
- Blender Core is not linked into the current Zei3D APK yet.

## Build

Requirements: JDK 17, Android SDK/Build Tools, Android NDK, CMake 3.22.1 for the current Zei3D shell, and Gradle 8.13.

    gradle :app:assembleDebug

For phone-only development, push this folder to GitHub, open Actions, run Android debug APK, then download the APK artifact from the completed workflow run.

## Integration milestones

1. Audit and pin a compatible Blender Android source baseline; document licensing and toolchain requirements.
2. Bring the Blender ARM64/Vulkan source and dependency build into a reproducible CI/build pipeline.
3. Integrate the native Blender runtime with the Zei3D Android application lifecycle and viewport surface.
4. Bridge Blender scene data, operators, .blend projects, and undo/redo to the Zei3D mobile UI.
5. Port the complete editor/workspace surface and touch interaction model.
6. Validate every Blender subsystem against automated tests and on-device regression suites.

Do not claim a milestone complete until its code, build, and required runtime tests pass.
