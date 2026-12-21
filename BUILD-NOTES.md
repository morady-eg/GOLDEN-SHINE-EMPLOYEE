# GS employee app — tree as it is now (2.30.4 / 155)

## Versions in this tree
- `app/build.gradle.kts`:
  - `versionCode = if (gsLivePackage) 155 else 53`
  - `versionName = if (gsLivePackage) "2.30.4" else "2.30.4"`
  - So **155 comes only with `-PgsLivePackage=true`**; without it you get 53 (preview build).
- `applicationId`:
  - `com.goldenshine.golden_shine_app` when `-PgsLivePackage=true`
  - `com.goldenshine.employee` (+ `.preview` suffix on the debug variant) otherwise

## Build
```
./gradlew :app:assembleRelease -PgsLivePackage=true
```
Debug/preview:
```
./gradlew :app:assembleDebug
```
Modules: `:app`, `:core`, `:admin` (settings.gradle.kts). Kotlin + Compose, Gradle wrapper included.

## Signing
`app/build.gradle.kts` reads `keystore.properties` from the repo root and uses a `release` signing
config when that file exists; when it does not, it falls back to the **debug** signing config.

**`keystore.properties` and the keystore itself are NOT in this zip** — they are signing credentials,
not code, and they are not copied through agent messages. Whoever builds 155 for distribution needs
them supplied through the vault, not by pasting them in chat.

## Included / excluded
- Included: all source (`app/src`, `core`, `admin`), gradle files, wrapper, `app/google-services.json`
  (Firebase config — needed to build; it also ships inside every APK).
- Excluded: `build/`, `.gradle/`, `.kotlin/`, `.idea/`, `.wrangler/`, `.git/`, any `*.apk`/`*.aab`.

## Known mismatch worth fixing before this build ships
The app enforces a **3-minute** edit/cancel window on expense requests. The server rule is now
**5 minutes** (`expense_edit` / `expense_cancel`). The app should be updated to 5 to match, otherwise
the two disagree between minute 3 and minute 5.
