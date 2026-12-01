pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google\\.android.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google\\.android.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
    }
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "professor-flask"

include(
    // shared
    ":shared:engine",
    ":shared:rng",
    ":shared:replay",
    ":shared:protocol",
    ":shared:bot",
    // client
    ":app",
    ":client:render",
    ":client:input",
    ":client:ui",
    ":client:data",
    ":client:net",
    ":client:audio",
    // server
    ":server:gateway",
    ":server:auth",
    ":server:matchmaking",
    ":server:match",
    ":server:rating",
    ":server:daily",
    ":server:storage",
    ":server:admin",
    // perf
    ":benchmark",
)
