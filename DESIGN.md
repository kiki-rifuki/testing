# DESIGN.md - Seller Track

Android app (Jetpack Compose, Material 3 Expressive) for recording sales. This document contains the mandatory UI rules. If it conflicts with framework defaults or habits, follow this document.

## 1. Problems in the current design (must be fixed)

1. The "Add Sale" FAB covers the Reload button. Actions overlap each other.
2. Five blocks use different colors and shadows (gray, light purple, gray, another purple). There is no color rule.
3. The date card is too tall for its content and has a lot of empty space.
4. Total Obtained and Grand Total are duplicated and placed far apart, so they look redundant.
5. The bottom buttons (Export, Reload) and the FAB are all actions, but it is unclear which one is primary.
6. There is no top app bar, so no title and no context.
7. Status bar icons are white on a light background and unreadable (edge-to-edge is not set up correctly).
8. Elevation shadows are used on every card. Use tonal color separation instead.
9. The empty state is a small line of text in the middle of a huge gray block.

## 2. Principles

- One primary action per screen: Add Sale.
- Connected corner shapes: neighboring elements belong to one group (see section 4).
- Separate surfaces with tonal color, not shadows. No `elevation` on cards. The FAB keeps its default.
- Money amounts are the stars of the screen: large, bold, easy to read.
- Dense but airy: consistent spacing, no giant empty areas.

## 3. Theme and color

- Material 3 Expressive with dynamic color enabled. Fallback seed: the purple currently in use.
- Never hardcode hex values. Always use `MaterialTheme.colorScheme.<role>` together with its matching `on...` role.

| Element | Container | Content |
|---|---|---|
| Screen background | `surface` | `onSurface` |
| Main summary card (Total Obtained) | `primaryContainer` | `onPrimaryContainer` |
| Second summary card (Grand Total) | `secondaryContainer` | `onSecondaryContainer` |
| Date filter | `surfaceContainerHighest` | `onSurface` |
| Sale list item | `surfaceContainer` | `onSurface`, details `onSurfaceVariant` |
| Add Sale FAB | `primary` | `onPrimary` |
| Top bar action icons | transparent | `onSurfaceVariant` |
| Delete / warning | `errorContainer` | `onErrorContainer` |

Status bar and navigation bar: edge-to-edge (`enableEdgeToEdge()`), dark icons on the light theme and light icons on the dark theme. Content must respect `WindowInsets` (nothing hidden under the status bar).

## 4. Shape and connected groups

- Standalone element: fully rounded for its size (28dp for cards, pill for buttons).
- Neighboring elements in one group: outer group corners 32dp, corners that touch a neighbor 8dp, gap between elements 4dp.
- Applies to: the two summary cards, the two date fields, and the sale list items.
- First list item: top corners 32dp, bottom corners 8dp. Middle items: all corners 8dp. Last item: top corners 8dp, bottom corners 32dp. A single item: all corners 32dp.

## 5. Typography

- Font: Material 3 Expressive default (emphasized style), bold for titles and numbers.
- Top app bar title: `titleLarge`, bold.
- Hero total amount: `displaySmall`, bold.
- Grand Total amount: `headlineMedium`, bold.
- Card labels: `labelLarge`.
- Sale item name: `titleMedium`, bold. Details (date, qty): `bodyMedium`, `onSurfaceVariant`.
- Money uses tabular figures (`fontFeatureSettings = "tnum"`) and the format `Rp 1.250.000` (id-ID locale).

## 6. Home layout

Top to bottom, 16dp horizontal margin, 16dp between groups.

```
+------------------------------------+
| Seller Track         [export][refresh] |  top app bar
+------------------------------------+
| [ From: 21 Nov ][ To: 21 Dec ]     |  filter group (2 connected fields)
+------------------------------------+
| TOTAL OBTAINED                     |  summary group
| Rp 0                  (hero)       |  - card 1 large (primaryContainer)
| Grand Total    Rp 0                |  - card 2 small (secondaryContainer)
+------------------------------------+
| Sales                              |  section title
| [ item ]                           |  connected list group
| [ item ]                           |
|                                    |
|                     [+ Add Sale]   |  Extended FAB, bottom end
+------------------------------------+
```

Rules:

- Top app bar: title "Seller Track". Actions on the right: Export (share) icon and Refresh icon. The bottom Export and Reload buttons are removed.
- Date filter: two fields in one group, 56dp high, tap opens a `DatePickerDialog`. Add one row of `FilterChip`s for quick ranges: 7 days, 30 days, This month.
- Summary: Total Obtained is the hero card. Grand Total is a shorter second card attached to the same group. If the two values turn out to mean the same thing, remove one.
- List: `LazyColumn` with bottom `contentPadding` of at least 88dp plus the navigation inset, so the last item is never covered by the FAB.
- Group the list by date with small date headers (`labelLarge`).
- FAB: `ExtendedFloatingActionButton` "Add Sale" with a plus icon. It collapses to icon-only while the list scrolls down. It must never cover other elements.

## 7. Components

Sale item (min height 72dp, full-row tap target):

- Left: item name (`titleMedium`, bold) with date and qty below (`bodyMedium`).
- Right: amount (`titleMedium`, tabular).
- Swipe left to delete (swipe-to-dismiss, `errorContainer` background), with a Snackbar offering Undo.

Empty state (replaces the big empty gray block):

- 64dp icon, title "No sales yet", one short line of text, and a tonal "Add Sale" button.
- Centered in the list area, without a large card around it.

Add Sale: `ModalBottomSheet` containing the form (item name, qty, price, date) and a `primary` Save button. Fields and buttons are arranged as connected groups.

## 8. Motion

- Total amount changes: short count animation (`animateIntAsState`).
- New list item: the built-in `animateItem()` of LazyColumn.
- Show the M3 Expressive LoadingIndicator while Refresh or Export runs, replacing that action's icon.
- Use the default M3 Expressive springs. No long manual durations.

## 9. Accessibility

- Minimum touch target 48dp.
- Every icon has a `contentDescription`. Decorative icons use `null`.
- Use the correct `on...` pair for text contrast. Never mix roles.
- Support large font scale: text must not be clipped, cards may grow.
- Amounts are read in full, for example "Rp 1.250.000".

## 10. Code rules

- Structure: Screen (collects state from the ViewModel), then Content (stateless), then small components. One `UiState` per screen, events go up through lambdas.
- Build the connected-group component once (for example `ConnectedGroup`) and reuse it. Do not compute corner radii by hand on each screen.
- Use the built-in `Icons.Rounded`, never emoji.
- No hardcoded colors, sizes, or strings in composables. Colors come from `colorScheme`, strings from resources.
- No descriptive comments inside the code.

## 11. Build order

1. Set up the theme (dynamic color, shapes, typography) and `ConnectedGroup`.
2. Home: top app bar, filter, summary, list, FAB, empty state.
3. Add Sale bottom sheet.
4. Motion and accessibility.

Do one step per session and list the files to be changed before coding.

