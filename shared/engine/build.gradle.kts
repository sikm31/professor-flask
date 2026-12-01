plugins {
    id("pf.kmp.library")
    id("pf.detekt.determinism")
}

kotlin {
    android {
        // Device (instrumented) tests, needed for the golden tests that must also run on Android (T17).
        withDeviceTest {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.shared.rng)
        }

        // One resource folder and one `readTestResource` actual for every test target.
        val sharedResources = layout.projectDirectory.dir("src/sharedTestResources")
        val sharedJvmLike = layout.projectDirectory.dir("src/sharedTestJvmLike/kotlin")
        listOf("jvmTest", "androidHostTest", "androidDeviceTest").forEach { name ->
            named(name) {
                resources.srcDir(sharedResources)
                kotlin.srcDir(sharedJvmLike)
            }
        }

        named("androidDeviceTest") {
            dependsOn(commonTest.get())
            dependencies {
                implementation(libs.androidx.test.runner)
                implementation(libs.androidx.test.ext.junit)
            }
        }
    }
}
