# Parity checklist: Flutter 2.25.1 (build 87) -> Kotlin

The reference is the Flutter employee source that ships as `goldenshine-employee-2.25.1-87`:
92 Dart files, 28,996 lines, of which `lib/data/app_repository.dart` is 5,833 lines. That one file
holds auth, every read, the payroll arithmetic, the materials flow, Dahab and the offline queue, so
it is the document that matters most for this rewrite.

`lib/employee_build.dart` sets `kTechnicianOnly = true`: the employee binary opens for the
technician role only. Every admin, general supervisor, general manager and storekeeper screen is
compiled into the same APK but unreachable, and any other role gets
`kTechnicianOnlyMessage` and is signed out. The Kotlin app therefore only needs the technician
surface below; the rest of the 74 screen files are out of scope by decision, not by omission.

`employeeModuleKeys` in the same file lists the five home modules a technician sees:
تسجيل الحضور, طلبات الخامات, طلب مصاريف, الإبلاغ عن ماكينة معطلة, حسابي.

**Expected absent, by his own decision (11 Dec 2026, 14:16–14:19):** the materials request chain and
the broken-machine report were removed from the technician app on purpose — طلبات الخامات, طلب خامات
جديد, متابعة الطلب and الإبلاغ عن ماكينة معطلة. Ops now records materials by hand per site. Their
absence is correct, not a regression, and they are not to be restored.

## A. Technician surface, screen by screen

Status: **ported** = built against the real backend in the Kotlin scaffold, **partial** = the
screen exists but part of the Flutter behaviour is not there yet, **not started** = still Flutter only.

| # | Screen (Arabic) | Flutter file | What it does | Reads | Writes / RPCs | Native / permissions | Offline | Status |
|---|---|---|---|---|---|---|---|---|
| 1 | سبلاش وبدء التشغيل | `splash_screen.dart` | Restores the saved session, refreshes the token, loads profile, checks role | `profiles` | `register_device` | - | Opens on the last cached snapshot when there is no network | ported |
| 2 | تسجيل الدخول | `login_screen.dart` | Phone + password; phone becomes `<digits>@gs.local`; technician-only gate; device-approval gate | `profiles` | GoTrue token, `register_device` | - | Refused with a clear message | ported |
| 3 | تغيير كلمة المرور (أول دخول) | `login_screen.dart`, `change_password_screen.dart` | Forces a new password when `must_change_password` | `profiles` | GoTrue update user, `clear_must_change` | - | Needs network | ported |
| 4 | نسيت كلمة المرور | `forgot_password_screen.dart` | Request + complete a reset | `profiles` | `request_password_reset`, `complete_password_reset` | - | Needs network | ported (`ForgotPasswordScreen`, both RPCs, same messages; never run against the live server yet) |
| 5 | الرئيسية + كارت الحضور | `home_screen.dart`, `check_in_card.dart` | Greeting, check-in card, counters, five modules, bell | `sites`, `employee_sites`, `attendance`, `attend_rules_for`, `chain_requests`, `chain_requests` advances, `inbox` | `check_in_at` / `check_in` | GPS permission, fused location, mocked-position refusal | Check-in is written to the phone outbox first, sent after | ported (home + card) |
| 6 | سجل الحضور | `attendance_screen.dart` (1,604 lines), `attendance_log_screen.dart` (293) | Month view: present days, absences, lateness, extras | `attendance`, `attend_rules_for`, `extra_shifts`, `records` | - | - | Reads the cached month | **done** (month calendar, the three tabs حضور/غياب/إضافي, the present-day list with time and site, absences, weekly-off days, 12-hour times; each month loads its own attendance and the screen shows «بنقرأ حضور الشهر ده…» instead of inventing absences — B1 + B5, 12 Dec 2026) |
| 7 | طلبات الخامات (removed by his decision 11 Dec) | `materials_screen.dart`, `mat_flow.dart` | List of his material requests with their stage | `chain_requests` / materials rows, `lookups` | `mat_step`, `mat_set_qty` | camera for the delivery photo in the Flutter flow | Cached list | ported (list, arrive / not-arrived answers, add item, `site_mat_list` for the whole site) |
| 8 | طلب خامات جديد (removed by his decision 11 Dec) | `materials_request_screen.dart` | Item, quantity, site, notes | `lookups`, `sites` | `request_chain`, `mat_step` | - | Queue on the outbox | ported (title «طلب خامات», lines with quantity and unit) |
| 9 | طلب مصاريف (سلفة) | `expense_request_screen.dart`, `expense_request/` | Advance request, two-stage chain, then confirm receipt | `chain_requests`, `records` | `request_chain`, `advance_confirm_receipt`, `chain_self_cancel`, `chain_self_edit` | - | Queue on the outbox | ported (amount only, fixed «مصاريف أسبوعية» note, edit/cancel within 3 minutes, «سجل المصاريف», confirm receipt; the empty space under the record is his chosen direction B, one grey line, 12 Dec 2026) |
| 10 | بانتظار تأكيد الاستلام | `awaiting_confirm_screen.dart` | Approved advances he has not confirmed receiving | `chain_requests` | `advance_confirm_receipt` | - | Cached | ported (counted on home and in حسابي from the same rows) |
| 11 | الإبلاغ عن ماكينة معطلة (removed by his decision 11 Dec) | `v2_screens.dart` (`MrepRequestScreen`) | Machine, fault, photo, send | `machines`, `mrep_request_type` | `mrep_*` | camera, storage upload to `machines` | Queue on the outbox | ported (type, fault, optional photo, queued) |
| 12 | ورديات إضافية | `extra_shifts_screen.dart` | His extra shifts and requests | `extra_shifts`, `extra_shift_requests` | `gs_request_extra_shift` | - | Cached | ported: the extra-shift list is the third tab of سجل الحضور. Requesting a new extra shift is **not in this app by his decision** — it belongs to the admin app, for the general supervisor and the operations manager (12 Dec 2026) |
| 13 | حسابي | `my_account_screen.dart` | Profile fields, counters, change password, sign out | `profiles`, `sites` | - | - | Cached | ported |
| 14 | راتبي / كشف الحساب | `my_payslip_screen.dart` | Pay for a month: daily wage, absences, advances, penalties, extras; locked months use the server snapshot | `my_pay`, `payroll_locks`, `deductions`, `extra_shifts`, `records` (penalty), `attendance` | - | - | Cached | **done**, and since 12 Dec 2026 Gold builds the same month through the same `Payslip.counts`/`Payslip.inputs`, so the two can never quote different nets (`GoldPayslipAgreementTest`) |
| 15 | الإشعارات | `employee_notifications_screen.dart` | Inbox list, mark read | `inbox`, `notifications` | `inbox_mark_read` | POST_NOTIFICATIONS for the system notification | Cached | ported |
| 16 | ملف الموظف (ملفه هو) | `employee_file_screen.dart` | His documents and data | `profiles`, storage `employee-docs` | `save_employee_file` | file picker / camera | Cached | **ported** (`EmployeeFileScreen`): reads `get_employee_file` for his own record only, shows the national ID in full by his decision, and sets FLAG_SECURE while it is open so it cannot be screenshotted (12 Dec 2026) |
| 17 | شات الفريق | `team_chat_screen.dart` | Team channel only; private messages removed from the Kotlin client | Team-message table | `send_team_msg` | - | Requires a connection | ported (`TeamChatScreen`) |
| 18 | (removed) | — | deleted with the answer-set screen, 17 Dec 2026 | — | — | — | — |
| 19 | القائمة الجانبية | `home_screen.dart` drawer | Dark mode, sync status, sign out, call supervisor | - | - | `DIAL` intent | - | ported: the drawer is drawn in `Shell.kt` with its sections, dark mode and sign out (12 Dec 2026) |
| 20 | كارت التحديث | `v2_screens.dart` | New build available, download, install | `app_updates`, `app_settings` | `report_build` | in-app download of the published APK, then Android's own installer; no `REQUEST_INSTALL_PACKAGES`, no FileProvider | Retried later | ported (`UpdateScreen`) — 12 Dec 2026 |
| 21 | إشعارات النظام | `MainActivity.kt` (`gs/notify`), `Reminders.kt` | FCM token, channel, exact alarms, show/play | - | `register_token` | POST_NOTIFICATIONS (asked at runtime since build 95), exact alarms, FCM | - | ported: token registration, channel, `gs://notify` deep link into الإشعارات, and `Reminders` for scheduled check-in reminders; FCM delivery on a device is unproven (12 Dec 2026) |

