# Architecture

## Overview

Crom Fortune is a modular Android application for tracking assets, transactions,
portfolio history, market data, and recommendations. The project uses Kotlin,
Gradle convention plugins, Jetpack Compose, coroutines, Room/DataStore, and
serialization where appropriate.

## Current Gradle module structure

The tree shows existing Gradle project paths, not dependencies.

```text
crom-fortune
|-- :app
|-- :feature
|   `-- :settings
|-- :core
|   |-- :ui
|   |-- :database
|   `-- :data
|-- :data
|   |-- :portfolio
|   |-- :notifications
|   |-- :marketdata
|   `-- :preferences
|-- :algorithm
|   |-- :algorithmApi
|   |-- :algorithmCore
|   `-- :cromFortuneV1
|-- :domain
`-- build-logic (included build)
    `-- :convention
```

| Gradle project | Responsibility |
| --- | --- |
| `:app` | Android entry points, navigation, screens, view models, and app wiring |
| `:feature:settings` | Settings UI and callbacks for app-specific actions |
| `:core:ui` | Shared Compose components and presentation helpers |
| `:data:portfolio` | Portfolio selection, transactions, splits, notes repositories, and broker CSV importers; depends on `:core:database`, `:domain`, and notification/market-data APIs where repository composition requires them |
| `:core:database` | Shared Room database, entities, DAOs, and migrations |
| `:data:preferences` | Extracted refresh, mute, and theme preference repositories; depends on `:core:database` |
| `:data:notifications` | Extracted notification repository implementation and tests; depends on `:core:database` and `:domain` |
| `:domain` | Platform-independent models and contracts for assets, transactions, and portfolios |
| `:algorithm:algorithmApi` | Recommendation contracts and shared types |
| `:algorithm:algorithmCore` | Shared recommendation logic |
| `:algorithm:cromFortuneV1` | Android library implementing the current recommendation algorithm |

**Build tooling:** The root [Gradle settings](settings.gradle.kts) include
[`build-logic`](build-logic/settings.gradle.kts) as a separate Gradle build. Its
`convention` project supplies shared plugins; it is not an app library dependency.

## Target Gradle module structure

This is the proposed end state. New modules are introduced one at a time.

```text
crom-fortune
|-- :app
|-- :feature
|   |-- :home
|   |-- :dashboard
|   |-- :transactions
|   |-- :notifications
|   `-- :settings
|-- :data
|   |-- :portfolio
|   |-- :marketdata
|   |-- :notifications
|   `-- :preferences
|-- :core
|   |-- :ui
|   `-- :database
|-- :algorithm
|   |-- :algorithmApi
|   |-- :algorithmCore
|   `-- :cromFortuneV1
|-- :domain
`-- build-logic (included build)
    `-- :convention
```

- **Feature modules** own screens, view models, UI state, and feature resources.
  They use `:core:ui`, domain contracts, and only the data APIs they need. They
  do not depend on `:app` or on other feature modules.
- **Data modules** own repositories and data sources for a capability, not for
  a particular screen. `:data:portfolio` owns portfolio selection, transactions,
  splits, notes, and broker CSV import; `:data:marketdata` owns prices, FX rates,
  and provider clients; `:data:notifications` owns notification records;
  `:data:preferences` owns presentation and refresh settings.
- **Shared foundations** contain reusable UI in `:core:ui` and the existing
  Room database, entities, DAOs, and migrations in `:core:database`. Data
  modules can depend on the database, but features must not access DAOs
  directly. Keep `:domain` independent of Android and storage APIs.
- **App** owns entry points, navigation and cross-feature actions, dependency
  wiring, file picking, and Android integration such as WorkManager scheduling
  and posting system notifications. Keep the algorithm modules unchanged.

Prefer existing domain contracts for shared data access. If an operation needs
more than one data capability, compose those APIs at the caller instead of
introducing a cycle between data modules.

## Migration plan

1. **Establish the baseline.** Map repository consumers, screen dependencies,
   and tests. Record the existing Room database name, schema and migration
   behavior, plus preference store names. Run the existing tests and debug build.
