# AGENTS.md

Instructions for the coding agent working on this repo. Read this file and DESIGN.md before touching code.

## Project

Seller Track: Android app to record and report sales from a marketplace seller centre. The owner works entirely from Termux on a phone, so everything must stay light.

Core goals:
- Record sales (manual entry and import from seller centre export).
- Reuse previously saved names (product / customer / store) instead of retyping.
- Filter by date range, show totals.
- Export the report to .xlsx.

## Stack

- Kotlin, Jetpack Compose, Material 3 (Expressive where the library supports it).
- Room for local storage. Everything is offline, no backend, no account.
- Single module, single Activity, Compose Navigation.
- Dependencies: only what is needed. Before adding any library, check if the platform or an already-installed dependency can do it.
- .xlsx export: use a small writer library (for example fastexcel). Do NOT add Apache POI, it is too heavy for Android.
- Min SDK 26. Package name stays as already set in the repo, do not rename.

## Build and CI

- The owner does NOT build locally. All builds run on GitHub Actions.
- Workflow `.github/workflows/build.yml`: on push to main, set up JDK 17, run `./gradlew assembleRelease`, upload the APK as artifact.
- Every successful build on main publishes the APK to a GitHub Release (tag from run number or commit sha).
- Signing uses a keystore from GitHub Secrets (repo is public, never commit a keystore or passwords). If the secrets are not set yet, build an unsigned/debug APK and do not fail the workflow.
- Keep Gradle config minimal. Enable the Gradle cache in CI.
- When a build fails, read the CI log first, fix the root cause, do not guess.

## Data model

- Sale: id, date, item name, quantity, amount, note, source (manual or imported), order id (nullable, used to skip duplicates on import).
- amount is the money actually received for the sale, entered directly by the user. It is NOT quantity x price. Never multiply quantity by amount anywhere.
- Quantity is informational only. Used for the quantity stat and the Summary top items by quantity.
- SavedName: id, name, last used amount (nullable), use count, last used at.
- Currency is Indonesian Rupiah only. Money is stored as Long (whole rupiah, no decimals). Display as "Rp 25.000" (dot as thousand separator) using one shared formatter.

## Features

Build in this order, one at a time, each must work before the next:

1. Home: date range filter (From/To), total obtained, sales list, grand total, Add Sale, Export, Reload.
2. Add/Edit Sale with name autocomplete from SavedName. Picking a saved name fills the last price. Saving a sale upserts the name.
3. Delete and edit sale, with undo snackbar on delete.
4. Export to .xlsx for the filtered range: header row, one row per sale, grand total row, number formats for date and money. Share via the Android share sheet, no storage permission.
5. Manage saved names: rename, delete, merge duplicates.
6. Import from seller centre export (.xlsx or .csv) using the system file picker. Show a preview and the column mapping before saving. Skip rows whose order id already exists.
7. Summary screen: per day totals, top items by quantity and by revenue.
8. Backup and restore the database to a JSON file via the file picker.

Do not add features outside this list without being asked.

## Code rules

- Do NOT write descriptive comments in code. Code must read clearly by itself. If something needs explaining, say it in the chat reply.
- Smallest complete solution. Check what already exists in the codebase first, then platform and stdlib, then installed dependencies, only then write new code.
- No extra abstractions, options, or layers that were not asked for. No repository/use-case layers unless the code actually needs them.
- Finish every part a change touches: callers, tests, fixtures, strings.
- Bug fix: find all callers, fix the root cause once in the shared code.
- Do not cut validation on user input and imported files, error handling that prevents data loss, or accessibility (content descriptions, touch targets 48dp minimum).
- All user-facing strings in `strings.xml`. Default language English.
- Add one small unit test for non-trivial logic (import parsing, totals, duplicate detection).
- Never log or hard-code secrets.

## UI

- Follow DESIGN.md. If DESIGN.md and this file conflict on UI, DESIGN.md wins. On everything else, this file wins.
- Respect system dark/light theme and dynamic color.
- Lists use `LazyColumn` with stable keys. Keep screens usable on small phone widths.

## Workflow

- Read the related code and list every place affected before editing.
- Small focused commits with short messages.
- Finish each reply with 1-2 lines: what was skipped or not verified, and any risk the owner should know.

