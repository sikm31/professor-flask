plugins {
    id("com.android.test")
}

android {
    namespace = pfNamespace
    compileSdk = PfBuild.COMPILE_SDK

    defaultConfig {
        minSdk = PfBuild.MIN_SDK
        targetSdk = PfBuild.TARGET_SDK
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildTypes {
        // Only the instrumentation APK is debuggable; the measured app is the non-debuggable `benchmark` build type.
        create("benchmark") {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }
}

kotlin {
    jvmToolchain(PfBuild.JVM_TOOLCHAIN)
}
