plugins {
    alias(libs.plugins.quire.android.library)
    alias(libs.plugins.quire.android.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android { namespace = "com.rajdeepbiswas.quire.core.sync" }

dependencies {
    api(project(":core:common"))
    api(project(":core:database"))
    implementation(project(":core:network"))
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    testImplementation(project(":core:testing"))
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.androidx.test.ext.junit)
}
