plugins {
    id("com.android.application")
    id("pf.kover")
}

android {
    namespace = pfNamespace
    compileSdk = PfBuild.COMPILE_SDK

    defaultConfig {
        applicationId = PfBuild.ROOT_PACKAGE
        minSdk = PfBuild.MIN_SDK
        targetSdk = PfBuild.TARGET_SDK
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        // Same as release (R8, not debuggable) but signed with the debug key so it can be installed
        // locally; used by :benchmark for frame-timing measurements.
        create("benchmark") {
            initWith(getByName("release"))
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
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
