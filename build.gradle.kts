plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.google.services) apply false
}

subprojects {
    layout.buildDirectory.set(file("${System.getProperty("java.io.tmpdir")}/miprofe_build/${project.name}"))
}
