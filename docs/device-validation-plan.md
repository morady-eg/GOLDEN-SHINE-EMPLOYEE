# Device validation plan (for Jo)

Written 10 Dec 2026 for the Kotlin employee app at commit `7c4bcab`. Nothing in this plan has been
run. It is a plan only: no device was touched, no production call was made, no technician was
contacted, and nothing was uploaded to the live project.

## 0. What this plan is for, and its limits

The goal is to prove, before anyone switches, that the Kotlin app shows a technician what the
Flutter app shows and sends the server what the Flutter app sends. Two things follow from that:

- A screen that was never rendered on a device has not been validated, however much its code was
  reviewed. The build's own limits today: no emulator in the build environment, so **no screen of
  this app has ever been seen rendered**. Everything below exists to close that gap.
- Some of what matters cannot be seen from the outside at all (a role-filtered empty read looks the
  same as an honest empty read). Those items are marked and separated in section 7.

## 1. The exact build under test

| Field | Value |
| --- | --- |
| Commit | `7c4bcab` (working tree clean at build time) |
| Version name | `3.0.0-parity.1-debug` |
| Version code | 1 |
| Application id | `com.goldenshine.employee.debug` |
| APK size | 25,888,610 bytes |
| APK SHA-256 | `cc039dd2e2a236c8a0801130620df57cb9ce2b9ed0c8e5a362eb4bb350ba31f1` |
| minSdk / targetSdk / compileSdk | 24 / 36 / 36 |
| Signing | debug keystore, **not** `gs-release.jks` |
| Tests at this commit | 96 unit tests, 0 failures |

Two properties of that identity matter for safety:

1. The debug build's application id ends in `.debug`, so it installs **beside** the live Flutter app
   (`com.goldenshine.employee`) instead of replacing it. The staff app keeps working on the same phone.
2. It is signed with the debug key, so it can never be accepted as an update of the live app, and the
   live app's own update check will never offer it.

The reference for comparison is Flutter employee **2.25.1, build 87** (the source tree this app was
written against).

## 2. Which device

Recommended: one phone on **Android 14** (API 34), the same generation as the Vivo V40 the app has been
tested on before, plus, if one can be found, **one older phone on Android 7 (API 24)**.

The API 24 phone is not a nice-to-have. The app uses `java.time` on API 24 through core-library
desugaring, and that is the one class of bug that passes every unit test and crashes on the oldest
phones in the field.

**Availability is unverified.** No device is reachable from where this build was made, so both phones
above are a request, not a fact. If only one phone is available, use the Android 14 one and mark every
API 24 item in section 9 as unproven.

## 3. Install and isolation rules

- Install the debug APK on a phone that also has the live Flutter app. Do not uninstall the live app.
- Sign in only with an account that is allowed to be used for this (section 7). If a real technician's
  account is ever used, it is **read-only**: راتبي, حسابي, سجل الحضور, الإشعارات. No check-in, no
  material request, no expense request, no machine report, no password change, because every one of
  those writes to the live server and would appear in real payroll.
- Two apps on one phone both hold their own cache and outbox. A check-in made from the debug build on
  a real account would be a second attendance row for the same man on the same day.

## 4. How the comparison is recorded

For each screen: expected (from Flutter 2.25.1+87), actual (Kotlin), and a screenshot of both. A row
passes only when the *values and words* match, not just the layout. Any difference that changes a
number, a name, a date or a message is a fail even if it looks better.

## 5. Screen by screen

Built screens and what a pass means. Screens 12, 16, 17, 18, 20 are not built and are out of scope
for this round; 6, 19 and 21 are partial and are marked.

