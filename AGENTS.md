# Repository Guidelines

## Project Structure & Module Organization
- `requirements/feature_plan.md` tracks requirements (fixed payload `1:data-string`, no session naming, clear-all-between-batches, configurable post-scan delay/prompt, start/stop control, success popup, open-folder button, black preview when stopped); keep it updated before coding new features.
- Root-level Gradle config (`settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`) defines a single Android app module in `app/`.
- `app/src/main/java/com/autoqrcode/app/` holds Kotlin sources; UI lives under `ui/`, theming under `ui/theme/`, and state in `ScanViewModel` (dedup, parse `seq:data`, writes `qr_parts/parts/###.txt` + `assembled.txt`, clear-all action, configurable delay/pause, start/stop flag, success popup).
- Resources are in `app/src/main/res/` (strings, colors, themes). Manifest is `app/src/main/AndroidManifest.xml` with camera permission and entry activity.

## Build, Test, and Development Commands
- `./gradlew assembleDebug` builds the debug APK (ensure the Gradle wrapper jar exists or regenerate via a local Gradle install: `gradle wrapper --gradle-version 8.6`).
- `./gradlew lint` runs Android Lint; fix warnings before PRs.
- `./gradlew test` executes JVM unit tests; `./gradlew connectedAndroidTest` runs instrumented tests on an attached device/emulator.
- Open the project in Android Studio for syncing dependencies; first sync will download the Gradle distribution referenced in `gradle/wrapper/gradle-wrapper.properties`.

## Coding Style & Naming Conventions
- Kotlin-first, Jetpack Compose UI. Prefer clear, small Composables and ViewModel-driven state (`StateFlow`/`collectAsStateWithLifecycle`).
- Indentation: 4 spaces; keep lines under ~120 chars. Use trailing commas in multi-line lists and data classes.
- Package prefix: `com.autoqrcode.app`. Use descriptive names (`ScanViewModel`, `BarcodeAnalyzer`) and suffix interfaces appropriately.
- Run formatting via Android Studio’s Kotlin formatter; avoid committing TODOs without an owner.

## Testing Guidelines
- Place JVM unit tests under `app/src/test/`; instrumented tests under `app/src/androidTest/`.
- Name tests with behavior-first patterns (e.g., `ScanViewModelTest` functions named `captures_and_persists_new_payloads`).
- Add regression tests when touching parsing/dedup logic or file persistence.

## Commit & Pull Request Guidelines
- Commit messages: short imperative summary (e.g., `Add deduplication to scan loop`), optional body for reasoning.
- PRs should include: summary of changes, testing performed (`assembleDebug`, `test`, emulator checks), and any known limitations (e.g., missing gradle-wrapper.jar).
- Link relevant issues/requirements items and include screenshots/gifs for UI changes when possible.

## Security & Configuration Tips
- Camera permission is required; request at runtime and keep the preview on the rear camera. Avoid storing sensitive data outside app-private storage.
- Do not commit secrets or downloaded artifacts; rely on Gradle to fetch dependencies. If adding ML/Camera libraries, prefer versions already pinned in `app/build.gradle.kts`.
