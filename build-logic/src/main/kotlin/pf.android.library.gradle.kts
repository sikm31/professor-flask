plugins {
    id("com.android.library")
    id("pf.kover")
}

android {
    namespace = pfNamespace
    compileSdk = PfBuild.COMPILE_SDK

    defaultConfig {
        minSdk = PfBuild.MIN_SDK
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

kotlin {
    jvmToolchain(PfBuild.JVM_TOOLCHAIN)
}

dependencies {
    testImplementation(platform(pfLibs.findLibrary("junit-bom").get()))
    testImplementation(pfLibs.findLibrary("kotlin-test-junit5").get())
    testRuntimeOnly(pfLibs.findLibrary("junit-platform-launcher").get())
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
