# Blender UI and Function Integration — Zei3D

## Product target

Zei3D's target is the complete original Blender 5.3.0 editor and feature set on Android. Reuse Blender's own UI, workspaces, operators, editors, data model, viewport, assets and libraries. Do not replace them with Compose lookalikes or UI-only placeholders. Touch adaptation may improve interaction but must not intentionally remove Blender functionality.

A feature is complete only when the real Blender operation executes and its result is verified, including project save/reopen where applicable.

## Verified donor

- Repository: https://github.com/simfeo/blender
- Release: `v5.3.0-android.20261130`
- Profile: Wide Support, ARM64
- Pinned source commit: `ee5957e36dc9330f84fa0b8569748f98b05233d9`
- Donor APK: `blender-5.3.0-android.apk`
- SHA-256: `0ab0d8455f05c927a8cdeed0426171a2222a9ae98d01768f62287507f2748e1b`
- Source submodule: `third_party/blender`
- License: GPL-3.0-or-later; retain Blender and third-party notices and satisfy corresponding-source obligations.

The donor is the Wide Support build the project owner confirmed runs smoothly on the Infinix X6871. Do not silently replace it with the unrelated Wanderson-Magalhaes 5.3.1 build.

## Current architecture

The Zei3D launcher is a Kotlin/Compose Android Activity. The original Blender editor is a separate Android NativeActivity. Blender owns its GHOST/Vulkan event loop and native window; it cannot safely be inserted into Compose using a normal AndroidView.

The successful GitHub Actions build #369 (commit `cd3273c2f3eb220f02a74f97beba2dd77eba2828`) stages and packages:
- 40 ARM64 native shared libraries from the verified donor APK.
- 3,952 files from the donor's `assets/extract/` runtime.
- A revision marker identifying the Wide Support donor.

The Zei3D home screen's **New Project** and **Open Blender Engine** actions launch the registered original `org.blender.blender.BlenderActivity`. The `.blend` picker forwards a selected document URI to Blender's native open-file path. This gives the user access to the donor's original Blender editor UI and native operations; it is a separate NativeActivity workspace, not an embedded Compose viewport.

The Compose cube editor and its minimal JNI geometry library are not Blender and do not share Blender's scene database. The presence of Blender libraries in the APK, a successful Gradle build, or a launcher button is not proof of device runtime compatibility or full Zei3D integration.

## Original Blender UI and feature scope

The donor editor is the source of truth for the editor surface. Preserve and validate all available original Blender UI, including:
- All workspaces: Layout, Modeling, Sculpting, UV Editing, Texture Paint, Shading, Animation, Rendering, Compositing, Geometry Nodes and Scripting.
- Editors and regions: 3D Viewport, Outliner, Properties, Timeline, Dope Sheet, Graph Editor, NLA, UV/Image Editor, Image Editor, Shader Editor, Geometry Node Editor, Compositor, Video Sequencer, Movie Clip Editor, Text Editor, Python Console and file browser.
- Headers, menus, dropdowns, popovers, context menus, pie menus, toolbars, panels, status bar, tooltips, keymaps, preferences, themes and workspace/layout customization.
- Original viewport, selection, transforms, gizmos, overlays, navigation and display/render modes.
- Real operators and systems for modeling, sculpting, painting, UV, curves, text, Grease Pencil, modifiers, nodes, materials, lighting, cameras, animation, rigging, constraints, physics, simulations, rendering, compositing, video editing, tracking, scripting, extensions, assets, import/export and project management.

This is a scope checklist, not a claim that every listed operation has been tested on the target device. Features compiled into the donor must still be checked for registration, runtime assets, hardware support and working operation.

## Integration work still required

1. **On-device runtime validation**
   - Launch from Zei3D home without returning to the launcher or crashing.
   - Confirm the complete Blender editor and viewport render on the target GPU.
   - Exercise touch, gestures, selection, gizmos, menus, keyboard/IME, orientation, pause/resume and low-memory behavior.
   - Confirm all workspaces and major editor types open and remain usable.

2. **Native lifecycle and project workflow**
   - Verify opening a `.blend` URI from different document providers.
   - Verify save, Save As, autosave/recovery, close, reopen and round-trip integrity.
   - Ensure Android storage permissions and URI grants are handled without losing access.

3. **Zei3D/Blender bridge**
   - Design a versioned native bridge that runs Blender operations on Blender's owning thread with valid context.
   - Expose safe scene/data snapshots and narrowly scoped operator, undo/redo and file operations.
   - Do not call Blender internals directly from the Compose UI thread.
   - A true single-workspace embedded design requires changing native host/surface ownership; launching a NativeActivity as a child view is not a valid shortcut.

4. **Touch-first improvements**
   - Improve touch target sizes and gesture arbitration without replacing Blender controls.
   - Support one-finger orbit, two-finger pan/zoom, touch gizmos, searchable operators, mobile keyboard and resizable editor layouts.
   - Preserve the full original menus, panels, workspaces and advanced functionality.

5. **Feature regression**
   - Build an inventory from the pinned Blender source and test every workspace/editor and operation family.
   - Add operation-level tests and project round-trip tests.
   - Report unsupported hardware/driver combinations honestly.

## Build and validation facts

The Android workflow downloads the exact donor APK, verifies its SHA-256, extracts `lib/arm64-v8a/*` and `assets/extract/*`, validates ARM64 ELF libraries and runtime presence, then packages the result in the Zei3D APK.

Build #369 succeeded and produced artifact `Zei3D-v0.5.8-debug`. This verifies packaging and Gradle build only. It does not prove startup, rendering, touch behavior, save/reopen, native bridging or complete feature parity.

## Guardrails

- Work only on `feature/blender-core-integration`; do not modify `main` or merge without explicit permission.
- Reuse the pinned Blender implementation and assets wherever practical.
- No fake tabs, mock controls, placeholder operators or claims of functionality without tests.
- Keep the donor revision and checksums explicit; never swap in an unverified build.
- Bump `versionCode` and `versionName` for release milestones.
- Full Blender parity remains the target until the complete feature inventory passes.
