# AGENTS.md

Status: Android project initialized with Kotlin, Jetpack Compose, Material 3, Room, and Apache POI. Gradle wrapper configured.

## Stack (confirmed)
- Language: Kotlin
- UI: Jetpack Compose with Material 3 (Expressive components available via material3 1.3+)
- Minimum SDK: Android 10 (API 29)
- Build tool: Gradle 8.5 (wrapper included)
- Dependencies: Room 2.6.1 (KSP), Apache POI 5.3.0 for XLSX export

## Project structure
```
app/
├── build.gradle.kts          # Module config (compose, room, poi, etc.)
├── proguard-rules.pro        # POI + Room rules
├── src/main/
│   ├── AndroidManifest.xml
│   ├── java/com/example/salestracker/
│   │   ├── SalesTrackerApplication.kt
│   │   ├── data/
│   │   │   ├── Sale.kt                 # Entity: itemName, quantity, price, date, total
│   │   │   ├── SaleDao.kt              # Room DAO with date-range queries
│   │   │   ├── SalesDatabase.kt        # Room database (singleton)
│   │   │   ├── SaleRepository.kt       # Repository exposing Flows
│   │   │   └── SaleRepositoryProvider.kt
│   │   ├── util/
│   │   │   └── ExcelExporter.kt        # POI export to MediaStore (Documents/SalesTracker)
│   │   └── ui/
│   │       ├── SalesViewModel.kt       # State, date-range filtering, export/reset logic
│   │       └── MainActivity.kt         # Compose UI + FAB for adding sales
│   └── res/
│       ├── values/strings.xml, colors.xml, themes.xml
│       └── xml/file_paths.xml, data_extraction_rules.xml, backup_rules.xml
```

## Key conventions
- **Single source of truth**: `Sale` entity in `data/`; all queries via `SaleDao` → `SaleRepository` → `SalesViewModel`.
- **Export + Reset atomic**: `finishReset()` exports all sales to XLSX via `ExcelExporter`, then `deleteAll()` — UI confirms before proceeding.
- **Date range**: Stored as ISO strings (`yyyy-MM-dd`); DAO uses `BETWEEN` for filtering.
- **Totals**: Computed in DAO (`SUM(quantity * price)`) and exposed as `Flow<Double>`; per-export total shown in snackbar and XLSX.
- **File output**: Exports saved to `MediaStore` under `Documents/SalesTracker/`; snackbar "Open" action launches system viewer.

## Build / run
- `./gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`
- `./gradlew installDebug` (requires connected device/emulator)
- No local SDK in this environment; build must run where Android SDK is present.

## Testing
- Unit tests: `./gradlew test`
- Instrumented: `./gradlew connectedAndroidTest` (needs device)

## Omitted / future
- CI workflow, lint rules, version catalog, Hilt/Koin DI, pagination for large lists, unit tests for ViewModel/DAO.