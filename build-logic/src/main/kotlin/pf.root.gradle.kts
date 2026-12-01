plugins {
    base
    id("org.jetbrains.kotlinx.kover")
}

// Fail the build early when module-dependency rules are broken.
gradle.projectsEvaluated {
    ArchitectureRules.verify(rootProject)
}

// Aggregated coverage report: ./gradlew koverHtmlReport
// Intermediate parent projects (:shared, :client, :server) and :benchmark have no Kover variant.
dependencies {
    subprojects
        .filter { it.childProjects.isEmpty() && it.path != ":benchmark" }
        .forEach { kover(it) }
}
