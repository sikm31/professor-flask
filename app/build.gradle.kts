plugins {
    id("pf.android.application")
    id("pf.android.compose")
    id("pf.android.hilt")
}

dependencies {
    implementation(projects.shared.engine)
    implementation(projects.client.render)
    implementation(projects.client.input)
    implementation(projects.client.ui)
    implementation(projects.client.data)
    implementation(projects.client.net)
    implementation(projects.client.audio)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
}
