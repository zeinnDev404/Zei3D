
# Blender Core Integration — Zei3D

**Target:** complete Blender feature parity in Zei3D on Android. No Blender subsystem is intentionally excluded. Mobile adaptation changes interaction and layout, not the feature target.

## 1. Pinned Blender source

The donor source is tracked as a Git submodule:

- Path: `third_party/blender`
- Repository: https://github.com/Wanderson-Magalhaes/blender_for_android
- Exact pinned commit: `d2dd19fa7187a72754cb0e48ebb93bab4049b872`
- Release line: Blender 5.3.1 Android
- License: GPL-3.0-or-later; individual file and bundled dependency notices remain applicable.

Initialize the source with `git submodule update --init --recursive third_party/blender`. The dedicated **Blender Android Source Audit** workflow now checks out recursive submodules, verifies the exact pinned commit and root CMake entry point, and publishes an audit artifact. This validates source retrieval and pin integrity only; it does not compile Blender.

The donor is an unofficial Android port. The pinned revision is the Blender 5.3.1 Android release commit `d2dd19fa7187a72754cb0e48ebb93bab4049b872` (tag `v5.3.1-android`). Its verified Full Standard ARM64 release APK is used as the binary source for CI staging; CI checks SHA-256 before extracting only the native libraries and runtime assets into Zei3D's package. The upstream release was validated on a Galaxy S24 Ultra; compatibility on the Zei3D target phone remains unverified. The port requires Android 12/API 31 or higher and compatible Vulkan graphics.

## 2. Architecture boundary

The donor is not a small Android library or a normal Gradle dependency. Its build produces Blender's native ARM64 shared library, native Android activity, Vulkan/GHOST platform backend, Python runtime, scripts, datafiles, and a large set of dependent shared libraries. Its activity is based on Android NativeActivity and owns Blender's native event/render loop.

Zei3D currently has a Kotlin/Compose Activity and a separate minimal C++ library. A real integration must reconcile the NativeActivity lifecycle, Vulkan surface, touch/key input, soft keyboard, orientation/resize, file intents, pause/resume, and memory pressure. The intended result is one Zei3D app identity with the real Blender runtime underneath and a touch-first Zei3D control surface. The hosting boundary must be proven with a runtime spike before broad UI work.

Do not present the donor APK as an integrated Zei3D engine. Do not treat the current cube-only `libzei3d.so` as Blender. Do not mark controls as functional until they invoke real Blender operations and pass tests.

## 2.1 Donor JNI and hosting audit (2026-12-24)

The pinned donor Android Activity was inspected directly at the pinned source revision. Its Java-to-native entry points are limited to:

- `nativeOnCommitText(String)` and `nativeOnKey(...)` for forwarding keyboard input into GHOST.
- `nativeOpenMainFile(String)` for queuing Blender's existing open-main-file event.

These methods do not expose Blender's `bContext`, `Main` database, active scene, dependency graph, window manager, operator API, undo stack, or save API to the Compose application. The donor Activity extends Android `NativeActivity`; its native glue owns the Android native window and Blender/GHOST event and render loop. The JNI keyboard/file hooks are not a general editor bridge and must not be represented as one.

Consequences:

1. A real Zei3D-to-Blender bridge needs a deliberate native integration layer compiled against the pinned Blender source and invoked on Blender's owning thread with valid context. It must expose narrow, versioned operations and safe data snapshots; arbitrary direct calls into Blender internals from the Compose/UI thread are unsafe.
2. Hosting the donor's existing `NativeActivity` as a child view is not a valid embedding strategy. A true single-workspace design requires changing the native host/lifecycle and surface ownership, or a separately engineered supported surface handoff. This is a major native port, not an `AndroidView` wrapper.
3. Until that bridge and host are implemented and tested, keep the existing Blender launch as a clearly labelled separate native workspace. Do not imply that the custom Compose mesh editor controls Blender data.
4. First native milestone must be a minimal source-built proof: initialize Blender once, create/own the native surface, send a real operator request on the correct thread, return a verified scene snapshot, then save/reopen a `.blend`. Only after that proof should the full mobile operator/UI layer be built.

## 3. Build constraints and incompatibilities

The donor's current build guide records:

- ARM64 Android target, Vulkan, minimum Android API 31 in the packaging project.
- JDK 17, Android SDK/NDK (donor guide pins NDK 28.2.13676358 and Android platform/build tools 35).
- GCC 14+ or Clang 17+ for host-side Blender code generators.
- CMake 3.26+ in the donor's documented build; Zei3D's shell currently uses CMake 3.22.1. Keep toolchains isolated or deliberately upgrade after testing.
- Python 3.13 host tooling and a substantial cross-compiled dependency set.
- The donor guide estimates about 60 GB for build products and dependency prefixes; its full profile build takes hours. Do not assume a standard GitHub-hosted runner has sufficient disk/RAM.
- Full profile includes Cycles/Embree, FFmpeg, USD, OpenVDB, Alembic, MaterialX, OpenSubdiv, Python/NumPy, TBB, OIIO/OCIO and other dependencies. Exact feature toggles and packaged runtime must be checked at the pinned source.

The donor's APK packaging step copies Blender scripts, datafiles and the essentials asset library; omitting these can make features appear compiled but fail to register or have no bundled assets. Runtime packaging must be validated, not inferred from linker success.

