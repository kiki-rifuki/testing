# AGENTS.md

Android app "Sales Tracker": Kotlin + Jetpack Compose (Material 3), Room, Apache POI XLSX export.
`minSdk 29`, `compileSdk`/`targetSdk 34`, JDK 17, Gradle 8.5.

## Build happens only in GitHub Actions
This Termux environment has no JDK/Gradle/Android SDK. Never claim a build passes without a green CI run on `origin/main` (repo `kiki-rifuki/testing`; `gh` is authenticated here).
- Trigger: push to `main` (workflow `.github/workflows/android-ci.yml`).
- Check: `gh run list --limit 1`, `gh run watch <id> --exit-status`, `gh run view <id> --log-failed`.
- Jobs: `Build & Test` (`assembleDebug`, `test`) and `Lint` (`lintDebug`).
- CI installs the Android SDK manually from the commandlinetools zip; `android-actions/setup-android` / `actions/setup-android` failed on this repo, don't switch back.

## Verified toolchain gotchas
- `gradle/wrapper/gradle-wrapper.jar` is committed and required (`.gitignore` re-includes it; there is a second `*.jar` rule to watch for). Keep the official `gradlew`/`gradlew.bat`; the hand-written one failed in CI with `Could not find or load main class "-Xmx64m"`.
- Kotlin 2.0.0 uses the `org.jetbrains.kotlin.plugin.compose` plugin (declared in root and app `build.gradle.kts`). Do not set `composeOptions.kotlinCompilerExtensionVersion`.
- KSP version must match Kotlin exactly: `2.0.0-1.0.24`. Other suffix versions (`1.0.14`, etc.) do not exist and fail plugin resolution.
- Compose BOM 2024.10.00; icons come from `androidx.compose.material:material-icons-core` (`androidx.compose.material.icons.*`, not `material3.icons`).
- `LocalContext.current` only works in composable bodies; capture it and pass/use in `LaunchedEffect`/click lambdas.
- No Hilt/Koin, no version catalog, no test sources (`app/src/test`, `androidTest` absent; `./gradlew test` is a no-op).

## Structure (`com.example.salestracker`)
- `SalesTrackerApplication.kt` — Application class referenced in manifest.
- `data/Sale.kt` — Room entity (`items`: itemName, quantity, price, date as ISO `yyyy-MM-dd`, computed `total = quantity * price`).
- `data/SaleDao.kt` — date-range queries (`BETWEEN`), `SUM(quantity * price)` totals as `Flow<Double?>`, `deleteAll()`.
- `data/SalesDatabase.kt` — singleton Room DB `salestracker.db`.
- `data/SaleRepository.kt` — `SaleRepository` and `SaleRepositoryProvider` (both classes live here; no separate provider file).
- `util/ExcelExporter.kt` — POI `XSSFWorkbook` written to MediaStore `Documents/SalesTracker/` via `MediaStore.Files.getContentUri("external")`; returns the `Uri`.
- `ui/SalesViewModel.kt` — date range state (`StateFlow`), `flatMapLatest` over repository flows, export/reset `sealed interface` statuses.
- `ui/MainActivity.kt` — `ComponentActivity` in package `.ui` (manifest uses `.ui.MainActivity`); Compose UI, date pickers, add-sale dialog, snackbars, FAB.
- `res/values/themes.xml` — plain `android:Theme.Material.Light.NoActionBar`; Material 3 theme is applied in Compose (`MaterialTheme`), not XML.
- `res/drawable/ic_launcher.xml` — vector launcher icon (no mipmaps).

## Conventions to preserve
- Finish/Reset must export all sales to XLSX first and only delete rows if export succeeded (`SalesViewModel.finishReset`), after UI confirmation.
- Dates are ISO strings in DB; DAO compares with `BETWEEN`; dates changed in UI rebind the queries via `flatMapLatest`.
- Totals are computed in SQL, not in Kotlin; exported sheet includes a TOTAL row and the snackbar reports success.
- UI never mutates ViewModel state directly; use `SalesViewModel` helpers (`setFromDate`, `clearExportStatus`, etc.).
