# راتبي (my payslip) — what the Flutter screen does, and how the Kotlin screen matches it

> **Status:** built. `ui/screens/PayslipScreen.kt`, `domain/Payslip.kt`, the repository reads in
> `GsRepository.loadPayroll`, and tests in `PayslipTest.kt`. This file is kept as the specification the
> screen was written against; section I of `parity-checklist.md` records what was built and the two
> deliberate differences (a locked month reads `payroll_locks` best-effort, and a month whose reads
> failed prints no net).

Read from `lib/screens/my_payslip_screen.dart` (239 lines) and `lib/data/app_repository.dart`.
Nothing here is a guess; it is what the live app renders for a technician today.

## The formula (محمد's approved order)
الأساسي − قيمة الغيابات − المصاريف − الجزاءات + الورديات الإضافية = الصافي المستحق

Lines, in this order, with these exact labels:
1. «الراتب الأساسي» — amount, no sign.
2. «أيام غير مدفوعة» — shown only when `unpaidInt > 0`, sign «−», sub «N يوم» where N = (30 − payable).clamp(0,30).
3. «قيمة الغيابات» — sign «−», sub «$absent يوم × $money(base/30) ج.م».
4. «المصاريف» — sign «−», sub «سلف ومصاريف معتمدة».
5. «الجزاءات» — sign «−».
6. «الورديات الإضافية» — sign «+», sub «$extraCount وردية».
7. «الصافي المستحق» — 30sp number, then « ج.م» in muted 12sp.

Each money value is rounded to an int, and `unpaidInt` is computed as the remainder
`base − absent − advances − penalties + extra − net` so the printed lines add up to the printed net exactly.

## Rules that are easy to get wrong
- A fixed-salary role (`AppRepository.fixedSalaryRole(role)`) shows **no** absence deduction and payable days = 30,
  whatever his attendance rows say, because that is the net actually paid.
- Locked month (`payLocks['<employeeId>|<month>']`): every number comes from the lock snapshot
  (`lockedVal(employee, month, field, fallback)`), and a green «الشهر مقفول» badge with a lock icon appears next to the net.
- Month comes from the **server** clock (`nowServer()`), never the phone. The two arrows move one month at a time;
  forward is disabled on the current month.
- Ops can hide a salary from an account: the screen shows «إدارة التشغيل أخفت الراتب عن حسابك» instead of numbers.
- Offline: the screen still opens with the numbers stored on the phone and shows an amber pill
  «أرقام محفوظة على الجهاز — آخر تحديث من السيرفر مش متاح». A payslip from cache must never look current.
- If the month has no approved pricing rules: red note «لا توجد قواعد معتمدة لهذا الشهر».
- Money format: thousands separators, digits rendered LTR, « ج.م» after the number.

## What the Kotlin side needed (all of it is now in place)
Repository functions to port (all in `app_repository.dart`, shared with payroll screens):
`refreshSalaryData(month)`, `dueFor(employee, month)`, `lockedVal(employee, month, field, fallback)`,
`absentDays`, `advancesTotal`, `penaltiesAll`, `extraShiftCount`, `extraAmount`, `extraPerShift`,
`payableDays`, `monthRulesUnpriced(month)`, `fixedSalaryRole(role)`.
Then a `PayslipScreen.kt` with the line list above, month arrows, lock badge and the two notes.
This is a payroll engine, not a form: it is the biggest single piece left and it must be ported rule for rule.

