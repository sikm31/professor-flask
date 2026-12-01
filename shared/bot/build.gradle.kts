plugins {
    id("pf.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.shared.engine)
            implementation(projects.shared.rng)
        }
    }
}
