# TEST_PLAN.md — Shahn Bill Reminders (Track 6, Test Lead: Hossam)

Run all tests: `mvn test` (from the folder with `pom.xml`). Every test in `ReminderServiceTest` uses a **fixed Clock**
(Sunday 2026-12-20, Cairo) and a **Notifier lambda** that records messages in a list. No `System.out` scraping, no bare `LocalDate.now()`.

## 1. Decision rules (README "Deciding a bill")

| Rule | What it proves | Test (class `ReminderServiceTest`) | Data |
|---|---|---|---|
| 1 Paid | paid on or before the fee date | `paidBillIsPaid` | hand-built B-1003 |
| 2 PaidLate | paid after the fee date, with the biller's fee | `paidAfterTheFeeDateIsPaidLateWithTheBillersFee` | B-1004 (fee 10.00 EGP) |
| 3 Skipped: opted out | reason `opted out` | `skippedWhenTheCustomerOptedOut` | B-1007 |
| 3 Skipped: no phone | reason `no phone` | `skippedWhenTheCustomerHasNoPhone` | B-1008 |
| 3 Skipped: unknown | reason `unknown customer` | `skippedWhenTheCustomerIsUnknown` | B-1023 |
| 4 Overdue | days late since the **due date** + fee | `overdueBillHasDaysLateSinceTheDueDateAndTheFee` | B-1001 (5 days, 30.00 EGP) |
| 5 DueSoon | fee date exactly tonight, 0 days left | `dueSoonWithZeroDaysLeftWhenTheFeeDateIsExactlyTonight` | B-1009 |
| 6 NotDue | fee date far away | `notDueWhenTheFeeDateIsFarAway` | B-1013 |
| Rule order | payment is checked **before** the opt-out | `aPaymentIsCheckedBeforeTheOptOut` | B-1020 |

## 2. Date boundaries (INTERNET has 0 grace days, so fee date = due date)

| Fee date | Expected | Test |
|---|---|---|
| tonight - 1 (12-19) | Overdue, 1 day late | `feeDateYesterdayIsOverdueByOneDay` |
| tonight (12-20) | DueSoon, 0 days left | `dueSoonWithZeroDaysLeftWhenTheFeeDateIsExactlyTonight` |
| tonight + 3 (12-23) | DueSoon, 3 days left | `feeDateThreeDaysAwayIsStillDueSoon` |
| tonight + 4 (12-24) | NotDue | `feeDateFourDaysAwayIsNotDue` |

## 3. Billers (grace days and late fee, all five)

| Biller | Grace | Fee | Test |
|---|---|---|---|
| ELECTRICITY / WATER / GAS / INTERNET / MOBILE | 3 / 5 / 3 / 0 / 0 | 30 / 15 / 20 / 25 / 10 EGP | `everyBillerHonoursItsOwnGraceDaysAndLateFee` (paid on the fee date = Paid, one day later = PaidLate with the fee) |

## 4. Loading, rejected lines and the whole data set

| What | Test |
|---|---|
| 26 lines read; line 14 (`ELECTRICTY`) and line 23 (amount) rejected with line numbers; the other 24 loaded | `brokenBillLinesAreRejectedWithTheirLineNumbersAndTheBatchGoesOn` |
| Outcome counts for the real data (rules only): Paid 5, Paid late 3, Due soon 5, Overdue 4, Skipped 3, Not due 4; late fees 150.00 EGP | `everyLoadedBillEndsInTheExpectedOutcomeAndTheLateFeesAdd` |

After Part 4, B-1014 (Overdue, 25.00 EGP) and B-1015 (DueSoon) become Paid, which gives the report's
Paid 7 · Due soon 4 · Overdue 3 and Late fees 125.00 EGP.

## 5. Messages (exact text)

| Message | Test |
|---|---|
| Overdue, B-1001 (Mostafa): `... is 5 days late. A late fee of 30.00 EGP applies. Pay in the Shahn app today.` | `overdueMessageForMostafaIsExact` |
| DueSoon, B-1009: `is due today`, `Pay by 2026-12-20 ...` | `dueSoonMessageSaysDueToday` |

## 6. Part 4: parallel biller checks

| What | Test |
|---|---|
| 9 checks run (4 Overdue + 5 DueSoon); B-1014 and B-1015 become `Paid` with channel `BRANCH` | `nineBillerChecksTurnTheTwoBranchPaymentsIntoPaid` |
| Results keep the original bill order; total time under 1000 ms (one by one: about 1800 ms) | `parallelChecksKeepTheBillOrderAndFinishWellUnderASecond` |

## 7. Full batch and stretch integration (`ReminderServiceTest`)

| What | Test |
|---|---|
| Full night report on `data/`: header, 4 lines, rejected lines, 7 sent SMS (incl. B-1001 & B-1009, excluding B-1014/B-1015/skipped), and biller checks under 1000 ms | `fullNightReportOnRealDataMatchesSelfChecksLineByLine` |
| Quiet hours (22:00–08:00 Cairo) defers 7 reminders at 23:30 and sends 7 at 09:00 | `quietHoursDefersRemindersForMorningAndSendsOutsideQuietHours` |
| `ReminderService.message(...)` throws `IllegalArgumentException` for non-remindable outcomes | `messageRejectsNonRemindableOutcome` |

## 8. Mutation check (break a rule on purpose, a test must turn red, then revert)

| # | Mutation (temporary) | Tests that turned red |
|---|---|---|
| M1 | check the opt-out **before** the payment | `aPaymentIsCheckedBeforeTheOptOut`, `everyLoadedBillEndsInTheExpectedOutcomeAndTheLateFeesAdd` |
| M2 | ELECTRICITY grace days 3 -> 2 | `everyBillerHonoursItsOwnGraceDaysAndLateFee` |
| M3 | DueSoon window `<= 3` -> `< 3` | `feeDateThreeDaysAwayIsStillDueSoon` |
| M4 | days late counted from the fee date instead of the due date | `overdueBillHasDaysLateSinceTheDueDateAndTheFee`, `overdueMessageForMostafaIsExact` |
| M5 | WATER late fee 15.00 -> 10.00 EGP | `everyBillerHonoursItsOwnGraceDaysAndLateFee`, `everyLoadedBillEndsInTheExpectedOutcomeAndTheLateFeesAdd` |

Finding: the first run of M2 turned **no** test red (a gap), so `everyBillerHonoursItsOwnGraceDaysAndLateFee` was added and M2 was repeated.
Every mutation was reverted afterwards. Evidence: screenshot `docs/mutation_red.png` (M3 run with `mvn test`).

## 9. Merge gate (before every PR is merged into `main`)

1. `mvn test` is green on the PR branch.
2. No `default` branch in any `switch` over `BillOutcome`.
3. No bare `LocalDate.now()` (always `LocalDate.now(clock)`).
4. No `double` for money (always `long` piastres).
5. The author added tests for their own classes, and one teammate reviewed the PR.
