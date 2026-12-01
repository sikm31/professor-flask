import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

/** Build-wide constants shared by all convention plugins. */
object PfBuild {
    const val JVM_TOOLCHAIN = 21
    const val MIN_SDK = 26
    const val COMPILE_SDK = 37
    const val TARGET_SDK = 37
    const val ROOT_PACKAGE = "com.professorflask"
}

val Project.pfLibs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

/**
 * Package / namespace of a module:
 * `:app` -> com.professorflask, `:shared:engine` -> com.professorflask.engine,
 * `:client:render` -> com.professorflask.client.render, `:server:auth` -> com.professorflask.server.auth.
 */
val Project.pfNamespace: String
    get() {
        val parts = path.removePrefix(":").split(":")
        return when {
            parts == listOf("app") -> PfBuild.ROOT_PACKAGE
            parts.first() == "shared" -> "${PfBuild.ROOT_PACKAGE}.${parts[1]}"
            else -> "${PfBuild.ROOT_PACKAGE}.${parts.joinToString(".")}"
        }
    }
