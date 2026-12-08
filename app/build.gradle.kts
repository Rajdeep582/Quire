plugins {
    alias(libs.plugins.quire.android.application.compose)
    alias(libs.plugins.quire.android.hilt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "com.rajdeepbiswas.quire"
    defaultConfig {
        applicationId = "com.rajdeepbiswas.quire"
        versionCode = 1
        versionName = "1.0.0"
    }
    buildFeatures.buildConfig = true
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            buildConfigField("boolean", "FLAG_DEBUG_TOOLS", "true")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("boolean", "FLAG_DEBUG_TOOLS", "false")
        }
        // Release code (R8, shrinking) signed with the debug key, installable side by side for QA on
        // the emulator. Never distributed — Play builds use the owner's upload key.
        create("qa") {
            initWith(getByName("release"))
            applicationIdSuffix = ".qa"
            versionNameSuffix = "-qa"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:ui"))
    implementation(project(":core:navigation"))
    implementation(project(":core:data"))
    implementation(project(":core:sync"))
    implementation(project(":core:network"))
    implementation(project(":core:notifications"))
    implementation(project(":feature:auth"))
    implementation(project(":feature:home"))
    implementation(project(":feature:tasks"))
    implementation(project(":feature:calendar"))
    implementation(project(":feature:notes"))
    implementation(project(":feature:diary"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:alarms"))
    implementation(project(":feature:search"))
    implementation(project(":feature:capture"))
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.lifecycle.process)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.work)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.kotlinx.collections.immutable)
    ksp(libs.androidx.hilt.compiler)
    baselineProfile(project(":baselineprofile"))

    testImplementation(project(":core:testing"))
}
