plugins {
    id("pf.android.test")
}

android {
    targetProjectPath = ":app"
    // Measures the non-debuggable, R8-enabled `benchmark` build type of :app.
    experimentalProperties["android.experimental.self-instrumenting"] = true
}

dependencies {
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.runner)
    implementation(libs.androidx.test.uiautomator)
}

androidComponents {
    beforeVariants(selector().all()) {
        // Only the benchmark variant is meaningful for macrobenchmarks.
        it.enable = it.buildType == "benchmark"
    }
}
