plugins {
    alias(libs.plugins.quire.android.feature)
}

android { namespace = "com.rajdeepbiswas.quire.feature.alarms" }
dependencies {
    implementation(libs.androidx.activity.compose)
}
