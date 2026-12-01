plugins {
    id("pf.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.shared.engine)
        }
        commonTest.dependencies {
            implementation(projects.shared.rng)
        }
    }
}
