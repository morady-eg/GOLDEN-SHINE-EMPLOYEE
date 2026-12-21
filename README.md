# Golden Shine employee app (Kotlin)

A from-scratch Kotlin/Compose rebuild of the technician app, against the **same** Supabase project
the live Flutter app uses. Same tables, same RPCs, same auth users, same design. It is a client
rewrite: nothing here changes the server, and nothing here replaces the Flutter app, which stays
live for the staff until this one has been tested.

Reference: `goldenshine-employee-2.25.1-87` (Flutter source, 92 files, 28,996 lines).

## Status

Built and compiling, against the real backend, with 308 JVM unit tests passing across 47 classes (counts in this file were wrong before 12 December 2026 and are corrected here):

- splash / session restore, login, first-login password change, technician-only and device-approval gates
- forgot password: request a reset for his number, then the 6-digit code plus his own new password
- home with the check-in card (GPS burst, offline outbox, the full check-in rule set, night shifts)
- attendance log for a month (summary card, three tabs, day cards, weekly day-off cards, 12-hour times)
- materials: the list (his site's too), the new request, arrive / not-arrived answers, add item
- expenses: the advance request, edit and cancel within 3 minutes, the log, confirm receipt
- broken-machine report with an optional photo
- my account, notifications inbox, change password
- راتبي: the payslip for the month, line by line, priced by that month's own rules version. It prints
  no figure for a month whose reads did not all come back

Not ported yet (see `docs/parity-checklist.md`): the extra-shift request screen (the month's extra
shifts are read and shown in the attendance log and priced in the payslip), employee file, team chat
and DMs, Dahab, the update card and APK install, scheduled reminders, the drawer, and push.

## Layout

```
app/src/main/java/com/goldenshine/employee/
  core/     http, auth, Postgrest, session store, server clock, text helpers
  domain/   models + the pure rules (CheckInPolicy, PayrollMath)  <- unit tested
  data/     GsRepository, offline outbox, read cache
  ui/       theme, shared components, screens, one ViewModel
app/src/test/java/...   JVM tests for the rules and the phone->email mapping
docs/       parity-checklist.md, architecture.md
```

## Building

Two ways, both free.

**On a machine with JDK 21 and the Android SDK** (measured on a 2 GB, 1 CPU box with no swap, which
is the machine this was written on):

```
export JAVA_HOME=~/jdk ANDROID_HOME=~/android-sdk
gradle --no-daemon --max-workers=1 \
  -Dorg.gradle.jvmargs="-Xmx1200m -XX:MaxMetaspaceSize=384m -XX:+UseSerialGC" \
  -Dorg.gradle.parallel=false -Pkotlin.compiler.execution.strategy=in-process \
  :app:testDebugUnitTest
```

That finishes in about 35 seconds and runs the 308 JVM tests. `:app:assembleDebug` on a cold cache
cannot finish inside one long command on that box: the dexing of the external libraries
(`mergeExtDexDebug`) is the one heavy task. It is cached per jar, so running the same command two or
three times finishes the job: on the machine above the third run reported BUILD SUCCESSFUL in 1m 4s
and produced a 25 MB debug APK. Once the cache is warm, later builds take about a minute.

There is no Gradle wrapper in the repository yet; running `gradle wrapper` once on any machine that
has Gradle 9.5 adds it and then `./gradlew` works everywhere.

**GitHub Actions** (`.github/workflows/android.yml`): push to a private repository and run the
workflow. It runs the unit tests, then assembles debug and release APKs and uploads them as
artifacts. Gradle 9.5.0 and JDK 21 come from the runner.

Release signing reads `keystore.properties` in the repository root (the same keys as the Flutter
project) and falls back to debug signing when the file is absent. **No key material belongs in this
repository.**

## What is deliberately not here

- No schema, migration or seed files: the backend is not ours to change in this rewrite.
- No change to the Flutter project, and no instruction to switch anyone over.
- No analytics or crash SDK.

## Known gaps in this scaffold

- It compiles and the release APK assembles on the box described under Building, and the 314 unit
  tests across 48 classes pass there (corrected 12 December 2026; the 96 written here was stale). It has **never been run on a phone or an emulator**, so no screen has been seen
  rendered: every visual change was checked against the Flutter source, not against a screenshot.
- Push is **wired but not proven**. The Firebase Android app for `com.goldenshine.golden_shine_app`
  exists (project golden-shine-push), `google-services.json` is in `app/`, the Google Services plugin
  runs for the live package, `GsMessagingService` registers the token and shows a notification, and
  `registerPushToken` is called from the token callback and from the load. What has never happened is
  a notification arriving on a phone running this build: delivery is a device claim, not a code claim.
  (Corrected 12 December 2026; this section used to say push was not set up at all.)
- The materials and advance stage names come from the Flutter reader and have not been exercised
  against the live server from this build.
- `domain/` carries the pay formula and the lateness tiers, tested in isolation, and `راتبي` is the
  screen that shows them. The payslip's reads have never run against the live server from this build,
  and no screen has been seen rendered.
