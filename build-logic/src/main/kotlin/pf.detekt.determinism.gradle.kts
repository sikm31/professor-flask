plugins {
    id("io.gitlab.arturbosch.detekt")
}

// Determinism rules for :shared:engine and :shared:rng (no Float/Double, no random/time sources).
// Float/Double cannot be expressed through detekt's ForbiddenImport/ForbiddenMethodCall alone,
// so the verifyDeterminism task covers them with a source scan.
detekt {
    buildUponDefaultConfig = false
    allRules = false
    config.setFrom(rootProject.file("config/detekt/determinism.yml"))
    source.setFrom(
        files(
            "src/commonMain",
            "src/jvmMain",
            "src/androidMain",
        ),
    )
}

val verifyDeterminism = tasks.register<DeterminismScanTask>("verifyDeterminism") {
    sources.from(
        fileTree(layout.projectDirectory) {
            include("src/commonMain/**/*.kt", "src/jvmMain/**/*.kt", "src/androidMain/**/*.kt")
        },
    )
}

tasks.named("check") {
    dependsOn(tasks.named("detekt"), verifyDeterminism)
}
