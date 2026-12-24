# Worker graft — state as of 22 Dec 2026, 17:17

## Done this run
- `ui/` fixes ordered by the parent, applied and re-rendered:
  - `ui/screens/PayslipScreen.kt` — `PayRow` takes `unit` (default `EGP`); the three day rows pass `unit = "يوم"`. Money rows unchanged.
  - `ui/design/DsGateScreens.kt:95` — `images/stark_logo.png` instead of the white `stark_logo_transparent.png`.
  - Sign-out dialog left as-is (parent's decision); open item: `ui/GsRoot.kt:769` uses the old `GsSignOutDialog` from `ui/components/Shell.kt`.
- `data/payroll/` added to the tree, compiles: `PayrollApi.kt`, `PayrollRepository.kt`, `PayrollSession.kt`, `WorkerSessionPolicy.kt`, `PayrollMapping.kt`, `GsHttpTransport.kt`.
  - Dropped `WorkerRepository.kt` and `PayrollStack.kt` (old-tree app wiring; needs `core/WorkerSessionStore`, not wanted here).
  - `PayrollMapping.roleOf` now maps all four worker roles (`employee`/`gs`/`ops`/`gm`) to `GsRole.EMPLOYEE`, because this app's enum has one value.
- `app/build.gradle.kts`: `gsWorkerUrl` property (default `https://golden-shine-payroll-system.morady-eg.workers.dev`) exposed as `BuildConfig.WORKER_URL`.

Nothing calls the worker yet: the app still boots on `Postgrest(http)` (Supabase) — `GsApp.kt:31`.

## The transport as it is
`GsRepository` (3006 lines, 46 public functions) is built on `core.RestClient` (`rest.rpc(name, body)` / `rest.select` / etc.) with a Supabase `GsHttp` under it: GoTrue token, `storage/v1/object/employee-docs/...`, anon key.
Worker RPC names in use today: `app_role`, `check_in`, `clear_must_change`, `device_touch`, `employee_self`, `expense_cancel`, `expense_confirm_receipt`, `notification_read`, `request_password_reset`.

## Next steps, in order
1. Session: `PayrollSession` + `WorkerSessionPolicy` replace the Supabase token path (`GsHttp.accessToken`, refresh). Sign-in → `PayrollApi.login`, then `me()` → `PayrollMapping` → `Profile`/`AppState`.
2. Home: `refresh()` reads `/api/attendance` + calendar; keep the `AppState` shape exactly as `ui/` expects.
3. Check-in: `PayrollRepository` preview + checkin (201/202/200+duplicate) → the existing `CheckInResult` the sheet already draws.
4. Payslip (`ServerPay`), leaves, expenses (cycle: edit/cancel/confirm-receipt), notifications, chat, `/me/file`.
5. Keep `Outbox`/`ReadCache`/`SingleFlight` as they are — they sit above the transport.

Rule from the parent: do not touch a line of `ui/` during this work.

## Worker, probed live 22 Dec 17:19 (curl, no credentials)
Base `https://golden-shine-payroll-system.morady-eg.workers.dev`. Routes sit at the **root**, no `/api` prefix (the doc's inventory lists `POST /login`, `GET /me`, …; `/api/login` is a 404 `{"status":"not_found"}`).
- `POST /login` with `{mobile,password,device_id,device_name,platform}` → `401 {"status":"invalid","message":"تعذر تسجيل الدخول"}` for a wrong password (contract matches `PayrollApi.login` exactly). Wrong field names give `400 «بيانات ناقصة»`.
- `GET /me`, `GET /app/version` without a token → `401`.
So `PayrollApi`'s paths are right as written; nothing to rename.

## Test evidence the parent asked for (must ship with the first full build)
1. Unit tests: the tree's own count + pass/fail (`:app:testDebugUnitTest`), named.
2. A real run against the worker, one line per call with the server's own answer: login, `/me`, check-in (`/attendance/preview` then `/attendance/checkin`), payslip (`/payroll/YYYY-MM/me`), expense request (`POST /expenses`), notification (`/notifications` + read).
3. Everything that does not work, named, with its status code and message. Nothing hidden.
Account: a test account on the test worker only; password never in a message, commit or log; deleted at the end and said so.

## Field-mapping table (محمد's condition, 22 Dec 19:19)
Before the first full build: a table `| الشاشة | الحقل | مصدره على السيرفر | بيتسجل فين |` with every row either «مطابق» or «مش مطابق + السبب». Four checks proved inside the table, not asserted beside it:
1. **IDs, not names** — employee, site, shift, departments: every reference is an id. (Mohammed's decision, 15 and 16 Dec.)
2. **No leak between employees** — one employee cannot see another's data; salaries stay where they belong.
3. **All numbers from the server** — the app computes nothing, it displays. (Matches the 22 Dec rule that every `domain/` calculator leaves the app.)
4. **No name used as an id in any query**, and no field filled from another field.

Server shapes to map from (from `PAYROLL-API-dadd680a.md`):
- `GET /me` → `user{id, name, code, role, employee_id, login_mobile, job_title, day_off 0-6, sites[{site_id,name,is_primary}], shift{id,name,start_minute,duration_min,status}}` + `permissions[{key,allowed}]`
- `POST /attendance/preview {lat,lon,accuracy_m}` → `would_status`, `reason`, `nearest_site`, `in_range`, `open_shift`, `already_checked_in`
- `POST /attendance/checkin` → 201/202 + `attendance{id, work_date, checked_at, status, site{id,name}, shift{id,name,start_minute}, distance_m, accuracy_m, note, reviewed_by, reviewed_at, shift_started_at, late_minutes_raw, grace_minutes, late_minutes}`
- `GET /attendance/my?month=` → `days[]`, `attempts[]`
- `GET /payroll/YYYY-MM/me` → `{month_status, frozen, payslip{...}}`
- `GET /penalties?month=` → rows with `employee_id, site_id, catalog_id, value_hundredths, daily_wage_piasters, amount_piasters, money_visible`
- `GET /expenses/my?month=`, `POST /expenses {amount_piasters,note,idempotency_key}`, `GET /my-money`
- `GET /notifications` → `unread_count`, `notifications[]`; `POST /notifications/:id/read`, `/read-all`
- `GET /sites` → for an employee `name` only (`fields:"name_only"`) — note this is the one place a name, not an id, is what the server returns.

## Review gate before any build leaves (محمد's process, 22 Dec 19:20)
No build reaches any employee until all three reviewers have signed off **and** Mohammed says «نفذ»:
1. My own review of the work.
2. A ChatGPT review after each step, whose remarks I take and act on.
3. A second-account review (جوعند محمد) before any version ships.
The first full build goes to the parent with: my review result, the ChatGPT review result, and what was fixed after them. The build itself is sent for inspection, not described.

## Exact next edits (line anchors in the current tree)
- `data/GsRepository.kt:1139 applySession(AuthSession, phone)` — sets `http.accessToken` and stores `StoredSession(refreshToken, …)`. The worker has **no refresh token**: this becomes `workerApi.useToken(reply.token)` + a stored worker session (token, userId, phone, expiresAt, lastUsed) and `WorkerSessionPolicy` (30-day lifetime, 7-day idle) decides expiry.
- `data/GsRepository.kt:1157 refreshAccessToken()` — nothing to renew on the worker: a 401 means sign out with the existing «سجّل دخولك من جديد (انتهت الجلسة)» sentence and drop the token.
- `data/GsRepository.kt:1124 signOutLocal()` — also clear the worker client's access token.
- `data/GsRepository.kt:1179 finishDeviceGate()` — calls Supabase `register_device` / `device_touch`; **the worker has no device-approval route**. Until that is decided the «في انتظار اعتماد الجهاز» screen can never appear on the new server: either the worker refuses an unknown `device_id` at `/login`, or the gate is dropped. Needs a decision.

## Order of work (unchanged)
1. Session (above) → 2. `/me` → `Profile` → 3. home (`/attendance/my` + calendar) → 4. check-in (`/attendance/preview` + `/checkin`) → 5. payslip → 6. leaves → 7. expenses → 8. notifications → 9. `/me/file`.
