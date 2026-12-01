plugins {
    id("pf.android.library")
    id("pf.android.compose")
    id("pf.android.hilt")
}

dependencies {
    implementation(projects.shared.engine)
    implementation(projects.client.render)
    implementation(projects.client.input)
    implementation(projects.client.data)

    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.kotlinx.coroutines.test)
}
