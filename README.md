# GOLDEN-SHINE-EMPLOYEE — تطبيق الموظف (موبايل)

## بالعربي

ده ريبو **تطبيق الموظف للموبايل** بس (Kotlin + Jetpack Compose). نسخة الويب (Kotlin/Wasm) ليها ريبو لوحدها:
`GOLDEN-SHINE-EMPLOYEE-WEB`.

### الفولدرات
| المسار | إيه اللي جواه |
|---|---|
| `app/` | تطبيق الموظف نفسه: الشاشات (`ui/`)، طبقة البيانات (`data/`)، منطق الشغل (`domain/`)، الإشعارات والموقع (`notify/`, `location/`) |
| `core/` | الطبقة المشتركة: HTTP، قراءة صفوف السيرفر، الأخطاء المترجمة، ساعة القاهرة، تخزين الجلسة |
| `admin/` | شاشات الإدارة (موديول منفصل جوه نفس المشروع) |
| `gradle/` | wrapper و version catalog |
| `supabase/` | سكربتات قاعدة البيانات (مرجع، مش جزء من البناء) |
| `docs/` | ملاحظات المعمارية والمراجعات |

### البناء
```bash
# نسخة عادية (preview)
./gradlew :app:assembleDebug

# نسخة الإصدار
./gradlew :app:assembleRelease -PgsLivePackage=true

# نسخة تجريبية بدون سيرفر (بيانات جوه التطبيق، بدون صلاحية إنترنت)
./gradlew :app:assembleRelease -PgsDemo=true
```

### إخراج APK
الملف بيطلع في:
```
app/build/outputs/apk/release/app-release.apk
```
ولو التقسيم حسب المعمارية مفتوح، هتلاقي ملف لكل معمارية + ملف universal في نفس الفولدر.

### ملاحظات
- `keystore.properties` و`gs-release.jks` مش في الريبو (أسرار توقيع). من غيرهم البناء بيشتغل موقّع بـdebug.
- `app/google-services.json` مستثنى بـ`.gitignore` لأنه إعداد Firebase خاص بالمشروع.
- الـCI: `android.yml` بيبني ويختبر على كل push على `main`.

---

## English

This repository is the **mobile employee app only** (Kotlin + Jetpack Compose). The web app (Kotlin/Wasm)
lives in its own repository: `GOLDEN-SHINE-EMPLOYEE-WEB`.

### Layout
| Path | What it is |
|---|---|
| `app/` | The employee app: screens (`ui/`), data layer (`data/`), business rules (`domain/`), notifications and location |
| `core/` | Shared layer: HTTP, server-row parsing, typed errors, Cairo clock, session store |
| `admin/` | Admin screens (separate module in the same Gradle build) |
| `gradle/` | Wrapper and version catalog |
| `supabase/` | Database scripts (reference only, not part of the build) |
| `docs/` | Architecture and review notes |

### Build
```bash
./gradlew :app:assembleDebug                                  # debug
./gradlew :app:assembleRelease -PgsLivePackage=true           # release
./gradlew :app:assembleRelease -PgsDemo=true                  # demo: no server, data in-app, no INTERNET
```

### APK output
```
app/build/outputs/apk/release/app-release.apk
```

### Notes
- `keystore.properties` and `gs-release.jks` are not in the repo (signing secrets). Without them the build
  falls back to debug signing.
- `app/google-services.json` is gitignored (project-specific Firebase config).
- CI: `android.yml` builds and tests on every push to `main`.

### Branches
- `main` — the current mobile tree.
- `history/*` — the previous repository's branches, kept for their history only. They are not built and
  are not the current source; `main` is.
