import java.util.Properties

plugins {
    alias(libs.plugins.quire.android.library)
    alias(libs.plugins.quire.android.hilt)
    alias(libs.plugins.kotlin.serialization)
}

val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun prop(name: String) = (localProps.getProperty(name) ?: System.getenv(name) ?: "").trim()

android {
    namespace = "com.rajdeepbiswas.quire.core.network"
    buildFeatures.buildConfig = true
    defaultConfig {
        // From local.properties (never committed). Publishable key is public by design; RLS protects data.
        buildConfigField("String", "SUPABASE_URL", "\"${prop("SUPABASE_URL")}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${prop("SUPABASE_ANON_KEY")}\"")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    api(project(":core:common"))
    implementation(project(":core:security"))
    api(platform(libs.supabase.bom))
    api(libs.supabase.auth)
    api(libs.supabase.postgrest)
    implementation(libs.supabase.functions)
    implementation(libs.ktor.client.okhttp)
}
