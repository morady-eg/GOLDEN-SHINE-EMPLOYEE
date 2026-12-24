import java.io.FileInputStream
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.paparazzi)
}

// Push is applied only for the live package. google-services.json carries exactly one Android client,
// com.goldenshine.golden_shine_app, and the debug variant appends ".debug" to the application id, which
// Firebase refuses at build time ("No matching client found"). Debug and unit-test builds therefore
// compile without the plugin, and the live build gets it.
// 22 Dec 2026 — الإشعارات كانت ميتة على كل البيلدات لأن الملف ده مكانش موجود في الشجرة أصلًا،
// فالفايربيز ماكانش بيتعملّه init والتوكن عمره ما وصل. الملف رجع، والـpreview بقى له client جواه.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// Release signing lives outside the repo, exactly like the Flutter project: without the file the
// module still builds (debug-signed) so a fresh clone and CI can compile it.
val keystoreFile = rootProject.file("keystore.properties")
val keyProps = Properties().apply { if (keystoreFile.exists()) load(FileInputStream(keystoreFile)) }

// 23 Dec 2026 — عنوان سوبابيز ومفتاحه اتشالوا من بناء الموظفين خالص. لو حد احتاج القديم
// بيبعتهم من سطر الأوامر: -Pgs.supabaseUrl=… -Pgs.supabaseAnonKey=…
val gsSupabaseUrl = (project.findProperty("gs.supabaseUrl") as String?) ?: ""
val gsSupabaseAnonKey = (project.findProperty("gs.supabaseAnonKey") as String?) ?: ""
// A build with no key compiles, installs and then cannot talk to the server at all. Fail here instead:
// 23 Dec 2026 — بناء الموظفين مابيتكلمش سوبابيز خلاص، فمفيش مفتاح مطلوب. الحاجز القديم اللي كان
// بيرفض البناء من غير مفتاح اتشال، والاتنين (العنوان والمفتاح) بيتحطوا من سطر الأوامر لو حد احتاجهم.

/**
 * «نفس» — his decision at 22:11. When this build is meant to replace the live Flutter app it must carry
 * the live app's identity, or Android treats it as a second app on the phone. Off by default: nothing
 * under the live package is published until the company key signs it and Jo's review is back.
 *   gradle :app:assembleRelease -PgsLivePackage=true
 */
val gsLivePackage = (findProperty("gsLivePackage") as String?)?.toBoolean() == true

/**
 * 16 Dec 2026 — «ابتدي الربط بقي بالسيرفر». The preview package talks to the real project unless the
 * build explicitly asks for the demo. The demo is now the fallback, not the default:
 *   gradle :app:assembleRelease                 -> preview package, real server, real sign-in
 *   gradle :app:assembleRelease -PgsDemo=true   -> the made-up technician, no network at all
 * The live package (com.goldenshine.golden_shine_app) can never be built as a demo.
 */
val gsDemo = !gsLivePackage && (findProperty("gsDemo") as String?)?.toBoolean() == true

/**
 * 17 Dec 2026, his order: the screenshot block is a release-build behaviour. It is on for the live
 * employee package and off for every preview/demo build, and it can be forced either way:
 *   -PgsSecureScreens=true|false
 */
// 23 Dec 2026, قرار محمد: منع تصوير الشاشة مقفول افتراضيًا في أي بناء، وبيتفتح بس لما
// نبني نسخة النشر: -PgsSecureScreens=true
val gsSecureScreens = (findProperty("gsSecureScreens") as String?)?.toBoolean() ?: false

// 20 Dec 2026 — بناء تجريبي فقط (arm64، أندرويد 8+): بيطفي desugaring عشان خطوة l8Dex تقطع البناء
// على جهاز البناء الصغير. الإعداد الافتراضي (minSdk 24 + desugaring) زي ما هو للإصدار الرسمي.
val gsTestNoDesugar = (findProperty("gsTestNoDesugar") as String?)?.toBoolean() ?: false

// 22 Dec 2026 — عنوان الوركر الجديد. الافتراضي هو الوركر الشغال، و- PgsWorkerUrl بيغيّره لنسخة تجريبية.
// 22 Dec 2026 — التحويل بقى شغال: التطبيق بيقرا ويكتب على الوركر الجديد.
val gsWorkerMode = (findProperty("gsWorkerMode") as String?)?.toBoolean() ?: true
val gsWorkerUrl =
    (findProperty("gsWorkerUrl") as String?) ?: "https://golden-shine-payroll-system.morady-eg.workers.dev"

