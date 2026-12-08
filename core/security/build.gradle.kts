plugins {
    alias(libs.plugins.quire.android.library)
    alias(libs.plugins.quire.android.hilt)
}

android { namespace = "com.rajdeepbiswas.quire.core.security" }

dependencies {
    implementation(project(":core:common"))
    implementation(libs.tink.android)
    // Argon2id + HKDF for the diary passphrase / recovery key (docs/04-security.md §5).
    implementation(libs.bouncycastle.bcprov)
}
