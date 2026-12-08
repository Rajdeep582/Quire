import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.kotlin.dsl.dependencies

/** Feature modules: compose + hilt + the core contracts. Never depends on another feature (ADR-0008). */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("quire.android.library.compose")
        pluginManager.apply("quire.android.hilt")
        pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
        dependencies {
            add("implementation", project(":core:designsystem"))
            add("implementation", project(":core:ui"))
            add("implementation", project(":core:navigation"))
            add("implementation", project(":core:data"))
            add("implementation", project(":core:model"))
            add("implementation", lib("androidx-hilt-lifecycle-viewmodel-compose"))
            add("implementation", lib("androidx-lifecycle-runtime-compose"))
            add("implementation", lib("androidx-navigation3-runtime"))
            add("implementation", lib("kotlinx-collections-immutable"))
            add("testImplementation", project(":core:testing"))
        }
        configurations.matching { it.name == "implementation" || it.name == "api" }.configureEach {
            dependencies.whenObjectAdded {
                val path = (this as? ProjectDependency)?.path
                if (path != null && path.startsWith(":feature:")) {
                    throw GradleException("${target.path} must not depend on $path (ADR-0008)")
                }
            }
        }
    }
}
