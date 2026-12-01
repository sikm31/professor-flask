plugins {
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

// Applied on top of pf.android.application / pf.android.library.
dependencies {
    add("implementation", pfLibs.findLibrary("hilt-android").get())
    add("ksp", pfLibs.findLibrary("hilt-compiler").get())
}
