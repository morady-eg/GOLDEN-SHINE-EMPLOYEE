plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    // Push: reads app/google-services.json at build time. Applied in the app module only.
    id("com.google.gms.google-services") version "4.4.2" apply false
}
