plugins {
    alias(libs.plugins.quire.android.library)
    alias(libs.plugins.quire.android.hilt)
}

android { namespace = "com.rajdeepbiswas.quire.core.data" }

dependencies {
    api(project(":core:common"))
    api(project(":core:model"))
    implementation(project(":core:database"))
    implementation(project(":core:datastore"))
    implementation(project(":core:network"))
    api(project(":core:sync"))
    testImplementation(project(":core:testing"))
}
