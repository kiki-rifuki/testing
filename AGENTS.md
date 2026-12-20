# AGENTS.md

Android app "Sales Tracker": Kotlin + Jetpack Compose (Material 3), Room, Apache POI XLSX export.
`minSdk 29`, `compileSdk`/`targetSdk 34`, JDK 17, Gradle 8.7.

## Build happens only in GitHub Actions
This Termux environment has no JDK/Gradle/Android SDK. Never claim a build passes without a green CI run on `origin/main` (repo `kiki-rifuki/testing`; `gh` is authenticated here).
- Trigger: push to `main` (workflow `.github/workflows/android-ci.yml`).
- Check: `gh run list --limit 1`, `gh run watch <id> --exit-status`, `gh run view <id> --log-failed`.
- Jobs: `Build & Test` (`assembleDebug`, `test`) and `Lint` (`lintDebug`).
- CI installs the Android SDK manually from the commandlinetools zip; `android-actions/setup-android` / `actions/setup-android` failed on this repo, don't switch back.

## Verified toolchain gotchas
- `gradle/wrapper/gradle-wrapper.jar` is committed and required (`.gitignore` re-includes it). Keep the official `gradlew`/`gradlew.bat`.
- Gradle wrapper is **8.7** (`gradle/wrapper/gradle-wrapper.properties`): AGP 8.5.0 requires Gradle ≥ 8.7.
- Kotlin 2.0.0 uses the `org.jetbrains.kotlin.plugin.compose` plugin (declared in root and app `build.gradle.kts`). Do not set `composeOptions.kotlinCompilerExtensionVersion`.
- KSP version must match Kotlin exactly: `2.0.0-1.0.24`.
- `gradle.properties` must contain `android.useAndroidX=true` and `org.gradle.jvmargs=-Xmx2g -XX:MaxMetaspaceSize=1g` (CI runner needs the heap).
- `androidx.core:core` / `core-ktx` pinned to `1.13.1` for compileSdk 34 / AGP 8.5.0 (`1.15.0` requires compileSdk 35).
- Compose BOM 2024.10.00; icons come from `androidx.compose.material:material-icons-core` (`androidx.compose.material.icons.*`, not `material3.icons`).
- No test source files exist (`app/src/test`, `app/src/androidTest` absent), so no test dependencies.
- `LocalContext.current` only works in composable bodies; capture it and pass/use in `LaunchedEffect`/click lambdas.
- `collectAsState(initial = ...)` uses `initial`, not `initialValue`.
- `!(x is T)` works; `x is! T` fails to parse on this Kotlin version.
- `lint` block in `app/build.gradle.kts` uses `lint { disable("...") }` (Kotlin DSL). Suppresses `GradleDependency`, `TrustAllX509TrustManager` (Apache POI JAR), `UnusedResources`.
- `openXlsx` guards against `ActivityNotFoundException` (no viewer app installed).
- `addSale`, `exportSales`, and `finishReset` all catch exceptions in their coroutines and surface errors as status states instead of crashing.
- No test source files exist (`app/src/test`, `app/src/androidTest` absent); `finishReset` deletes all user data with zero test coverage.
- No Hilt/Koin, no version catalog.

## Structure (`com.example.salestracker`)
- `SalesTrackerApplication.kt` — Application class referenced in manifest (package `.ui.MainActivity`).
- `data/Sale.kt` — Room entity (`items`: itemName, quantity, price, date as ISO `yyyy-MM-dd`, computed `total = quantity * price`).
- `data/SaleDao.kt` — date-range queries (`BETWEEN`), `SUM(quantity * price)` totals as `Flow<Double?>`, `deleteAll()`.
- `data/SalesDatabase.kt` — singleton Room DB `salestracker.db`.
- `data/SaleRepository.kt` — `SaleRepository` and `SaleRepositoryProvider` (both classes live here; no separate provider file).
- `util/ExcelExporter.kt` — POI `XSSFWorkbook` written to MediaStore `Documents/SalesTracker/` via `MediaStore.Files.getContentUri("external")`; returns the `Uri`. Writes nullable stream safely; `quantity` written as `.toDouble()`.
- `ui/SalesViewModel.kt` — date range state (`StateFlow`), `flatMapLatest` over repository flows, export/reset `sealed interface` statuses.
- `ui/MainActivity.kt` — `ComponentActivity` in package `.ui` (manifest uses `.ui.MainActivity`); Compose UI, date pickers, add-sale dialog, snackbars, FAB.
- `res/values/themes.xml` — plain `android:Theme.Material.Light.NoActionBar`; Material 3 theme is applied in Compose (`MaterialTheme`), not XML.
- `res/drawable/ic_launcher.xml` — vector launcher icon (no mipmaps).

## Conventions to preserve
- Finish/Reset must export all sales to XLSX first and only delete rows if export succeeded (`SalesViewModel.finishReset`), after UI confirmation.
- Dates are ISO strings in DB; DAO compares with `BETWEEN`; dates changed in UI rebind the queries via `flatMapLatest`.
- Totals are computed in SQL, not in Kotlin; exported sheet includes a TOTAL row and the snackbar reports success.
- UI never mutates ViewModel state directly; use `SalesViewModel` helpers (`setFromDate`, `clearExportStatus`, etc.).
- `showResetDialog` state lives in `MainActivity` composable, not in ViewModel.

## Last verified CI state
- Commit `16e0420` (`fix: lintOptions DSL syntax with double-quoted strings`), run `50611919863`: both jobs **success**. Includes export/reset crash fix, lint fixes, and `.lint/` in `.gitignore`.
