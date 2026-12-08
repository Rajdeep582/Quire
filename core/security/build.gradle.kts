plugins {
    alias(libs.plugins.quire.android.library)
    alias(libs.plugins.quire.android.hilt)
}

android { namespace = "com.rajdeepbiswas.quire.core.security" }

dependencies {
    implementation(project(":core:common"))
    implementation(libs.tink.android)
}
