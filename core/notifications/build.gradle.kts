plugins {
    alias(libs.plugins.quire.android.library.compose)
    alias(libs.plugins.quire.android.hilt)
}

android { namespace = "com.rajdeepbiswas.quire.core.notifications" }

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:data"))
    implementation(project(":core:database"))
    implementation(project(":core:designsystem"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    testImplementation(project(":core:testing"))
    testImplementation(project(":core:sync"))
    testImplementation(libs.androidx.test.ext.junit)
}
