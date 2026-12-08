plugins {
    alias(libs.plugins.quire.android.library)
    alias(libs.plugins.quire.android.hilt)
}

android { namespace = "com.rajdeepbiswas.quire.core.notifications" }

dependencies {
    implementation(project(":core:common"))
    implementation(libs.androidx.core.ktx)
}
