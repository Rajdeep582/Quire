plugins {
    alias(libs.plugins.quire.android.library.compose)
}

android { namespace = "com.rajdeepbiswas.quire.core.ui" }

dependencies {
    api(project(":core:designsystem"))
    api(project(":core:model"))
    api(project(":core:domain"))
    implementation(project(":core:navigation"))
    implementation(libs.kotlinx.collections.immutable)
}