## B. Cross-cutting behaviour that must match

| Area | Flutter behaviour | Kotlin status |
|---|---|---|
| Identity | phone -> `<digits>@gs.local`; leading 0 becomes 2, `0020` stripped | ported, unit-tested |
| Session | refresh token in secure storage; silent refresh; sign out clears cache | ported (`SessionStore`) |
| Device approval | a new phone needs `register_device` approval; until then the app refuses with a clear message | ported. Since 12 Dec 2026 `any_device` is on for every active technician, so a new phone approves itself; that was his «نفذ» to avoid an approval queue at rollout. Reversible per person |
| Role gate | non-technician is signed out with the exact Arabic message | ported |
| Server clock | offset learned from the HTTP `Date` header; more than 2 minutes of skew refuses check-in | ported (`GsClock`) |
| Offline queue | `pending_sync_v2.json`, entries `<owner>-<micros>`, atomic write, rejected entries kept with a reason | ported (`Outbox`, `outbox.json`) |
| Read cache | per-user snapshot so a cold start with no network still shows data | ported (`ReadCache`) |
| Check-in rules | accuracy <= 100 m, no mocked fix, radius + min(accuracy, 75 m), 20 s ceiling, fix age <= 30 s, day off, grace, midnight wrap, proxy never late | ported (`CheckInPolicy`), unit-tested |
| Payroll | 30-day month, daily = base / 30, today never counted, locked months from the server | ported (`PayrollMath`), unit-tested |
| Push | same Firebase project, channel `gs_main`, `register_token` | **gap, not partial**: the package has no Firebase Android app, the google-services plugin is not applied, `google-services.json` is not in the tree, and `registerPushToken` has no caller. Nothing works until a Firebase Android app exists for `com.goldenshine.employee` on his account |
| APK self-update | signature check, FileProvider install | not started |
| Look and feel | white bar with a gold line, centred Arabic title, white 22 dp cards, cream marble check-in card, Cairo font, RTL | ported (`GsTheme`, `GsBigHeader`, `GsCard`, `GsStripCard`) |

