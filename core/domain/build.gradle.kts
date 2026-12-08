plugins {
    alias(libs.plugins.quire.jvm.library)
}

dependencies {
    api(project(":core:model"))
    api(project(":core:common"))
}