android {
    namespace = "com.goldenshine.employee"
    compileSdk = 36

    defaultConfig {
        applicationId = if (gsLivePackage) "com.goldenshine.golden_shine_app" else "com.goldenshine.employee"
        // 23 Dec 2026 — محمد: «التطبيق يشتغل على جميع الموبايلات». 21 = أندرويد 5.0،
        // أقل نسخة بتدعمها Compose وFirebase؛ كل أجهزة الموظفين أحدث من كده بكثير.
        minSdk = if (gsTestNoDesugar) 26 else 23
        targetSdk = 36
        // Independent of the Flutter app's build number on purpose: this is a different package.
        // Staff run 2.25.1+87, delivered by in-app update. Android refuses a lower versionCode, so the
        // build that replaces it is 88 and its name moves past 2.25.1.
        // 16 Dec 2026: 29 is already published as a demo build (version.json), so the real build takes
        // 30 — two artifacts with one version code cannot be told apart by the update gate.
        // 20 Dec 2026 — 156 عشان أندرويد مايفضلش على نسخة 155 القديمة المثبتة.
        // 23 Dec 2026 — النسخة النهائية على السيرفر الجديد: versionCode 54 عشان أي حد على 53
        // يشوف تحديث، والاسم بيقول إنها النهائية.
        versionCode = if (gsLivePackage) 225 else 60
        versionName = if (gsLivePackage) "2.51.0-final" else if (gsDemo) "2.30.5-demo" else "2.31.0-final"
        // 16 Dec 2026: the preview build is a demo — no server, no Supabase, fake data only.
        buildConfigField("boolean", "DEMO", gsDemo.toString())
        buildConfigField("boolean", "SECURE_SCREENS", gsSecureScreens.toString())
        buildConfigField("String", "SUPABASE_URL", "\"$gsSupabaseUrl\"")
        // The host the builds are published to; version.json sits next to them.
        buildConfigField("String", "UPDATE_BASE", "\"https://goldenshine-apk.pages.dev\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"$gsSupabaseAnonKey\"")
        // 22 Dec 2026 — الوركر الجديد (GOLDEN SHINE PAYROLL SYSTEM) هو مصدر الداتا بدل Supabase.
        // العنوان بيتغير من -PgsWorkerUrl، والافتراضي هو الوركر الشغال.
        buildConfigField("String", "WORKER_URL", "\"$gsWorkerUrl\"")
        // 22 Dec 2026 — مفتاح التحويل: `false` = التطبيق على السيرفر القديم زي ما هو،
        // و`true` = الدخول على الوركر الجديد. بيتفتح لما السطح كله يبقى متحوّل.
        buildConfigField("boolean", "WORKER_MODE", gsWorkerMode.toString())
    }

    signingConfigs {
        if (keystoreFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keyProps.getProperty("storeFile"))
                storePassword = keyProps.getProperty("storePassword")
                keyAlias = keyProps.getProperty("keyAlias")
                keyPassword = keyProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {

            // R8 with resource shrinking, and one APK per phone architecture: the debug build he has is
            // the largest possible shape of this app, so the release number is the one that matters.
            // R8 gets into :app:minifyReleaseWithR8 and needs more continuous CPU than this 1-core box can
            // give it in one run (it never OOMs at 700m; it runs out of wall clock). Measured 12 Dec 2026.
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // The preview package id: a company-signed test build must install beside the debug ones
            // and beside the live staff app without a signature clash or an uninstall.
            applicationIdSuffix = if (gsLivePackage) null else ".preview"
            signingConfig = if (keystoreFile.exists()) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // java.time on API 24 phones: without this the app crashes on Android 7 with NoClassDefFoundError.
        isCoreLibraryDesugaringEnabled = !gsTestNoDesugar
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // One APK per ABI: a phone downloads only its own architecture instead of all three.
    splits {
        abi {
            isEnable = true
            reset()
            include("armeabi-v7a", "arm64-v8a", "x86_64")
            isUniversalApk = true
        }
    }

    androidResources {
        // 22 Dec 2026 — `assets/dexopt/*` في المصدر بيتصادم مع اللي release بيولّده بنفسه.
        // البروفايل بيتشال من الأصول، والـrelease بيحط بروفايله.
        ignoreAssetsPatterns += "!dexopt"
    }

    packaging {
        resources {
            // 22 Dec 2026 — release بيولّد `assets/dexopt/*` بنفسه، والملفات اللي في
            // `src/main/assets/dexopt` بتتصادم معاه («already contains entry baseline.prof»).
            excludes +=
                setOf(
                    "/META-INF/{AL2.0,LGPL2.1}",
                    "/META-INF/INDEX.LIST",
                    "/META-INF/DEPENDENCIES",
                    "assets/dexopt/**",
                )
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

// okhttp 5.5.1, which Ktor's engine pulls in, declares minCompileSdk 37. That SDK is not released
// yet, so the app would not compile at all. 5.4.0 is the newest build that compiles against 36.
configurations.all {
    resolutionStrategy {
        force(
            "com.squareup.okhttp3:okhttp:5.4.0",
            "com.squareup.okhttp3:okhttp-android:5.4.0",
        )
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    // The shared layer: HTTP, row parsing, typed refusals, clock and text, session and auth.
    implementation(project(":core"))

    // Push. The BOM pins the messaging version; google-services.json (golden-shine-push) supplies the
    // project. No new permission: FCM uses INTERNET and the app already asks for POST_NOTIFICATIONS.
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-messaging")

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)

    implementation(libs.play.services.location)

    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation("app.cash.paparazzi:paparazzi:2.0.0-alpha05.1")
}
