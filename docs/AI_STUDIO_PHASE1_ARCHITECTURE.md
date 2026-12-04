# AI Agent Studio - Phase 1: Source Inspection and Integration Map

Source inspected: Sketchware Pro (versionName v7.1.0, versionCode 150).

## Build configuration (must be preserved)
- applicationId / namespace: `pro.sketchware`
- compileSdk 37, targetSdk 28, minSdk 26
- Java 17 source/target, core library desugaring enabled
- viewBinding + buildConfig enabled
- Plugins: com.android.application, google-services, firebase crashlytics
- Dependencies come from `gradle/libs.versions.toml` (bundles: ui, image, coil, networking, kotlin.compiler, ...). Gson, OkHttp, Markwon, androidsvg and sora-editor are already present, so the AI engine, chat rendering and SVG work need no new dependencies.
- Repositories (settings.gradle): Google, Maven Central mirror, Maven Central, JitPack, Sonatype snapshots.
- Release builds are minified (R8), so new classes that use reflection or Gson need keep rules in `proguard-rules.pro`.
- Existing CI: `.github/workflows/android.yml` (release on push, debug on PR, Telegram notifications). Studio needs a separate workflow that builds a debug APK and uploads it as an artifact, with no Telegram or secrets.

## Code layout
Packages under `app/src/main/java`: `pro.sketchware.*` (new-style code), `mod.*` (community mods), `dev.aldi.sayuti.*`, `com.besome.sketch.*` (legacy, mostly obfuscated `a.a.a.*`), about 644 source files.

## Integration points
| Need | Existing code | Plan |
|---|---|---|
| Entry point / drawer | `pro.sketchware.activities.main.activities.MainActivity` (drawer, `main_drawer_menu.xml`, fragments for Projects and Store) | Add one drawer item that launches a new `pro.sketchware.aistudio.StudioActivity`. Studio gets its own drawer; MainActivity is otherwise untouched. |
| New activity | `AndroidManifest.xml` | Register `StudioActivity` (and any child activities). Existing permissions already include INTERNET and storage; no new permission is required for Phase 2. |
| Local libraries | `dev.aldi.sayuti.editor.manage.LocalLibrariesUtil` | Install path `.sketchware/libs/local_libs/<name>/`; per-project registry `.sketchware/data/<scId>/local_library` (JSON list of maps). Registration must go through `createLibraryMap(name, dependency)` then `rewriteLocalLibFile`. Map keys: name, dependency, packageName, resPath, jarPath, dexPath, manifestPath, pgRulesPath, assetsPath. |
| Dependency resolution | `mod.pranav.dependency.resolver.DependencyResolver` (Kotlin, 319 lines): Maven fetch, POM resolution, AAR unzip, D8 dexing, with callbacks (`artifactFound`, `onDownloadStart`, `unzipping`, `dexing`, `onTaskCompleted`, ...) | Wrap it with a `LibraryInstaller` service that adapts the callbacks to cancellable progress events. Do not write a competing resolver. Search/metadata UI (Maven Central search API, Google Maven index) is new and sits in front of it. |
| Chat persistence | None | New: SQLite via `SQLiteOpenHelper` (Room would add kapt/ksp to the build; avoid unless approved). Tables: conversations, messages, attachments, agent_runs, checkpoints. |
| JSON / HTTP | Gson, OkHttp (`libs.bundles.networking`) | Use for all provider adapters (Gemini, OpenAI, Anthropic, OpenRouter, OpenAI-compatible). |
| Markdown | Markwon | Chat message rendering. |
| SVG to vector drawable | androidsvg is present (renders SVG); there is no converter | New `SvgToVectorDrawable` converter with an explicit supported-feature check. |
| Project files | Projects live under `.sketchware/data/<scId>/`, with `.sketchware/mysc/<scId>/` for generated sources (to be confirmed in Phase 4 by reading `FileUtil`, `yB` and the project-path helpers) | Agent file tools are sandboxed to a project the user explicitly selects. |
| Build | Existing compile pipeline (`mod.jbk.build`, `mod.pranav.build`, `a.a.a.*` compile classes); not yet read in detail | Phase 7: wrap and observe the existing compile pipeline and its log (`CompileLogActivity`). Do not create a second build system. |
| Backups | `mod.hey.studios.project.backup.BackupFactory` | Reuse for pre-edit checkpoints where possible. |
| Keystore | None | Android Keystore AES-GCM wrapper for API keys. |

## Constraints found in this environment
- No Android SDK is installed and Google Maven / dl.google.com are blocked by the network allowlist, so the app cannot be compiled or tested inside this session.
- The GitHub CLI token is invalid and the connected GitHub tool can only attach existing repositories, so a new repository cannot be created from here.
- Consequence: nothing can be reported as built or tested until it runs on GitHub Actions. All code written here counts as unverified until a CI build succeeds.

## Proposed phase mapping
Phases 2-10 follow the master prompt. Recommended verification cadence: push after each phase, let CI compile, fix errors from the real log.