| # | Screen | Compare against Flutter | Pass means |
| --- | --- | --- | --- |
| 1 | سبلاش وبدء التشغيل | cold start with and without network | signed-in session restores; with no network it opens the last cached snapshot and says so; never an empty home |
| 2 | تسجيل الدخول | wrong password, unknown phone, technician, non-technician | same Arabic messages; a non-technician is refused with the same wording; a new phone is held for approval instead of being let in |
| 3 | تغيير كلمة المرور | first login with `must_change_password` | forced before the home screen, same fields, same refusal messages |
| 4 | نسيت كلمة المرور | request and complete a reset | same two RPCs and the same messages. **Never run against the live server yet**; only test it if an isolated project exists (section 7) |
| 5 | الرئيسية + كارت الحضور | both apps, same account, same day | greeting, counters, the five modules in the same order with the same labels, the check-in card state (not checked in / checked in with time / day off) matches |
| 6 | سجل الحضور (partial) | a month with absences, lateness and extra shifts | present days, absence days, per-day late minutes, weekly-off cards, 12-hour times all match. Known gaps: the calendar grid is not drawn and the extras tab only fills from the `extra_shifts` read |
| 7 | طلبات الخامات | list of his requests with stages | same stages, same Arabic stage names, same item lines with unit and quantity |
| 8 | طلب خامات جديد | create one request | same fields, same validation messages |
| 9 | طلب مصاريف | an advance request, an approved one, confirm receipt | same stages, the 3-minute edit/cancel window behaves the same, the fixed «مصاريف أسبوعية» note is identical |
| 10 | بانتظار تأكيد الاستلام | an approved advance not yet received | the same count on home and in حسابي, the same confirm action |
| 11 | الإبلاغ عن ماكينة معطلة | machine, fault type, optional photo | same machine list, same type list, same queued state |
| 13 | حسابي | his profile and counters | same fields, the five حضوري rows in the same order, «راتبي» in the same position, the same counters |
| 14 | راتبي | the same month in Flutter | every row label, every figure and every note matches, including the locked-month behaviour. This is the screen with the most ways to be wrong, so it has its own section (6) |
| 15 | الإشعارات | his inbox, read and unread | same order, same unread treatment, opening one marks it read once |
| 19 | القائمة الجانبية (partial) | the drawer | known gap: the drawer itself is not drawn yet. Check only that sign-out and the dark theme behave |
| 21 | إشعارات النظام (partial) | a system notification | known gap: no Firebase app exists for this package, so push cannot work. Scheduled reminders are not ported |

Cross-cutting, checked once and not per screen: white bar with the gold line, centred Arabic title,
white cards at 22 dp with the soft border, cream marble check-in card, Cairo font, RTL everywhere,
and the server clock (a phone whose clock is more than 2 minutes off must still check in correctly).

## 6. راتبي, without touching a technician's real account

The payslip is the screen where a wrong number costs a man money, so it needs the most evidence and
the least exposure. Three routes, from safest to most exposed. Only the first is available today.

**Route A, synthetic, no device and no server (available now).** The payslip's arithmetic is a pure
function (`domain/Payslip.kt` over `domain/PayrollMath.kt`) and 96 unit tests cover it. A fixture run
can print the full set of rows for a month in each of these states without any account existing:
normal month, fixed-salary role, locked month with a full snapshot, locked month with a missing
frozen figure, no approved rules version, unknown rules, extras read failed, attendance read failed,
negative net. This proves the numbers and the words. It cannot prove the layout, and it cannot prove
what the server returns.

**Route B, an isolated project (needs a decision and permission).** A second Supabase project, empty,
with the same tables and functions, and one synthetic employee. Then every screen and every payload
shape can be exercised for real, including the sign-in and the check-in, with nothing real touched.
This is the only route that can prove the full app end to end without a technician. It needs the
owner's permission first, because it creates a new project on his account, and it needs the schema
exported from the live project (a read, not a change).

**Route C, the existing test technician (needs permission).** The project already has a test site and
a test technician created on 3 Dec for end-to-end check-in testing. Signing in as it on the debug
build is the isolated way to see the real technician surface with a real JWT without involving a
person. It needs the owner's permission, and it must stay read-only except for a check-in made
deliberately and then removed, which is a server write and should be avoided if Route B is possible.

**Never:** signing in as a real technician, or reading his payslip, to validate the screen.

## 7. The specific shapes to prove

Each item names what proves it and what it needs. "Synthetic" means the JVM fixture (Route A) or a
hand-made response. "Project" means an isolated project (Route B). "Live read" means a read against
the real project, which is a production call and needs the owner's permission. "Technician" means a
real technician's data, which is not permitted now.