## C. Deliberately out of scope

The admin, general-supervisor, general-manager, storekeeper and payroll screens in the same Flutter
binary (`admin_screens.dart`, `gm_screens.dart`, `gs_*`, `employees_screen.dart`,
`payroll_*`, `inventory_screen.dart`, `machines_*`, `reports_screen.dart`, `permissions_screen.dart`,
`sites_screen.dart`, `lookups_screen.dart`, ...) are unreachable in the technician build
(`kTechnicianOnly`). They stay in the Flutter app. If the Kotlin app is ever extended to another
role, that is a separate scope with its own inventory.

## D. To confirm against the Flutter build before sign-off

1. The exact stage names and Arabic labels of the materials flow (`mat_step` values) and the advance
   chain (`chain_requests.stage`), so the Kotlin list renders identical wording.
2. Whether `attendance_screen.dart` shows a calendar grid or a list to a technician on his phone, and
   which of its buttons he actually sees (leave request, extra shift, manual attendance).
3. The Dahab answer set: whether it is a bundled asset or a table, and whether it must ship offline.
4. Whether the team chat uses `gs_*` tables directly or an RPC for history, and its retention rule
   (`chat_retention_screen.dart` suggests a server-side rule).
5. The update card's `app_updates` row for the employee app (`app=eq.employee`): the build number and
   whether `required` is used, because the Kotlin package is new and its `versionCode` starts at 1.

## E. Deliberate differences and blocked items (keep this honest)

1. **site_assignments is not read.** Kotlin resolves the check-in site from `employee_sites` rows
   covering today, then `profiles.site_id`. The server's `check_in` (backend/supabase_schema.sql,
   release_sql/RELEASE_checkin.sql) resolves it the same way and has no `site_assignments` path, so
   the Flutter app's extra client-side fallback could show a ready card the server then refuses.
   Kotlin sides with the server.
2. **A notification tap only marks the row read** (no screen routing yet). Flutter routes each
   `kind` to its screen (`inboxKindTarget`). Kotlin has no requests/update screens yet, so routing
   would land a technician on an empty screen; it stays unported until those screens exist. This
   line is the record that it is missing rather than forgotten.