## The algorithm, rule for rule (from app_repository.dart + payroll_lock.dart)
```
dailyWage(e)          = e.baseSalary / 30                  // a month is always 30 days
payableDays(emp, m)   = fixedSalaryRole ? 30 : (30 - inactiveDaysIn(emp, m)).clamp(0, 30)
absentDays(emp, m)    = attendanceExempt ? 0 : absentDates(emp, m).length   // never counts today
penaltiesAll(e, m)    = penaltiesTotal(e, m) + ruleDeductions(e, m)         // approved penalties + lateness rules
ruleDeductions(e, m)  = sum of lateDeductions(e, m).amount
extraPerShift(e)      = extraFixed[e.id] ?? (extraRates[e.id] ?? 1.0) * dailyWage(e)
extraAmount(e, m)     = sum over extraShifts in m of  count * (amount ?: extraPerShift(e))
advancesTotal(emp, m) = sum of deductions in m of amount                     // advance and expense both
dueFor(e, m)          = payLocks["e.id|m"]?.net ?: liveDue(e, m)
liveDue(e, m)         = fixedSalaryRole
                          ? base - advances - penalties + extras
                          : dailyWage * (payableDays - absentDays).clamp(0, 30) - advances - penalties + extras
```
- `fixedSalaryRole` is the storekeeper role only. Technicians use the attendance formula.
- The absence attendance-rule amount (`absenceRuleInfo`) is **display only**: absence is already deducted once
  as a day of basic, so subtracting the rule again would double-charge it.
- A penalty is subtracted only after it is approved; a pending one is not part of the net.
- `lateData(e, m)` = the month is locked and `liveDue - lock.net` is more than 0.5 away (an ops-only warning).

## Where the numbers come from (same server, no new calls)
- `loadMonthRules(m)` — the lateness tiers in force for that month.
- `_loadEmployeeExtras()` — `employee_pay`: basic salary, extra-shift rate and fixed shift price per employee.
- `_reloadChain()` — `chain_requests`: approved deductions (advance/expense) and extra shifts.
- `_reloadRecords(force: true)` — penalties (records-backed, not read anywhere else).
- Attendance for the current month via the usual month read; for an older month:
  `attendance?select=employee_id,site_id,day,at,via_gps,accuracy_m,point_name&day=gte.<m>-01&day=lte.<m>-<dim>&order=day.desc,at.desc&limit=1000&offset=N`
  paged 1000 at a time, and a failed page is a failed read, not an empty month.
- `payroll_locks?select=emp_id,month,net,snapshot,locked_at`.

## Guards that must survive the port
- A month only counts as loaded when every page of every input came back (`salaryInputsOk`, `salaryMonthsLoaded`).
  A month with no attendance rows is a real answer; a month whose read failed is not, and it must never print 0.
- A failure in any input read does not crash the screen: it falls back to the numbers on the phone and shows the
  amber "stored on the device" pill.

## What is already in Kotlin (done, tested, not wired to a screen yet)
- `domain/Payroll.kt` — the formula: `dailyWage`, `liveDue`, `dueFor`, `lines` (the printed rows, with the
  unpaid remainder derived last so the rows add up to the net), and `absentDates` (never counts today,
  never counts a future month, skips the day off and attended days).
- `domain/PayrollMonth.kt` — the month sums from the server rows: advances (advance **and** expense),
  approved penalties, extra shifts priced by the frozen amount with the current rule as fallback,
  the per-shift price (fixed wins over multiplier, missing multiplier = 1), and the lock lookup.
- `app/src/test/.../PayrollFormulaTest.kt` and `PayrollMonthTest.kt` — 15 tests over the two files.

## What was missing before a payslip could print a net (now done)
1. Lateness: the arithmetic is ported (`domain/Lateness.kt`, tested: grace, midnight wrap, proxy
   exemption, tier bounds, minute cap, all five rule modes). What is still missing is the server read
   of the month's version, `attend_rules_for {p_month}` → `{found, rules}`, and the per-day shift
   resolution (`shiftFor`: day override, then employee, then site, then his registered shift) that
   supplies each day's start and grace. Until both are in, `penalties` is **not** the full figure and
   no net may be printed.
2. `isActiveDay` (work_start, leave gaps, suspension) inside the absence calculation. Today the Kotlin
   `absentDates` treats every day as active, which would over-count absence for a mid-month joiner.
3. The repository reads: `employee_pay?select=emp_id,base_salary,extra_mult,extra_fixed`,
   `deductions?select=id,employee_id,kind,amount,day,approved_by,voided_at&order=day.desc`,
   `extra_shifts?select=id,employee_id,day,count,registered_by,amount&order=day.desc`,
   `payroll_locks?select=emp_id,month,net,snapshot,locked_at`, plus `records` kind=penalty (approved/done only).
4. The screen (`راتبي`), with the month arrows, the lock badge and the two notes.
