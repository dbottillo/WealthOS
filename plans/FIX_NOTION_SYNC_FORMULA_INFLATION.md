# Fix Notion Sync Formula Inflation & Restore Accurate Spending Totals

## Overview
When syncing from Notion, aggregate formula properties (such as "Out", "Money Out", "Total Spending", "Needs", "Wants", etc.) were parsed as numbers and categorized as `WANT` entries due to a missing case-insensitive blacklist and explicit parsing of Notion `formula` properties in `NotionMigrationService.kt`. This caused monthly Wants and Outgoings to balloon 4-5x.

## Implementation Steps

### 1. Update `NotionMigrationService.kt`
- [x] Restrict amount parsing strictly to `type == "number"` (ignoring `formula`, `rollup`, etc.).
- [x] Make `summaryColumns` case-insensitive using `lowercase().trim()`.
- [x] Expand `summaryColumns` to include:
  - `"name"`, `"period"`, `"created time"`, `"created_time"`
  - `"money in"`, `"money out"`, `"in"`, `"out"`
  - `"balance"`, `"spending"`, `"total spending"`, `"total outgoings"`, `"total"`
  - `"needs"`, `"total needs"`, `"wants"`, `"total wants"`, `"savings"`, `"total savings"`, `"save"`
  - `"diff"`, `"net"`
  - Any column starting with `"%"`.

### 2. Add Orphaned Category Cleanup
- [x] Add a cleanup method in `SpendingPeriodRepository` to delete categories in `categories` that have no corresponding entries in `period_entries`.
- [x] Invoke this cleanup after saving entries during migration, or clean up known spurious categories.

### 3. Verification & Testing
- [x] Run backend integration & shared unit tests (`./gradlew :common:jvmTest :server:test`).
- [x] Re-run Notion migration locally via `POST /api/migrate`.
- [x] Verify database numbers:
  - June '26 Wants is ~£3,199 (Out: ~£6,390).
  - Aug '26 Wants is ~£12,665 (Out: ~£16,553).
  - Sept '26 Out is ~£5,000 (not £25,350).

### 4. Deployment
- [ ] Review diffs with git/gh.
- [ ] Commit and push to main.
- [ ] Update production home server container.
