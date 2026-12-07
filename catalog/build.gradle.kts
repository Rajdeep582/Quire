// Debug-only design system showcase app (Phase 3 visual proof). Not shipped.
plugins {
    alias(libs.plugins.quire.android.application.compose)
}

android {
    namespace = "com.rajdeepbiswas.quire.catalog"
    defaultConfig {
        applicationId = "com.rajdeepbiswas.quire.catalog"
        versionCode = 1
        versionName = "0.1.0-catalog"
    }
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
}
