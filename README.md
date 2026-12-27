# Shahn Bill Reminders

Everything here is fictional: customers, phone numbers and bills.

## Repository & Team
GitHub: https://github.com/seif3113/shahn-reminders

| Track | Official Part | Member | Branch | Responsibility |
|---|---|---|---|---|
| Track 1 | Part 4 | Seif (Lead) | `feat/concurrency-app` | Parallel biller checks (virtual threads), `App.java`, `ReminderService.run(...)`, integration & ZIP |
| Track 2 | Part 1A | Hazem | `feat/domain` | `Biller` enum, `Bill` validation, sealed `BillOutcome` records |
| Track 3 | Part 1B + Part 2A | Mahmoud | `feat/repo-loader` | Generic `InMemoryRepository` + CSV loading & rejected bill lines |
| Track 4 | Part 2B | Hana | `feat/decision-rules` | 6-rule decision logic (`BillDecider`) using `Clock` + optional `QuietHours` |
| Track 5 | Part 2C | Abdelaziz | `feat/messages-report` | `MessageFormatter` (`switch` + text blocks) & `NightReport` |
| Track 6 | Part 3 | Hossam | `feat/tests-qa` | `TEST_PLAN.md`, 22 JUnit 5 tests in `ReminderServiceTest`, mutation check & PR `mvn test` gate |

## Run it
- IntelliJ: File > Open > the folder with pom.xml, then run `App` and the tests.
- Terminal: `mvn test` and `mvn -q compile exec:java` (arguments: data folder, run date; defaults `data` and `2026-12-20`).
- Java 21 or newer. Money is in piastres (`long`), never `double`.

## Billers
| Code in bills.csv | Display name | Grace days | Late fee |
|---|---|---|---|
| ELECTRICITY | Electricity | 3 | 30.00 EGP (3000 piastres) |
| WATER | Water | 5 | 15.00 EGP (1500 piastres) |
| GAS | Gas | 3 | 20.00 EGP (2000 piastres) |
| INTERNET | Internet | 0 | 25.00 EGP (2500 piastres) |
| MOBILE | Mobile | 0 | 10.00 EGP (1000 piastres) |

`Biller.fromCode` trims and ignores case: ` electricity ` is ELECTRICITY. Anything else (for example `ELECTRICTY`) is `Optional.empty()`.

## Deciding a bill (in this order)
Fee date = due date + the biller's grace days. Tonight = `LocalDate.now(clock)`.
1. A payment exists and was made on or before the fee date: `Paid`.
2. A payment exists and was made after the fee date: `PaidLate`, with the biller's late fee.
3. No payment, and the customer is unknown, opted out, or has no phone: `Skipped`, with the reason. No message.
4. No payment, and tonight is after the fee date: `Overdue`, with the days late (tonight minus the due date) and the late fee. Reminder.
5. No payment, and the fee date is tonight or at most 3 days away: `DueSoon`, with the days left (fee date minus tonight). Reminder.
6. Anything else: `NotDue`. No message.

Late fees in the report = the fees of every `PaidLate` and `Overdue` bill.

## Broken bill lines
A line whose biller is unknown, or whose amount is 0 or less, is not loaded. Record `bills.csv line N: reason`
(N = the line number in the file, header = line 1) and go on with the next line.

## Messages (use text blocks; %s and %d as in String.formatted)
DueSoon:
```
Shahn: your %s bill %s of %s EGP is due %s.
Pay by %s to avoid a %s EGP late fee.
```
(display name, bill id, amount, `today` / `in 1 day` / `in N days`, fee date as yyyy-MM-dd, late fee)

Overdue:
```
Shahn: your %s bill %s of %s EGP is %d days late.
A late fee of %s EGP applies. Pay in the Shahn app today.
```
(display name, bill id, amount, days late, late fee). Amounts use `NightReport.egp(...)`, for example `415.00`.

## Part 4
Before a reminder is sent, `FakeBillerGateway.isStillOpen(billId)` asks the biller whether the bill is still open (200 ms a call). A bill that is no longer open was paid at a branch today: it becomes `Paid` with channel `BRANCH` and gets no message. Run the checks in parallel with virtual threads and put the time they took in the report.

## Design Choices & Stretch Features
- **Sealed outcomes + exhaustive `switch` (no `default`):** `BillOutcome` is a `sealed interface` permitting only `Paid`, `PaidLate`, `Skipped`, `Overdue`, `DueSoon`, and `NotDue`. `MessageFormatter`, `ParallelBillerChecker`, and `ReminderService` all switch over `BillOutcome` using Java 21 **record patterns** with no `default` branch, so adding a new outcome is a compile-time check everywhere.
- **No `null` returns, no `double` for money, no bare `LocalDate.now()`:** `Biller.fromCode` and `MessageFormatter.format` return `Optional`; all money is `long` piastres; every date/time read goes through an injected `Clock` (fixed `2026-12-20` Cairo clock in `App` and tests).
- **Virtual threads timing:** 9 checks against `FakeBillerGateway` (200 ms each) take ~1800 ms sequentially and ~210–220 ms concurrently via `Executors.newVirtualThreadPerTaskExecutor()`, while preserving the original bill order by awaiting futures in input order.
- **Stretch — Quiet hours (`QuietHours`):** `ReminderService` provides a 6-arg constructor with `deferDuringQuietHours` (default `false` in the 5-arg constructor so the 2026-12-20 `00:00` Cairo self-check sends all 7 reminders). When enabled between `22:00` and `08:00` Cairo time, messages are held in `deferredReminders()` for morning delivery instead of sent immediately.
- **Stretch — Streaming bills (`BillLoader.loadBillsStreaming`):** Uses `Files.lines(...)` in a try-with-resources block to parse `bills.csv` one line at a time, holding only the current line (plus valid `Bill` records) in memory rather than buffering the entire raw file as `List<String>` via `Files.readAllLines`.

## Tests every team must have (at least 10 in total)
- each of the six outcomes, with a fixed `Clock`
- rule order: a paid bill of an opted-out customer is `Paid`
- a fee date that is exactly tonight (`DueSoon`, 0 days, "is due today")
- a broken line is rejected with its line number, and the batch goes on
- the exact text of both messages, checked through a `Notifier` lambda that records messages in a list
- the full night report for the real data in `data/`

## Screenshots & Submission Artifacts
- `docs/mvn_green_test.png` — Green `mvn test` run (`Tests run: 69, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`)
- `docs/mutation_red.png` — Mutation check evidence (M3: `<= 3` changed to `< 3`, turning boundary tests red)
- `night-report.txt` — Night report output for `2026-12-20` (`Biller checks took 220 ms`)
