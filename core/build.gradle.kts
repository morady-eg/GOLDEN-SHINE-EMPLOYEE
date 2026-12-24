plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

// The shared layer both apps sit on: HTTP, the strict row parser, the typed refusals, the Cairo clock
// and text helpers, the encrypted session store and the auth calls. No UI, no employee-specific rules.
android {
    namespace = "com.goldenshine.employee.core"
    compileSdk = 36

    defaultConfig {
        minSdk = 23
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // java.time on API 24 phones, same as the app modules.
        isCoreLibraryDesugaringEnabled = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

// Same pin as :app, and for the same reason: okhttp 5.5.1, which Ktor's OkHttp engine pulls in,
// declares minCompileSdk 37 — an SDK that is not released yet. :app already forces 5.4.0, but a force
// only reaches the configurations it is declared on, so the library module failed its own AAR metadata
// check without this. 5.4.0 is the newest build that compiles against 36.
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
    implementation(libs.androidx.core.ktx)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}
