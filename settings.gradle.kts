pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Quire"

include(":app")
include(":catalog")
include(":baselineprofile")

include(":core:model")
include(":core:common")
include(":core:domain")
include(":core:designsystem")
include(":core:ui")
include(":core:navigation")
include(":core:database")
include(":core:datastore")
include(":core:security")
include(":core:network")
include(":core:sync")
include(":core:data")
include(":core:notifications")
include(":core:testing")

include(":feature:auth")
include(":feature:home")
include(":feature:tasks")
include(":feature:calendar")
include(":feature:notes")
include(":feature:diary")
include(":feature:settings")
include(":feature:alarms")
include(":feature:search")
include(":feature:capture")
