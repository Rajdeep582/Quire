plugins {
    alias(libs.plugins.quire.android.feature)
}

android { namespace = "com.rajdeepbiswas.quire.feature.auth" }

dependencies {
    implementation(project(":core:notifications"))
    implementation(libs.androidx.activity.compose)
}
