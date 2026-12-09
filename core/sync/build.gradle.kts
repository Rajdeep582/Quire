plugins {
    alias(libs.plugins.quire.android.library)
    alias(libs.plugins.quire.android.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android { namespace = "com.rajdeepbiswas.quire.core.sync" }

dependencies {
    implementation(libs.androidx.core.ktx)
    api(project(":core:common"))
    api(project(":core:database"))
    implementation(project(":core:network"))
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    testImplementation(project(":core:testing"))
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.androidx.test.ext.junit)
    // Integration test against the real sync SQL on a local Postgres (backend/supabase/tests/run_local.sh).
    testImplementation(libs.postgresql.jdbc)
}
