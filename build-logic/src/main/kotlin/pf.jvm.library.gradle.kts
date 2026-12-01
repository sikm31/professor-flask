plugins {
    id("org.jetbrains.kotlin.jvm")
    id("pf.kover")
}

kotlin {
    jvmToolchain(PfBuild.JVM_TOOLCHAIN)
}

dependencies {
    testImplementation(platform(pfLibs.findLibrary("junit-bom").get()))
    testImplementation(pfLibs.findLibrary("kotlin-test").get())
    testRuntimeOnly(pfLibs.findLibrary("junit-platform-launcher").get())
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
