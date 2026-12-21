# Kotlin client architecture

## The rule that shapes everything

The server does not change. Same Supabase project `smsqsegfylbrwrbqhpfx`, same tables, same RPC
names, same storage buckets, same auth users (`<digits>@gs.local`). The Kotlin app is a second
client of a backend that a thousand staff already use through the Flutter app. Nothing in this
repository creates, alters or migrates server data, and nothing in it proposes switching the staff
over: the Flutter app stays live until the Kotlin app has been tested against real accounts.

## Layers

```
core/      GsHttp (Ktor + OkHttp)  AuthApi (GoTrue)  Postgrest  SessionStore  GsClock  GsText  GsJson  GsError
domain/    Models (from JsonObject)  CheckInPolicy  PayrollMath      <- pure, no Android, unit-tested
data/      GsRepository (one StateFlow of AppState)  Outbox  ReadCache
ui/        Compose screens  +  one AppViewModel  +  theme and shared components
```

One repository, one state object, one ViewModel. A screen reads `AppState` and calls a suspend
function; it never talks to HTTP itself. That is the same shape as the Flutter app (one repository
that notifies every screen), which is what makes a screen comparable between the two builds.

### Why so plain

No Hilt, no Room, no Retrofit, no navigation library, no code generation beyond
kotlinx.serialization. Each of those would add a compiler plugin or an annotation processor whose
failure mode is a build error on a machine that cannot build Android. The container in `GsApp.kt`
is 20 lines of constructor calls, the cache is a JSON file per user, the outbox is a JSON file, and
navigation is five routes with one back edge. All of it can be read and checked without a running
build, which is the property that matters while the build itself cannot be run locally.

## Data flow for a check-in

1. The card asks for the location permission if it does not have it.
2. `LocationFixer` starts a high-accuracy request and keeps the most accurate reading for up to 20
   seconds, stopping early at 25 m.
3. `GsRepository.checkIn(fix)` applies `CheckInPolicy` in the Flutter order: weekly day off, clock
   skew, today's sites, mocked fix, accuracy, radius plus slack, nearest site.
4. On success the entry is appended to `Outbox` (a file write, atomic tmp + rename) and the state
   shows the day as recorded with `pendingSync` above zero. Only then is the network tried.
5. `syncOutbox()` sends oldest first through the same RPC the Flutter app calls. A refusal that is
   permanent removes the entry and shows the server's reason on the card; a network error leaves the
   entry for the next attempt.

The order is deliberate: a check-in made in a basement with no signal is on the phone before any
HTTP call can fail.

## Identity and session

`GsText.phoneToEmail` reproduces the server's rule: strip everything but digits, `0020` -> nothing,
a leading `0` -> `2`, then `@gs.local`. The session is a refresh token in `SessionStore`
(DataStore), refreshed silently; `GsHttp.onUnauthorized` retries once with a fresh token. A new
phone still needs the server's `register_device` approval, and a non-technician role is signed out
with the Flutter app's own message.

## Clock

`GsClock` learns the offset from the HTTP `Date` header on every response and `now()` returns server
time. Check-in refuses when the phone is more than two minutes away from the server, because the
server would refuse it anyway and a person standing at a site deserves to know why before he walks
away.

## Native pieces

- Location: `play-services-location` fused provider, one burst per check-in. No background tracking.
- Push: **not set up.** `registerPushToken` exists but has no caller, the google-services plugin is
  not applied, and `google-services.json` is absent because the package has no Firebase Android app
  yet. Nothing about push works until that app is registered on his account.
- APK self-update, exact-alarm reminders and the `gs/notify` method channel are not ported yet; they
  are listed in the parity checklist with their real status.

## Build

- AGP 9.3.1, Kotlin 2.4.20, Compose BOM 2025.12.00, Gradle 9.5.0, JDK 21, `minSdk 24`,
  `compileSdk`/`targetSdk` 36, `applicationId com.goldenshine.employee`.
