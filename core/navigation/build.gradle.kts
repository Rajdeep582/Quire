plugins {
    alias(libs.plugins.quire.android.library.compose)
    alias(libs.plugins.kotlin.serialization)
}

android { namespace = "com.rajdeepbiswas.quire.core.navigation" }

dependencies {
    api(libs.androidx.navigation3.runtime)
    api(libs.kotlinx.serialization.json)
}
