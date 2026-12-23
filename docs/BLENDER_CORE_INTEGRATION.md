
# Blender Core Integration — Zei3D

**Target:** complete Blender feature parity in Zei3D on Android. No Blender subsystem is intentionally excluded. Mobile adaptation changes interaction and layout, not the feature target.

## 1. Donor source audit

Initial donor/reference repository: https://github.com/Wanderson-Magalhaes/blender_for_android

- Audited branch: main
- Pinned audit commit: 741f7f79bb3853b348abecc1dde0b0ab15ce0f94
- Release line: v5.3.1-android
- License: GPL-3.0-or-later (Blender's overall licensing and individual-file notices must be preserved).
- Status: unofficial community port / study project; its maintainer states it is not actively maintained.
- Tested hardware reported by the donor: Samsung Galaxy S24 Ultra (Adreno 750). Compatibility on Zei3D's target phones is not established by that result.

This pin is an audited source reference, not yet a vendored submodule and not yet linked into Zei3D. Do not copy the donor APK as a substitute for source integration. Before vendoring, review the exact tag/commit, all submodules/LFS requirements, patch provenance, third-party licenses, and whether a better-maintained upstream Android branch has superseded it.

## 2. Important architecture finding

The donor is not a small Android library that can simply be added as a Gradle dependency. Its documented build produces Blender's native ARM64 shared library and packages a native Android activity plus a large runtime payload. The current Zei3D app is a Kotlin/Compose Activity with a separate minimal C++ library. These lifecycles and rendering surfaces must be reconciled deliberately.

Do not attempt to link the existing cube-only libzei3d.so as if it were Blender. Do not replace the Zei3D UI with a downloaded APK. The intended result is one Zei3D application, with Blender's real runtime and data/operators underneath, and Zei3D's touch-first shell controlling it. The exact embedding boundary (native surface hosted by Compose, coordinated Android activities, or a refactored Blender host activity) must be proven with a minimal runtime spike before large UI work begins.

## 3. Donor build constraints discovered

The donor's own guide describes a substantial cross-compilation pipeline:

- ARM64 Android target, Vulkan graphics, Android 12+ (API 31+) for the donor build.
- JDK 17 and Android SDK/NDK; its pinned NDK and SDK configuration must be read from its source rather than assumed to match Zei3D's current NDK.
- GCC 14+ or Clang 17+ for Blender host code generators.
- CMake 3.26+ in its documented full build; Zei3D's current shell uses CMake 3.22.1, so toolchains must be isolated or deliberately upgraded after compatibility testing.
- Python 3.13 host tooling and a large cross-compiled dependency set.
- The guide estimates roughly 60 GB of disk for build products and dependency prefixes; a full dependency build takes hours.
- The full feature profile includes major libraries/features such as Cycles, USD, MaterialX, OpenVDB, Alembic, LLVM, FFmpeg and other IO/render dependencies. Exact toggles must be audited against the pinned source.

These requirements exceed the current lightweight Zei3D GitHub Actions job. The Android shell build must remain fast and green while a separate, appropriately provisioned Blender build pipeline is established. Never silently downgrade to a reduced feature profile and call it full parity.

## 4. Staged implementation

### Stage A — source and build foundation

- [x] Inspect Zei3D branch and current Android/native build boundary.
- [x] Identify and pin an Android ARM64/Vulkan Blender donor revision for audit.
- [x] Record donor status, license, toolchain, disk, and hardware-validation risks.
- [ ] Audit all source submodules, Git LFS assets, patches, and third-party licenses.
- [ ] Select the long-term Blender base (official upstream Android branch if mature enough, otherwise a maintained compatible fork).
- [ ] Add source acquisition as a reproducible pinned dependency; do not commit generated binaries/APKs as source.

### Stage B — native Blender runtime proof

- [ ] Build the unmodified donor runtime from source for ARM64.
- [ ] Produce a reproducible native library and runtime payload.
- [ ] Verify Vulkan initialization and startup on a reference Android device.
- [ ] Verify startup and basic viewport on the actual target device/GPU; record logs and crash traces.
- [ ] Prove Zei3D can host/control the runtime without losing its app identity, project handling, or touch shell.

### Stage C — Zei3D runtime integration

- [ ] Integrate Blender lifecycle, native surface, input, resize/orientation, lifecycle pause/resume, and memory-pressure handling.
- [ ] Preserve Zei3D application ID, launcher identity, themes, and project entry points.
- [ ] Bridge Blender's scene/data API, operators, undo/redo, and file APIs through a versioned JNI/native interface.
- [ ] Support native .blend load/save and recovery without inventing a lossy replacement format.

### Stage D — complete feature surface

All of these remain required: all workspaces/editors; object types and modes; mesh/curve/text/Grease Pencil editing; all modeling operators; modifiers; Geometry Nodes; sculpt/painting; UV; materials/shaders/textures; cameras/lights/world; Eevee/Cycles and render settings; animation/timeline/dope sheet/graph editor/drivers/NLA; armatures/rigging/constraints/shape keys; physics/particles/simulations; compositing; Video Sequence Editor/audio; motion tracking/masking; Python Console/API/Text Editor; extensions/add-ons; Asset Browser; preferences/themes/workspaces; import/export formats; and all other Blender functionality in the pinned Blender base.

No feature may be marked complete based only on a visible button. Each item needs an operation-level test and, where appropriate, a saved/reopened project test.

### Stage E — mobile interaction and quality

- [ ] One-finger orbit, two-finger pan/zoom, and gesture arbitration with gizmos.
- [ ] Touch-sized tool variants, searchable operators, context-sensitive panels, resizable editors, portrait/landscape layouts, and mobile keyboard/shortcuts.
- [ ] Autosave/recovery, background/resume, low-memory handling, GPU/driver compatibility checks, and performance profiles.
- [ ] Automated regression plus real-device tests for every subsystem before claiming full support.

## 5. Acceptance rules

1. Blender feature scope is not reduced to fit the current engine.
2. Real Blender implementations are preferred over UI-only re-creations.
3. A control is not functional until it invokes the real operation and its result is verified.
4. Project files must survive save, close, reopen, and round-trip tests where supported by Blender.
5. Unsupported hardware/driver combinations must be reported accurately; no blanket Android compatibility claims.
6. Full parity is a target until the entire feature inventory passes its tests.
7. Preserve GPL notices, source availability, and corresponding-source obligations for distributed binaries, along with notices/licenses for all bundled dependencies.
8. Keep work on feature/blender-core-integration; do not modify main without explicit permission.
9. Increment Zei3D versionName and versionCode for every release/build milestone.

## 6. Current milestone status

This commit is Stage A documentation/source audit only. It does not yet contain Blender source, a Blender native library, a Blender viewport, or a Blender-powered Zei3D APK. The next implementation step is a source/dependency audit and a minimal native-runtime build spike, not more placeholder UI.