## 4. Implementation stages

### Stage A — source foundation

- [x] Inspect Zei3D's Android/native build boundary.
- [x] Audit donor README, Android build guide, packaging manifest, package script and feature profiles.
- [x] Pin the donor source as a Git submodule at an exact commit.
- [x] Add CI verification for recursive source checkout and exact submodule revision.
- [ ] Audit every nested source submodule, LFS object, patch and third-party license before distributing builds.
- [x] Upgrade the pinned donor to the published Blender 5.3.1 Android release commit; retain as the current integration base pending device validation.

### Stage B — real runtime proof

- [x] Add a reproducible entrypoint for the donor FULL ARM64 build and validate the staged native library/runtime archive.
- [ ] Provision a builder with sufficient storage/RAM and reproducible toolchain versions.
- [x] Stage the donor's published Full Standard ARM64 runtime in CI after SHA-256 verification; the separate source-build helper remains available for reproducible native rebuilds.
- [ ] Verify Blender startup, Python initialization, Vulkan viewport, input, file browser and .blend load/save on a reference Android device.
- [ ] Repeat tests on the actual Zei3D target phone/GPU; capture startup logs, rendering results and crash traces.
- [ ] Prove Zei3D can host/control the runtime while preserving app identity and touch UI.

### Stage C — Zei3D runtime bridge

- [x] Compile the donor NativeActivity Java source and resources in the Zei3D app.
- [x] Register Blender NativeActivity and package staged ARM64 libraries/runtime assets when present.
- [x] Add a guarded home-screen entry point, shown only when the FULL runtime is staged on Android API 31+.
- [ ] Integrate lifecycle, native surface, input, keyboard, resize/orientation, pause/resume and low-memory handling.
- [ ] Preserve Zei3D application ID, launcher identity, themes and project entry points.
- [ ] Add a versioned JNI/native bridge for Blender scene data, operators, undo/redo and file APIs.
- [x] Add a Zei3D home-screen `.blend` picker and pass the selected document URI to Blender's existing native open-file path; native save/recovery and round-trip verification remain pending.

### Stage D — complete Blender feature surface

All remain required: every workspace/editor; all object types and modes; mesh/curve/text/Grease Pencil; all modeling operators; modifiers; Geometry Nodes; sculpting and painting; UV; materials/shaders/textures; cameras/lights/world; Eevee/Cycles and render settings; animation/timeline/dope sheet/graph editor/drivers/NLA; armatures/rigging/constraints/shape keys; physics/particles/simulations; compositing; Video Sequence Editor/audio; motion tracking/masking; Python Console/API/Text Editor; extensions/add-ons; Asset Browser; preferences/themes; import/export formats; and all other features in the pinned Blender base.

No feature is complete merely because a button or panel is visible. Each needs operation-level tests and, where appropriate, a save/close/reopen project test.

### Stage E — mobile interaction and quality

- [ ] One-finger orbit, two-finger pan/zoom, and gesture arbitration with gizmos.
- [ ] Touch-sized controls, searchable operators, context-sensitive panels, resizable editors, portrait/landscape layouts, mobile keyboard and shortcuts.
- [ ] Autosave/recovery, background/resume, low-memory handling, GPU/driver compatibility and performance profiles.
- [ ] Automated regression and real-device testing for every subsystem.

## 5. Acceptance rules

1. Blender feature scope is not reduced to fit the current custom engine.
2. Reuse Blender's real implementations instead of building UI-only imitations.
3. A feature counts only when the real operation executes and its result is verified.
4. Native .blend projects must survive save, close, reopen and round-trip tests.
5. Unsupported hardware/driver combinations must be reported accurately.
6. Full parity remains a target until the complete feature inventory passes.
7. Preserve GPL notices, corresponding source and all third-party license obligations for distributed binaries.
8. Keep work on `feature/blender-core-integration`; do not modify `main` without explicit permission.
9. Increment Zei3D versionName and versionCode for every release/build milestone.

## 6. Current status

The pinned Blender 5.3.1 Android source is revision-verified. Zei3D now compiles the donor NativeActivity Java source, declares that activity in its manifest, consumes the donor FULL ARM64 staged libraries/runtime assets through Gradle, and exposes a guarded home-screen entry point only when the required runtime files exist. The build helper is tools/build_blender_android.sh.

CI now downloads the pinned donor's Full Standard ARM64 APK, verifies its published SHA-256, and extracts the original libblender.so, dependent ARM64 shared libraries, and blender_runtime.zip into the exact Gradle staging directory. The resulting Zei3D APK can therefore contain Blender's actual native engine and original Vulkan/GHOST viewport rather than only the Compose cube editor. This packaging change is not yet runtime proof: startup, rendering, touch input, file operations, and compatibility on the target phone must still be tested. Zei3D 0.5.4 adds a native `.blend` document picker: it forwards the selected URI to the donor `BlenderActivity` using `ACTION_VIEW`, whose existing URI resolver opens the real file path (or a cache copy when the provider exposes no path). This is a real file-open workflow, not a scene/operator bridge. The Compose editor is still not bridged to Blender scene data/operators; native save/recovery, embedded hosting, device compatibility and full feature parity remain unverified.