2. **Extract data capabilities.** The notifications data capability remains in `:data:notifications`.
   The first feature slice, `:feature:notifications`, now owns notification UI, view model,
   factory, resources, and tests. It depends only on `:data:notifications`, `:domain`, and
   `:core:ui`; navigation registration and cross-feature callbacks remain in `:app`.
   
3. **Extract data capabilities.** The first slice, `:data:preferences`, is now
   present and owns refresh, mute, and theme preference code. The shared Room
   infrastructure has now been moved to `:core:database` without changing the
   database name, schema, migrations, or package names. `:data:preferences`
   depends directly on `:core:database`, and `:data:portfolio` now owns portfolio selection, transaction/order/split and event
   repositories, notes, broker CSV importers, balance validation, and their tests.
   Notifications and market data remain in dedicated modules. The former
   `:core:data` module was removed after its remaining sources and consumers were
   migrated.
3. **Extract features.** The first feature slice, `:feature:notifications`, is
   now extracted and verified. It owns notification UI, view model, factory,
   resources, and tests; `:app` retains route registration and cross-feature
   callbacks. Use `:feature:settings` as the template for the remaining Home,
   Dashboard, and Transactions extractions. Before separating the last three,
   replace their shared Home view model dependency with shared data contracts
   and feature-owned UI state. Keep route registration and cross-feature
   navigation in `:app`.
4. **Verify and clean up.** For each slice, run the affected module tests and
   `:app:assembleDebug`. Before removing the old wiring, smoke-test existing
   portfolio data, CSV import and re-import, refresh, notifications, and
   navigation. Verify an upgrade keeps stored data and preferences. Remove
   obsolete adapters and Gradle dependencies only after consumers have migrated.

## Data and transaction flow

1. Today, importers and repositories live in `:core:data`. In the target
   structure, `:data:portfolio` owns broker import and persistence.
2. Imported rows are normalized into domain models such as `AssetTransaction`.
3. Existing transactions are considered to avoid duplicate imports; importer
   warnings are returned instead of silently failing where possible.
4. Today, the app validates and persists the result through repositories. In the
   target structure, the app opens the file and hands its contents to the
   portfolio import API, which validates, persists, and returns an import report.
5. Compose screens observe repository/view-model state and render the portfolio.
6. Algorithms consume domain-level portfolio data and return recommendations.

CSV importers should be format-specific. They should not leak broker column names
or parsing details into the domain or UI modules.

## UI and navigation

- Compose is the primary UI toolkit.
- All user-visible text must be localized through Android string resources. Compose UI uses `stringResource`; non-Compose code uses `Context.getString`. Do not hardcode labels, buttons, errors, dialogs, accessibility text, or empty states in Kotlin source.
- Reusable settings and UI components belong in feature/core UI modules.
- `:app` owns application navigation and supplies callbacks for app-specific
  actions such as file picking. In the target structure, features use data APIs
  for storage rather than performing persistence themselves.
- View models own screen state and asynchronous work; composables should remain
  focused on rendering and event dispatch.
- Prefer Material components before introducing custom components.
- Put `Modifier` parameters first in composable function signatures.

## Persistence and compatibility

- Domain models define the stable shape of persisted transactions.
- Schema changes must preserve existing data through explicit migration or
  compatibility logic.
- Repository implementations hide storage details from UI and algorithms.
- Import operations should be idempotent with respect to already imported data.

## Testing and verification

- Unit tests for domain and data logic live next to their corresponding module.
- CSV importers should test valid rows, skipped statuses, malformed input,
  duplicate handling, fees, and aggregation.
- Compose screens should have focused UI tests for important visible content and
  user actions.
- Before completing a change, run the narrowest relevant module tests and a
  compile/build task for affected consumers.

## Change guidance

- Prefer small, localized changes over broad restructuring.
- Follow existing module boundaries and naming conventions.
- Add new dependencies only when an existing project abstraction cannot solve
  the problem.
- Keep external files containing personal or financial data outside source
  control; local CSV files are ignored by `.gitignore`.
