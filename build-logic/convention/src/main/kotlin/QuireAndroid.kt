import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType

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

internal fun Project.configureAndroidCompose(extension: CommonExtension) {
    extension.buildFeatures.compose = true
    dependencies {
        val bom = libs.findLibrary("androidx-compose-bom").get()
        add("implementation", platform(bom))
        add("testImplementation", platform(bom))
        add("implementation", libs.findLibrary("androidx-compose-ui-tooling-preview").get())
        add("debugImplementation", libs.findLibrary("androidx-compose-ui-tooling").get())
    }
}
