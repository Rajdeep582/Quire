plugins {
    alias(libs.plugins.quire.android.library)
    alias(libs.plugins.quire.android.hilt)
}

android { namespace = "com.rajdeepbiswas.quire.core.datastore" }

dependencies {
    api(project(":core:model"))
    implementation(project(":core:common"))
    implementation(libs.androidx.datastore.preferences)
}