3. **A refused outbox entry is kept on the phone** with its reason, in `<queue>.rejected` next to
   the queue, capped at the newest 50 (same limit as Flutter's `.rejected`). It leaves the queue so
   it is never retried forever, but the record stays for diagnosis.
4. **`تعديل`/`إلغاء` within 3 minutes** on an advance request are in the Kotlin expenses screen
   (`chain_self_edit` / `chain_self_cancel`), together with the request itself, the fixed
   «مصاريف أسبوعية» note, «سجل المصاريف» and the confirm-receipt step.
5. **Forgot password** is a real screen in Kotlin, not a line of text: step one calls
   `request_password_reset`, step two calls `complete_password_reset` with the 6-digit code the ops
   manager reads out, then signs in with the new password. Same RPCs and same Arabic messages.
6. **Extra shifts (ورديات إضافية) are read but there is no request screen for them.** The month's
   `extra_shifts` rows are read for راتبي, listed in the attendance log's third tab («إضافي») and
   priced in the payslip; asking for one, and `حسابي`'s «ورديات إضافية» counter, are still to port.
   The «راتبي» link now exists in حسابي (section I).
7. **`حسابي` has no «ملفي» and no «الجهاز المرتبط»** yet: neither the employee-file screen nor the
   devices screen is ported. Everything else in the Flutter card is there (name, job, site, phone
   once, shift, weekly day off, attendance and absence counts for the month, the unread count, the
   requests links, change password, notifications, sign out).

## F. Second pass over W2, W3 and p_at (10 Dec, after the zip went to Jo)

1. **W2 was half fixed the first time.** The rules loader accepted only the object shape and had no
   fallback, and the log priced every month with the rules loaded at sign-in. Now the loader accepts
   the one-row list, falls back to the live `attend_rules` rows and then this build's defaults, each
   month's version is loaded and kept (`ensureMonthRules`), and the shift for each day is resolved in
   the server's order: that day's override, then the shift named on his profile, then his own
   assignment, then the site's. `ShiftRulesTest` covers the order.
2. **W3 read the wrong shape.** `leave_gaps` is a list of `{from,to}` objects, not pairs, and every
   date column arrives as a timestamp, so the first version lost every leave gap and would have
   counted leave days as absences. Parsing moved into `ActiveDays.serviceDates` (with `day10`
   normalisation), `left_at` only counts when `left_service` is true, and a failed read now means no
   dates instead of every day counting. `ServiceDatesTest` covers all four cases.
3. **p_at was wrong, and is now fixed.** The outbox built `captured_at` with
   `GsClock.now().toInstant(ZoneOffset.UTC)`, which declares a Cairo wall clock to be UTC and moved
   every stored check-in by the zone offset. `GsClock.nowInstant()` now does a real conversion, and it
   is the only way the app turns its clock into a timestamp. `p_fix_age_ms` is clamped to
   0..30000 in `LocationFixer`, the same as Flutter, so the two apps do not differ here at all; an
   earlier version of this document claimed a difference that the code never had.

## G. Second review (Jo), what changed and how it was checked

- **B1 timestamp conversion**: fixed with `GsClock.nowInstant()`; it was the only place the app turned
  a wall clock into a timestamp (searched every `toInstant` / `ZoneOffset` use in the tree).
- **B2 approximate location**: `LocationFixer.hasPermission` now accepts COARSE as well as FINE, so a
  person who chose approximate is not refused.
- **B3 permanent denial**: the card tells a plain denial apart from a permanent one and offers
  «افتح إعدادات التطبيق», which opens this app's settings page. Messages are the Flutter strings.
- **B4 pending state**: the card now reads `attendanceWaiting`, which counts queued attendance only,
  not every queued write.
- **Fix 1 offline start**: `openFromCache` restores service dates, approved day-off swaps and the
  month's rules from the cache, and the service-dates and swaps reads now go through the cache.
- **Fix 2**: only an approved version is stored per month (a fallback is not cached, so the real
  version is picked up when it arrives); a month without a version is not priced at all; the
  versioned `grace` is read keyed by shift, then as a scalar, then from the shifts list. The shape of
  the real snapshot was not observed against the live server: the parser accepts every shape the
  Flutter reader accepts.
- **P1 one payroll formula**: `Payroll.dueFor` is canonical; `PayrollMath.dueFor` now gathers inputs
  and calls it. Nothing computes pay a second way.
- **Section 4 tiles**: settled as «سجل الحضور» / «طلب خامات», from `moduleLabel` (home_screen.dart:34-41)
  plus `canRegisterAttendance` (models.dart:40) and the render paths at :337, :515, :566. Jo read the
  module keys, not the label function.
- **Section 4 extras**: the summary shows «—» for extra shifts instead of a zero the technician could
  believe, and the third tab keeps its empty state.

## H. Third pass (Jo on 541cd98): save state, lateness display, rules keyed by id, payroll inputs, paging

- **Save state**: `attendanceWaiting` is now set when a check-in is queued and recomputed from the
  queue after every sync, so the card cannot show "saved" while the entry is still waiting.
- **The spinning button**: `busy` is reset in a `finally`, so a throw from the location fixer or the
  check-in no longer leaves the button spinning until the app restarts.
- **Lateness display**: the minutes are shown for every month, priced with the shift resolved from the
  live rules; only the money deduction needs an approved version. The log says
  «لا توجد قواعد معتمدة لهذا الشهر — التأخير معروض للعلم بدون خصم» when there is none.
- **Versioned rules keyed by id**: start and grace are looked up by shift name, then by shift id,
  then the scalar form, then the snapshot's own shifts list, the order Flutter uses.
- **Payroll inputs**: `PayrollMath.dueFor` carries `fixedSalaryRole` and `lockedNet`. At this commit
  nothing in the app called it: the only caller was a test, so the fixed-salary and locked-month
  branches in `Payroll.dueFor` were still unreachable from a screen. Section I is what changed that.
- **One absence calculation**: `Payroll.absentDates` delegates to `PayrollMath.absentDates`, the
  swap-aware one, so day-off swaps cannot be counted in one place and ignored in another.
- **Swap paging**: the `change_requests` read is paged to completion like Flutter's, with no fixed
  cap, and its rows are cached for the offline start.

## I. راتبي, and paging that cannot stop silently

### راتبي exists now
The Flutter employee app has `my_payslip_screen.dart` and the Kotlin build did not, so a technician who
moved to this build could not see his payslip at all. `ui/screens/PayslipScreen.kt` is that screen,
opened from حسابي (the «راتبي» link sits in the حضوري section, where Flutter puts it, for a technician
or the fixed-salary storekeeper). Same labels, same order, same rounding, same design language: the
month card with its two arrows, the gold divider, the six rows, the red note, the net with the
«الشهر مقفول» badge. Forward is disabled on the current month, and the month comes from the server
clock (`GsClock`), never the phone.

The screen passes both special cases into the one formula: `Payslip.of` hands `fixedSalaryRole` and
`lockedNet` to `PayrollMath.dueFor`, which hands them to `Payroll.dueFor`. Tests cover both through
`PayrollMath.dueFor` (fixed salary, and a locked month paying the frozen net).

Reads, the same ones Flutter makes, with no new table and no server change:
- `my_pay` (RPC). The technician cannot read `employee_pay`; an empty answer is the server saying
  management hid his salary, which is the «إدارة التشغيل أخفت الراتب عن حسابك» state.
- `deductions?select=id,employee_id,kind,amount,day,approved_by,voided_at&order=day.desc`, paged. A
  voided row is dropped, never subtracted.
- `extra_shifts?select=id,employee_id,day,count,registered_by,amount&order=day.desc`, paged.
- `records?select=…&kind=eq.penalty&order=created_at.desc`: only `approved`/`done` count, a parked
  penalty waits for Ops. Same table and columns as the Flutter records read, narrowed to one kind the
  way this build already narrows it to `material_request`.
- The month's attendance by range, paged: `day=gte.<m>-01&day=lte.<m>-<dim>&order=day.desc,at.desc`.
- `attend_rules_for` for the month, so the lateness tiers that priced the month are the month's own.

### Lateness money, which had no source before
The rules version now carries its tiers (`rules.late` → `AttendanceRules.lateTiers`). `Payslip.lateDeductions`
prices them in Flutter's order: one row per day (the earliest check-in wins), the start and grace from
that month's version, proxy check-ins exempt, and nothing at all for a month the server has no
approved version for. That is what makes «الجزاءات» the full figure rather than the recorded penalties
alone.

### Two deliberate differences, both documented so nobody "fixes" them back
1. **Locked months.** Flutter's employee build never calls `loadPayrollLocks` (only its lock screen
   does), so a technician always sees live numbers. This build reads
   `payroll_locks?select=emp_id,month,net,snapshot,locked_at&emp_id=eq.<me>` best-effort. Where the
   server allows it, a locked month prints the frozen figures and the «الشهر مقفول» badge; where it
   refuses, the read fails harmlessly and the screen shows live numbers exactly like Flutter.
