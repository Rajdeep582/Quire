plugins {
    alias(libs.plugins.quire.android.library)
}

android { namespace = "com.rajdeepbiswas.quire.core.testing" }

dependencies {
    api(project(":core:common"))
    api(project(":core:database"))
    api(project(":core:sync"))
    api(project(":core:data"))
    api(project(":core:network"))
    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.functions)
    api(libs.junit4)
    api(libs.androidx.test.ext.junit)
    api(libs.kotlinx.coroutines.test)
    api(libs.androidx.sqlite.framework)
}