| Item | What must be true | How it can be proven |
| --- | --- | --- |
| `attend_rules_for` with a version | the month prices from that version, not from today's rules | Synthetic for the code path; Live read (SQL editor, as owner) for the real payload shape. The owner's SQL editor bypasses row-level security, so it proves the shape but not what a technician can see |
| `attend_rules_for` returning a one-row list | accepted, not read as "no version" | Synthetic (already a unit test); Live read to confirm the server really returns that shape |
| `attend_rules_for` with no version | the month prints unpriced with «لا توجد قواعد معتمدة لهذا الشهر» and is **not** withheld, and the answer survives a restart | Synthetic for both halves; the restart half is a unit test over the real cache file. Device check: open the month, kill the app, open it again with no network, the month must still be complete and unpriced |
| A month never asked about | withheld, with the reason, never priced from defaults | Synthetic |
| Missing base salary | no number invented. The row must show the same thing Flutter shows for a missing base, and no net is printed from a base of zero | Synthetic for the code path; the real shape of `my_pay` for an employee with no base needs a Live read |
| `payroll_locks` empty | live figures, no badge, no note | Synthetic for the display state. **The real question is unverified**: whether a technician's read is refused, empty, or returns his rows. Needs a Live read as a technician, which is not permitted now |
| `payroll_locks` refused | same as empty: silent, live figures | Synthetic only until the above is known |
| `payroll_locks` with his row | frozen figures, «مقفل» badge, and each row that the snapshot does not carry says so | Synthetic with a full and a partial snapshot; needs one real snapshot to be trusted |
| Extras | count and money from `extra_shifts` rows keyed by row id, two shifts on one day both counted; a failed read shows «—» and the log says the read failed, never "no extra shifts" | Synthetic; Live read for the real field names and types |
| Deductions | voided rows excluded, approved only, the same kinds as Flutter | Synthetic; Live read for the real rows |
| Penalties | same merge rule as Flutter's `records` penalty rows | Synthetic; Live read |
| Negative net | printed with its minus sign, not as money due | Synthetic (already a unit test) |
| Signed net end to end | the net the app prints equals the net the server would pay for that month | Needs a month whose numbers are known independently: Route B, or a real month agreed with the owner in advance |

## 8. Offline cold start

With the debug build signed in and a month open:

1. Open راتبي, حسابي, سجل الحضور once with network so the cache fills.
2. Turn on airplane mode.
3. Force-stop the app, then open it.
4. Pass: the app opens signed in on the cached snapshot, says the numbers are from this device, shows
   no invented figures, and the cache chip appears only above a card that actually has figures.
5. Still in airplane mode, open راتبي on a month that was never opened: pass means it withholds the
   figures and says why.
6. Make a check-in in airplane mode with a test account only, then restore network and confirm it is
   sent once, not twice. With a real account this step is forbidden.

## 9. RTL and layout

- Every screen is right-to-left: labels right-aligned, back arrow points right, cards stack correctly.
- Arabic numerals and dates read the same as Flutter; money uses the same thousands grouping and the
  same «ج.م» suffix.
- The check-in card's cream marble background and the gold line under the app bar match.
- Long Arabic names and long stage names do not truncate in a way that changes meaning.
- Font sizes do not clip at the largest system font setting.
- On API 24: the app opens, the payslip renders, and no `java.time` crash appears in logcat.

## 10. What needs a permission first

| Work | Permission needed |
| --- | --- |
| Route A fixtures and unit tests | none, this is code in the repo |
| Installing on a phone and reading screens with a test account | the owner's, and a phone |
| Any read against the live project (SQL editor, RPC, table) | the owner's, stated as a read-only production call |
| Route B, a second Supabase project | the owner's: it is a new project on his account |
| Route C, the existing test technician | the owner's, and read-only except for one deliberate, removed check-in |
| A real technician using either app | the owner's, and it is not permitted now |
| Any change to the live server | not permitted, and not needed by this plan |

## 11. Result sheet

One row per screen: number, name, expected, actual, screenshot reference, pass or fail, and the commit
under test. Plus one row per item in section 7. A failure names the exact figure or word that differed.