2. **A month that did not fully come back.** Flutter prints whatever it holds. This build refuses to
   print a net when the month's attendance or one of the other inputs failed, and says
   «تعذر تحميل حضور الشهر — جرّب تاني» instead: a half-read month printed as a number is a wrong
   salary, and the technician cannot tell it apart from a right one.

### Paging
`readPaged` now pages until a page comes back short, like Flutter. The previous version stopped at
20,000 rows and returned what it had as if it were the whole set, which is the defect Jo flagged with
the 1,000. The safety bound is a documented maximum (`maxPagedRows = 100_000`), and reaching it records
`readTruncated` in the state, which the offline banner shows as
«القراءة وصلت للحد الأقصى • الأرقام يمكن أن تكون ناقصة». A truncated answer is never handed to a screen
as a complete one.

The swap read is ordered `created_at.desc,id.desc` rather than Flutter's `created_at.desc`. With offset
paging, a sort that is not unique can skip or repeat rows when two requests share a timestamp, and a
swap lost in that seam is a wrong absence count. Same rows, deterministic order.

### One consequence elsewhere
The third tab of سجل الحضور used to say «مفيش ورديات إضافية الشهر ده» always, because the build did not
read `extra_shifts`. It does now, so the tab lists the month's extra shifts: the log and the payslip
cannot disagree about how many a month has.

### Not verified
No emulator exists here, so this screen has never been seen rendered. The compile, the 86 unit tests
and the APK are real; the layout is reasoned from the Flutter widget tree, not observed.

## J. حسابي: the two rows it was missing

`my_account_screen.dart:150-158` prints five rows in حضوري: أيام الحضور، أيام الغياب، إجازة أسبوعية
مدفوعة، ورديات إضافية، راتبي. The Kotlin card had three and two of them were missing.