- The newest AndroidX (navigation 2.10.x, material3 1.5.0, activity 1.13.0, core-ktx 1.19.x) and
  okhttp 5.5.1 declare `minCompileSdk 37`, which is not released, so each is pinned to the newest
  version that compiles against 36.
- Core library desugaring is on (`desugar_jdk_libs 2.1.5`) because `java.time` is used on API 24.
- No Gradle wrapper in the repository yet; CI supplies Gradle 9.5.0 through
  `gradle/actions/setup-gradle`. Running `gradle wrapper` on any machine that has Gradle 9 adds it,
  and then `./gradlew` works everywhere.
- Verified on the 2 GB / 1 CPU box this was written on: JDK 21 + SDK 36 install in about 20 s;
  `:app:testDebugUnitTest` passes in 35 s with peak RSS under 1 GB; `:app:assembleDebug` succeeds
  after two or three invocations because D8 caches its per-jar dex output in the Gradle transform
  cache, so the one heavy task converges across runs. Kotlin does not hit the memory wall the Flutter
  build hit: there is no Dart frontend server holding a gigabyte.
- Release signing reads `keystore.properties` from the repository root if present, exactly like the
  Flutter project. Without it the release APK is debug-signed. No key material is in the repository.

## What is easy, and what is genuinely hard

Easy, because it is mechanical:

- Login, session refresh, profile load, role gate, device approval: a straight port.
- The month attendance list and the notifications inbox: one read each, one list each.
- The theme and the shared components: the design is already decided and the assets are copied.
- The pure rules: check-in and payroll are already ported and unit-tested.

Genuinely hard, and worth saying plainly:

1. **`app_repository.dart` is 5,833 lines.** It is not one thing; it is auth, reads, payroll,
   materials, Dahab, the queue and the update check. Porting it is not a translation exercise, it is
   a re-reading of the server contract, and any query that differs by one column is a silent bug.
2. **The materials and advance flows are multi-stage server state machines** (`mat_step`,
   `chain_requests.stage`, `advance_confirm_receipt`). The Kotlin side must reproduce the exact
   stage names and the exact conditions under which a button appears, or a technician will be shown
   an action the server will reject.
3. **The check-in card is the one screen that cannot be allowed to fail.** A thousand people depend
   on it. It needs real-device testing: GPS in a basement, a mocked-location phone, a phone with the
   wrong clock, an offline check-in that must survive a process kill.
4. **The attendance screen in Flutter is 1,604 lines**, so it carries more than a list: calendar,
   leave, extra shifts, manual attendance. Splitting what a technician actually sees from what a
   supervisor sees is a reading job, not a porting job.
5. **APK self-update** (signature verification, FileProvider, `REQUEST_INSTALL_PACKAGES`) and
   **exact-alarm reminders** are Android plumbing that must be re-implemented and tested on a
   device; they cannot be verified from a JVM test.
6. **Push on a second package**: the same Firebase project can hold both apps, but the server's
   `register_token` and the notification routing have to learn the new package before staff receive
   notifications on it. That is a server-side change, so it is out of scope for this rewrite and
   must be decided separately.

## Remaining work, counted in screens

| Screen | Rough size |
|---|---|
| Materials list + new request | 2 screens, the largest remaining piece |
| Expense/advance request + awaiting-confirm | 2 screens plus the confirm action |
| Broken-machine report (with photo upload) | 1 screen |
| Extra shifts | 1 screen |
| My payslip | 1 screen (arithmetic already ported) |
| Employee file | 1 screen plus upload |
| Team chat + DMs | 2 screens |
| (removed) | the old answer-set screen was deleted on 17 Dec 2026 |
| Update card + install | 1 screen plus native install |
| Remaining attendance features (calendar, leave, extra shift request) | 1 screen, partly built |
| Drawer, dark-mode switch, sync status | 1 shell |

So: 4 screens are in the scaffold (splash, login, home with check-in, attendance, account,
notifications), and about 13 screen-sized pieces remain, of which two (materials, advances) are
several times the size of the others because of the server-side stages.
