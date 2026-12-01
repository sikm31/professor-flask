plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("pf.kover")
}

kotlin {
    jvmToolchain(PfBuild.JVM_TOOLCHAIN)
    explicitApi()

    jvm()

    android {
        namespace = pfNamespace
        compileSdk = PfBuild.COMPILE_SDK
        minSdk = PfBuild.MIN_SDK
        withHostTest {}
    }

    sourceSets {
        commonTest.dependencies {
            implementation(pfLibs.findLibrary("kotlin-test").get())
        }
    }
}

dependencies {
    // JUnit Platform for both jvmTest and androidHostTest.
    add("jvmTestImplementation", platform(pfLibs.findLibrary("junit-bom").get()))
    add("jvmTestRuntimeOnly", pfLibs.findLibrary("junit-platform-launcher").get())
    add("androidHostTestImplementation", platform(pfLibs.findLibrary("junit-bom").get()))
    add("androidHostTestRuntimeOnly", pfLibs.findLibrary("junit-platform-launcher").get())
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