- **إجازة أسبوعية مدفوعة** is `PayrollMath.paidOffDays` for the month: the weekly day off inside the
  month he was on the books for, with approved one-time swaps honoured, and none for a role exempt
  from attendance (Flutter's `attendanceExempt`, the general supervisor). The month and the day cutoff
  come from the server clock, never the phone.
- **ورديات إضافية** is the month's `extra_shifts` count. It opens the extra-shift list, which is the
  third tab of سجل الحضور rather than a second screen: `AttendanceScreen` now takes an `initialTab`,
  and حسابي's row opens it on tab 2.
- The unread-notifications count stays and sits last: it is information the Flutter card does not
  show, and it costs no row that Flutter has.

`extra_shifts` is now read with the rest of the load (`loadLive`), not only when راتبي opens, because
حسابي and the attendance log show its count. That is what Flutter does too: `_reloadChain` reads
deductions and extra shifts on every load. A failed read keeps the previous rows instead of reading
as zero.

## K. Jo's third pass: the net guard, and the residues around it

### C2: راتبي must not print a net from a half-read month
It did. The screen showed the error text and then rendered the whole payslip from whatever rows it
held; with the attendance read failed, `present` was empty, every active day counted absent, and the
net printed far below what the technician is owed as a number indistinguishable from a right one. The
only guard was `servedFromCache`, an app-wide flag that says nothing about this month.

Now there is a per-month read record: `Payslip.Reads` (attendance, deductions, extras, penalties, the
`my_pay` row, and the month's rules) is set by `loadPayroll` for the month it just read, and stored as
`AppState.payReads[month]`. The screen prints **no** figure unless `complete` is true. When it is not,
the month card still renders with both arrows, and inside it the screen says which month could not be
loaded and which parts are missing, and that no figure is shown rather than a wrong one. `servedFromCache`
is now the amber wording only.

- A `my_pay` row without a `base_salary` is not a salary of zero: the month stays incomplete.
- `my_pay` is cached, so a cold start with no network still knows the salary; a month is complete only
  when that row came from the server now or from a real earlier answer.
- The month's rules count as read when `attend_rules_for` answered, found or not. A month with no
  approved version is a real answer (complete, and the red «لا توجد قواعد معتمدة لهذا الشهر» note); a
  month whose rules call failed is not.
- `PayslipTest` fails when the attendance read is missing and passes when it is present, and it also
  pins the pay row and the rules as required reads.

### A3: the per-day minutes
`PresentCard` no longer takes `priced`: a day's late minutes are shown for every month, priced by the
shift resolved from that month's version with the live fallback, and only the money is gated. The rows,
the summary and the check-in card now agree.

### C5: two extra shifts on one day
`ExtraShiftRow` carries the server row id and the list is keyed by it. A man can work two shifts on a
day; a key of the day dropped one of them.

### C4: the sign of the net
`GsText.money` takes the absolute value, which on the net line turns money owed into money due.
`GsText.moneySigned` keeps the minus and is used for the net only; a test covers a negative net.

### C3 and D1/D2: frozen months and unknown locks
- When the month is locked, every row is taken from the lock snapshot. Where a frozen figure is
  missing, the row says «غير محفوظ في قفل الشهر — معروض من البيانات الحالية» instead of substituting
  silently, and the card says the rows do not add up to the frozen net. The gap is not hidden inside
  the unpaid row without a label.
- The lock read is tracked per month (`AppState.lockConfirmed` / `lockUnconfirmed`) and the display
  state is decided by `Payslip.lockState`, three ways (section M). A row the latest read returned keeps
  the frozen amount and the badge; a row kept after a failed refresh is marked as such rather than
  presented as freshly confirmed; a read that came back with rows but not his says it could not
  confirm his; a refused or empty answer stays silent and shows the live figures.

### Residues
- Truncation is per read: `readPaged(query, label)` records the label of the read that hit the ceiling
  («حضور الشهر»، «سجل الحضور»، «الخصومات»، «الورديات الإضافية»، «الجزاءات»، «طلبات التبديل»), and the
  banner names it. `maxPagedRows = 100_000` is a flagged ceiling, not an answer.
- `CheckInCard` separates a location failure from a check-in failure (different messages, different
  causes) and re-throws `CancellationException` instead of showing it as an error, so leaving the
  screen mid-check-in cancels cleanly.
- The queued-attendance flag stays broader than a single day. That is a **residual** Jo raised, not a
  behaviour anyone accepted as parity: it is still open, and per-attempt status is not addressed here.

## L. Jo's fourth pass: cached rules, row keys, and what an empty answer proves

### The cached rules version was never read back
`loadRules` wrote `cache.put("rules:$month", …)` and nothing ever read it, so after a cold start the
month's rules read was unknown and راتبي withheld figures that were sitting in the cache.

Three states now, decided by `Payslip.rulesState(answered, haveVersion)` and tested:
- **VERSION**: a version we hold, from the server now or from this device's cache. The month prices and
  prints, with the amber «أرقام محفوظة على الجهاز» chip when it came from the cache.
- **NONE**: the RPC answered and found no version. A real answer: the month prints, unpriced, with the
  red «لا توجد قواعد معتمدة لهذا الشهر» note.
- **UNKNOWN**: no answer and nothing cached. The only one of the three that blocks the figures.

`loadRules` now reads the month's cached version before falling back to the live rules, and
`ensureMonthRules` records a month it already holds as answered. The amber chip is no longer drawn
above a card that is withholding every figure.

### A known absence had to survive a restart too
The cached-version fallback read the cache on every path, so a month whose version had been withdrawn
priced from the stale cached copy, and a fresh "no version" answer lost to it. Worse, a known absence
was only recorded in memory (`rulesAnswered`), so a restart turned it back into UNKNOWN and withheld
figures that were already answered.

`RulesMemo` now records the month's answer in one of two shapes, a version or a known absence, on every
answered RPC, and the fresh answer always beats anything cached: `RulesAnswer.None` drops the stored
version. On a cold start `openFromCache` restores both shapes, so a known-none month comes back complete
and unpriced and a version month comes back priced. Only a month with no answer and nothing recorded is
unknown. Tested in `RulesMemoTest`, including a round trip through the real `ReadCache` file.

### Rows keyed by the row, not the day
The attendance list was keyed by `day`, so a proxy registration and a GPS entry on the same day
collided and one disappeared. It is keyed by employee, day, timestamp and site now. The extra-shift
list is keyed by the server row id (section K).

### A failed read is not a zero
`حسابي`'s «ورديات إضافية» shows «—» when the extras read did not come back, matching the attendance log,
and the log's «إضافي» tab says «تعذر تحميل الورديات الإضافية — جرّب تحديث الشهر» instead of «مفيش ورديات
إضافية الشهر ده». Telling a man he worked no extra shifts is a claim about his money.

### Truncation clears
A read's truncation warning is removed as soon as that read completes without hitting the ceiling, so
it describes the current state of that read rather than lasting until sign-out.

### Housekeeping
`AppState.lockedVal` was unused after the payslip started taking each figure through its own accessor;
it is deleted rather than left as a second way to read a lock.

## M. The lock note, split the way the rules are

An empty `payroll_locks` answer was being treated as "unconfirmed", so a role that cannot read the
table would see «لم يتم تأكيد قفل الشهر» on every payslip. Said every month, it stops meaning
anything, and the one month it matters it gets ignored. The distinction is between ignorance and a
fact, and only ignorance with a consequence speaks.

`Payslip.lockState(hasRow, confirmed)`, tested:

| State | When | Screen |
| --- | --- | --- |
| `FROZEN` | this read returned his row | frozen figures, «مقفل» badge |
| `FROZEN_UNCONFIRMED` | a row is held, this read failed | frozen figures, «قفل الشهر محفوظ من قراءة سابقة ولم يتأكد الآن — المبلغ المجمد كما هو» |
| `NOT_KNOWN` | refused, or an empty answer | live figures, no badge, no note |

There is no fourth state. The `payroll_locks` read filters `emp_id=eq.<his id>`, so a response can only
carry his rows or none; "rows came back but none is mine" cannot happen through that query, and a state
nothing can reach reads as handled when it is not.

`NOT_KNOWN` is Flutter's exact situation: the employee build never reads `payroll_locks` at all, so
this is parity with the app the staff use today, not a new behaviour. It is recorded as **unverified,
never as unlocked** — nothing in the app claims the month is open.

Unverified against the live server: which of the four a technician actually gets. If his role can read
the table and his rows are there, he sees the badge; if it is refused or empty, he sees the app he
sees today. Either way nothing is claimed that the app cannot support.


## Departures from the Flutter app, recorded on purpose

A departure is a place where this build deliberately does not match the old app. Each one carries the
date, the person and their words, so nobody "fixes" it back by accident.

### 1. The system status bar stays hidden (11 December 2026)

Mohammed: «عاوز شريط الاشعارات يفضل مختفي لحد ما اسحبه».

- The Flutter app never hides the system bars: there is no `SystemChrome`, no full-screen flag and no
  inset handling anywhere in `lib/` or `android/`, and its theme is a plain `Theme.Light.NoTitleBar`.
- This build hides the status and navigation bars in `MainActivity.hideSystemBars()` and sets
  `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`, so a swipe from the top edge reveals them for a moment and
  they go away again. `onWindowFocusChanged` re-hides them after a dialog or the keyboard.
- It is one place, not per screen, and it does not enable edge-to-edge drawing
  (`setDecorFitsSystemWindows(false)` is deliberately not called): the keyboard insets, the back
  gesture and the check-in card keep the layout they have today.
- Undo: delete the `hideSystemBars()` call in `onCreate` (and the override in `onWindowFocusChanged`).


## D. What changed on the night of 12 December 2026

- **B1** each month in سجل الحضور loads its own attendance (`ensureMonthAttendance`); a month that has not been read shows «—» and a waiting line instead of a full month of absences.
- **B2** stale-fix cap enforced in `CheckInPolicy`, true age carried by `LocationFixer`.
- **B3** one shared builder for the payslip inputs, and `GoldPayslipAgreementTest` holds Gold and راتبي to the same net.
- **B4** `AppState.signedOut()` and `TwoAccountTransitionTest`: a session that ends leaves nothing behind for the next account on the same phone.
- **B5** the present-day list and the three tabs wired; the dead `SummaryCard`/`MiniStat`/`MonthArrow` removed.
- **R23** day-card text used a light-theme colour and was near-invisible in the dark render; it now uses the theme's own ink and muted colours.
- **Gold**: conversational floor with varied replies, nine app screens recognised by name, typo-tolerant matching, local-first routing, a 45-second wait for the one model call, and a notice that tells a late answer apart from a dead network.
- **Server**: `gold` bounded at 30s on the model fetch with one log line per stage; `any_device` on for active technicians.
- **Corrected 12 December 2026** — this line used to say those rows were still at zero. What is true now: #12 extra-shift requests moved to the admin app by his decision; #16 employee file is ported; #17 team chat and DMs are ported; #20 update card is ported; #21 reminders are ported and push is wired but unproven on a device.

### 12 December 2026, 01:52 — build 92 published, #17 wired

- **Build 92 (2.27.2) is the newest published APK**: `https://goldenshine-kotlin.pages.dev/goldenshine-livepkg-test-6.apk`,
  sha256 `0c1f381a54efc5183bd03cd84e5fdb5bfe041c24d256e6807f9db152ad09f6b6`, 18,371,429 bytes.
  It carries the Play Protect fix: no `REQUEST_INSTALL_PACKAGES`, no `RECEIVE_BOOT_COMPLETED`, no
  `FileProvider`, no boot receiver, no APK written by the app. The update opens inside the app in its
  own web view (`ui/screens/UpdateScreen.kt`) and the phone's download manager and installer finish it.
- Unit suite on this tree: 246 tests, 0 failures (`/downloads/gs-kotlin-unit-tests-2026-12-12.txt`).
- **#17 الرسائل الخاصة is wired and compiling, not published**: drawer row, `Route.DM`,
  `DmScreen(myId, loadPeers, loadThread, send, onBack)`, `AppViewModel.dmPeers/dmLoad/sendDm` over
  `GsRepository.dmPeers/dmLoad/sendDm` (the `dm2_*` RPCs). It needs a render and a walk of the check
  list before it can ship, so the next publish is 93.
- Still at zero: #16 employee file screen (schema known: `employee_files`, `get_employee_file`,
  `save_employee_file`, `employee_files_status`, private `employee-docs` bucket; no screen written),
  and push (waiting on a Firebase Android app for `com.goldenshine.golden_shine_app`).

### 12 December 2026, 01:54 — #16 read-only screen written

`EmployeeFileScreen` + `domain/EmployeeFile.kt` + `GsRepository.employeeFile` (`get_employee_file`),
drawer row «ملف الموظف», `Route.EMPLOYEE_FILE`. Read-only on purpose: no `save_employee_file` call is
wired. Compiles green with the DM screen. NOT rendered, NOT published, and the live read is unproven:
whether a technician (as opposed to ops/GM) may call `get_employee_file`, and whether his row exists,
has not been checked against the server. Next publish is 93, after both new screens are rendered.

### 12 December 2026, 03:22 — state of the tree (read this first next run)

Published: build 92 (2.27.2), sha256 0c1f381a…6b6, the Play Protect fix. Source snapshot for Jo:
`/downloads/gs-kotlin-ship-92.tar.gz` (sha256 fcf57c12…034), which rebuilds byte-identically to that APK.

In the tree, compiled green, NOT published:
- the raw-server-body fix (`serverSentence` in core/GsError.kt, used at core/GsHttp.kt, `GsError.raw`
  for internal checks) and the Arabic 5xx/408/429 sentences at GsHttp.kt:96;
- `UpdateScreen` (update opens inside the app, the OS download manager installs);
- `DmScreen` + `Route.DM` (#17) and `EmployeeFileScreen` + `Route.EMPLOYEE_FILE` (#16, read-only);
- the «اطلب وردية إضافية» card is REMOVED from the technician app with its RPC call, on his decision
  that it belongs to the general supervisor and the operations manager in the admin app.

Live facts established 03:21 (see the report): deductions.kind is only `advance`/`expense`. This
entry first read "so the unfiltered advances sum is a real bug" — that was wrong and is corrected
below: he settled it in his own words on 12 December («المصاريف هي نفسها السلف بس مسمينها مصاريف»),
so summing both kinds is correct by design. The live fact is the two kinds; the conclusion is his; attendance.day is `date` defaulting to
`((now() AT TIME ZONE 'Africa/Cairo'))::date`; deductions and extra_shift_requests are row-restricted
by RLS to the caller and covering managers. Still unproven: my_pay's 0-vs-NULL extra_fixed convention,
the check-in refusal reason strings, register_device's key, the records RLS quals, the Flutter
current-month basis.

Fix queue from the nine passes is with main; money items first (1.1, 1.2, 1.3, 1.4, 1.5, 5.4).

### Next-run fix notes (settled items, with the exact place to change)

- (b) Cairo bucketing: attendance.day is `date` defaulting to `((now() AT TIME ZONE 'Africa/Cairo'))::date`.
  Every client business date must come from the same derivation: `GsClock.kt:39-59` (nowDate/offset),
  `GsClock.kt:73` (monthKey), the three date bases in the advance rule at `GsRepository.kt:1450-1460`,
  and `GsText.humanStamp` at `GsText.kt:112` which uses an unadjusted `LocalDate.now()`.
- (c) Unpaid amount and unpaid day count must come from one calculation: `Payroll.kt:45,49` computes them
  separately and `PayslipScreen.kt:315` shows the row when the amount is positive, so a rounding
  difference can print a deduction with zero days.
- (d) An unreadable check-in time must not forgive lateness: `Models.kt:132-136` maps a bad timestamp to
  "" and `CheckInPolicy.lateMinutes` (CheckInPolicy.kt:107-115) returns 0 when the time does not parse,
  indistinguishable from on time. The fix must introduce that distinction, not reorder a list, and it
  touches the payslip path, so it needs a test.
- Open facts, read before coding: my_pay 0-vs-NULL extra_fixed; the check-in refusal reason strings;
  register_device's conflict target (employee-device pair or device alone). Use ONE fresh SQL editor tab
  per statement; the reused buffer concatenates and produces syntax errors.
- Awaiting him: does a مصروف come off the net like an سلفة? `PayrollMonth.advances` deliberately sums
  both kinds and claims parity with the live app; do not change it until he answers.

### Settled decisions — do not re-open

- **مصروف = سلفة.** «المصاريف هي نفسها السلف بس مسمينها مصاريف» (his words, 12 December 2026). The
  `deductions` table holds exactly two kinds, `advance` and `expense`, and BOTH reduce the net.
  `PayrollMonth.advances` sums both on purpose; it is not a missing filter. A review flagged it twice;
  the answer is his, and it is final.
- **The extra-shift card belongs to the general supervisor and the operations manager, in the admin
  app** — not to a technician. It was removed from the technician app's سجل الحضور, along with its RPC
  call. The server guard for `gs_request_extra_shift` was approved by him («تمام») and allows exactly
  those two roles.
