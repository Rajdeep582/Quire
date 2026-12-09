import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType

/** Shared SDK levels — see docs/adr/0007-sdk-levels.md. */
internal object QuireSdk {
    const val COMPILE = 37
    /** Compose 1.13 (BOM 2026.12.00) requires compileSdk 37.1+. */
    const val COMPILE_MINOR = 2
    const val TARGET = 37
    const val MIN = 30
}

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun Project.lib(alias: String) = libs.findLibrary(alias).get()

internal fun Project.configureAndroidCommon(extension: CommonExtension) {
    extension.compileSdk = QuireSdk.COMPILE
    extension.compileSdkMinor = QuireSdk.COMPILE_MINOR
    extension.testOptions.unitTests.isIncludeAndroidResources = true
    extension.lint.apply {
        // Quality gate: real problems fail the build; noisy version-bump hints don't.
        abortOnError = true
        warningsAsErrors = false
        checkDependencies = false
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "ObsoleteLintCustomCheck", "OldTargetApi")
        xmlReport = true
        htmlReport = false
    }
    tasks.withType<Test>().configureEach {
        maxHeapSize = "2g"
        // Modules whose only test sources are generated (e.g. Room) must not fail the aggregate run.
        failOnNoDiscoveredTests.set(false)
    }
    dependencies {
        add("testImplementation", lib("junit4"))
        add("testImplementation", lib("kotlinx-coroutines-test"))
        add("testImplementation", lib("turbine"))
        add("testImplementation", lib("robolectric"))
    }
}

internal fun Project.configureAndroidCompose(extension: CommonExtension) {
    extension.buildFeatures.compose = true
    dependencies {
        val bom = lib("androidx-compose-bom")
        add("implementation", platform(bom))
        add("testImplementation", platform(bom))
        add("testImplementation", lib("androidx-compose-ui-test-junit4"))
        add("debugImplementation", lib("androidx-compose-ui-test-manifest"))
        add("implementation", lib("androidx-compose-ui-tooling-preview"))
        add("debugImplementation", lib("androidx-compose-ui-tooling"))
    }
}
