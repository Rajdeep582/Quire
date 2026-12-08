plugins {
    alias(libs.plugins.quire.android.feature)
}

android { namespace = "com.rajdeepbiswas.quire.feature.diary" }

dependencies {
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.activity.compose)
}
