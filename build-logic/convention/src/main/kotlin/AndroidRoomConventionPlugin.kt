import androidx.room3.gradle.RoomExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

class AndroidRoomConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.google.devtools.ksp")
        pluginManager.apply("androidx.room3")
        extensions.configure<RoomExtension> { schemaDirectory("$projectDir/schemas") }
        dependencies {
            add("api", lib("androidx-room3-runtime"))
            add("implementation", lib("androidx-sqlite-bundled"))
            add("ksp", lib("androidx-room3-compiler"))
            add("testImplementation", lib("androidx-room3-testing"))
        }
    }
}
