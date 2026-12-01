import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.api.artifacts.ProjectDependency

/**
 * Module-dependency rules from CLAUDE.md. Checked on declared dependencies (no resolution), right after
 * all projects are evaluated, so any Gradle invocation fails fast with a readable message.
 *
 *  - `:shared:*` may depend only on `:shared:*`;
 *  - `:client:*` / `:app` must not depend on `:server:*` and vice versa;
 *  - `:shared:rng` has no project dependencies;
 *  - `:shared:engine` depends only on `:shared:rng` and has no external dependencies except Kotlin stdlib
 *    (test configurations are exempt).
 */
object ArchitectureRules {
    private val engineAllowedProjects = setOf(":shared:rng")

    // Main (non-test) dependency scopes of plain JVM/Android/KMP modules.
    private val mainScope = Regex(
        "^((common|jvm|android)Main)?(api|implementation|compileOnly|runtimeOnly)$|" +
            "^(common|jvm|android)Main(Api|Implementation|CompileOnly|RuntimeOnly)$",
        RegexOption.IGNORE_CASE,
    )

    private fun layer(path: String): String = when {
        path.startsWith(":shared:") -> "shared"
        path.startsWith(":client:") || path == ":app" -> "client"
        path.startsWith(":server:") -> "server"
        else -> "other"
    }

    fun verify(root: Project) {
        val violations = mutableListOf<String>()
        root.subprojects.forEach { project ->
            val from = layer(project.path)
            project.configurations.forEach { conf ->
                val isMain = mainScope.matches(conf.name)
                conf.dependencies.forEach { dep ->
                    if (dep is ProjectDependency) {
                        val to = dep.path
                        val target = layer(to)
                        if (from == "shared" && target != "shared") {
                            violations += "${project.path} (shared) must not depend on $to ($target) [configuration ${conf.name}]"
                        }
                        if (from == "client" && target == "server" || from == "server" && target == "client") {
                            violations += "${project.path} ($from) must not depend on $to ($target): use :shared:protocol [configuration ${conf.name}]"
                        }
                        if (project.path == ":shared:rng" && isMain) {
                            violations += ":shared:rng must have no project dependencies, found $to [configuration ${conf.name}]"
                        }
                        if (project.path == ":shared:engine" && isMain && to !in engineAllowedProjects) {
                            violations += ":shared:engine may depend only on $engineAllowedProjects, found $to [configuration ${conf.name}]"
                        }
                    } else if (project.path == ":shared:engine" && isMain && dep is ExternalModuleDependency) {
                        val isStdlib = dep.group == "org.jetbrains.kotlin" && dep.name.startsWith("kotlin-stdlib")
                        if (!isStdlib) {
                            violations += ":shared:engine must not have external dependencies, found ${dep.group}:${dep.name} [configuration ${conf.name}]"
                        }
                    }
                }
            }
        }
        if (violations.isNotEmpty()) {
            throw GradleException(
                "Architecture violations:\n" + violations.distinct().joinToString("\n") { " - $it" },
            )
        }
    }
}
