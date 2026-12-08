plugins {
    alias(libs.plugins.quire.android.library)
}

android { namespace = "com.rajdeepbiswas.quire.core.testing" }

dependencies {
    api(project(":core:common"))
    api(project(":core:database"))
    api(project(":core:sync"))
    api(libs.junit4)
    api(libs.kotlinx.coroutines.test)
    api(libs.androidx.sqlite.framework)
}
