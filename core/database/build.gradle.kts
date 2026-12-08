plugins {
    alias(libs.plugins.quire.android.library)
    alias(libs.plugins.quire.android.room)
    alias(libs.plugins.quire.android.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android { namespace = "com.rajdeepbiswas.quire.core.database" }

dependencies {
    api(project(":core:model"))
    implementation(project(":core:common"))
    api(libs.kotlinx.serialization.json)
}
