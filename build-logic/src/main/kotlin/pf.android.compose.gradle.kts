plugins {
    id("org.jetbrains.kotlin.plugin.compose")
}

// Applied on top of pf.android.library or pf.android.application (the Android plugin must be applied first).

dependencies {
    val bom = platform(pfLibs.findLibrary("androidx-compose-bom").get())
    add("implementation", bom)
    add("implementation", pfLibs.findLibrary("androidx-compose-ui").get())
    add("implementation", pfLibs.findLibrary("androidx-compose-foundation").get())
    add("implementation", pfLibs.findLibrary("androidx-compose-material3").get())
    add("implementation", pfLibs.findLibrary("androidx-compose-ui-tooling-preview").get())
    add("debugImplementation", pfLibs.findLibrary("androidx-compose-ui-tooling").get())
}
