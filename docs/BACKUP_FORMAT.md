# Backup file format

Settings › *Export backup (JSON)* writes everything the app knows (guest or signed in) as one UTF-8 JSON file. The same format is
the guest mode's own data file, so a backup can be read, checked or converted with any JSON tool, and restored
on another phone in either mode. This page describes schema version **26**; the source of truth is
[`BackupDocument.kt`](../app/src/main/java/com/joaoeoneves/fintrack/data/backup/BackupDocument.kt) and the
records in [`data/local/`](../app/src/main/java/com/joaoeoneves/fintrack/data/local/).

## Conventions

- **Money** is always an integer number of cents (`amountCents: 1250` is 12.50 in the app's currency).
- **Instants** (`date` of expenses and income, `exportedAt`) are ISO-8601 UTC strings, e.g.
  `"2026-11-30T12:00:00Z"`.
- **Calendar dates** are `yyyy-MM-dd`, **months** `yyyy-MM`; `monthOfYear` is 1..12.
- **Enums** are their names as strings (`"SPENDING"`, `"MONTHLY"`).
- Fields with a default may be left out; unknown fields are ignored on restore.

## Top level

| Field | Type | Notes |
|---|---|---|
| `format` | string | Always `"fintrack-backup"`; anything else is refused. |
| `schemaVersion` | int | 26 today. Older files are upgraded on restore; a newer one is refused. |
| `exportedAt` | instant | When the file was written. |
| `appVersion` | string? | The app version that wrote it. |
| `preferences` | object? | `theme` (`SYSTEM`/`LIGHT`/`DARK`) and `language` (`SYSTEM`/`ENGLISH`/`PORTUGUESE`). |
| `expenses` | list | See below. |
| `income` | list | Received income records. |
| `categories` | list | User categories, plus changes to the built-in ones (same id as the built-in). |
| `categoryGroups` | list | Named groups of categories. |
| `plannedIncome` | list | Expected income lines (salary, meal allowance, extras, your own lines). |
| `recurring` | list | Recurring bills. |
| `monthSettings` | list | Days off per month. |
| `salaryProfile` | object? | The salary profile the managed income lines come from. |
| `automation` | object? | `lineThrough`: income line id → last month (`yyyy-MM`) recorded automatically. |
| `dismissedRecurringSuggestions` | list of strings | Names of "Make it recurring?" suggestions you dismissed. |

## Records

**Expense**: `id`, `name`, `amountCents` (> 0), `categoryId`, `date` (instant), `note`, `isRefund` (a refund, which
lowers spending), `refundOf` (id of the expense it refunds), `awaitingRefund`, `paidWithMealCard`, `splitId` (shared
by the parts of one split expense), `needsReview` (recorded automatically, not confirmed yet).

**Income**: `id`, `source`, `amountCents` (> 0), `date` (instant), `note`, `needsReview`. Income recorded on pay
day from an income line has the id `pay_<lineId>_<yyyyMM>`.

**Category**: `id` (built-ins: `TRANSFER`, `INVESTMENTS`, `SHOPPING`, `FOOD`, `RECURRING`; others generated), `name`
(null on a built-in means its translated default), `iconKey`, `colorKey`, `kind` (`SPENDING` or `SAVING`;
saving categories count as invested, not spent), `order`, `archived`, `groupId`, `mealCardByDefault`.

**Category group**: `id`, `name`, `order`.

**Planned income line**: `id`, `label`, `amountCents`, `order`, `basis` (`FIXED` or `PER_WORKING_DAY`, where the
amount is per day), `frequency` (`MONTHLY`, `YEARLY` with `monthOfYear`, or `ONCE` with `yearMonth`), `skipMonths`,
`managedKey` (set on the lines generated from the salary profile), `autoRecord`, `payDay` (null = last working
day), `payDayEarlierIfClosed`, `startMonth`, `versions` (amount changes: `{ "from": "yyyy-MM", "amountCents": … }`,
at most 12).

**Recurring bill**: `id`, `type` (`EXPENSE`), `name`, `amountCents`, `categoryId`, `note`, `frequency` (`MONTHLY` or
`YEARLY` with `monthOfYear`), `dayOfMonth`, `startDate`, `endDate`, `handledThrough` (last occurrence recorded or
skipped), `active`, `skipped` (occurrence dates), `pausedAt`.

**Month settings**: `month` (`yyyy-MM`), `vacationDays`, `otherDays`.

**Salary profile**: `inputMode` (`GROSS` or `NET`), then the gross or net amounts and rates (rates are integers in
parts per million: 110000 = 11 %), subsidy months, `mealRatePerDayCents`, `vacationDaysPerYear`, `sector`,
`mealPayment`, `raiseInFebruary` and up to 10 `extras` (bonuses and similar: `id`, `name`, `amountType`, `amount`,
`months`, `deductions`, `feePpm`, `amountScope`). See
[`SalaryProfileRecords.kt`](../app/src/main/java/com/joaoeoneves/fintrack/data/local/SalaryProfileRecords.kt) for
every field.

## Example

```json
{
  "format": "fintrack-backup",
  "schemaVersion": 26,
  "exportedAt": "2026-11-30T12:00:00Z",
  "expenses": [
    { "id": "e1", "name": "Groceries", "amountCents": 4520, "categoryId": "FOOD", "date": "2026-11-29T18:10:00Z" }
  ],
  "income": [
    { "id": "i1", "source": "Salary", "amountCents": 150000, "date": "2026-11-27T12:00:00Z" }
  ],
  "monthSettings": [ { "month": "2026-12", "vacationDays": 5 } ]
}
```

Restoring replaces the data of the mode you are in after a confirmation; the app checks every record and skips
the ones it cannot use, telling you how many.
