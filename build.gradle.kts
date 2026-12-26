buildscript {
    dependencies {
        // Overrides the Kotlin version bundled with AGP, which must match the Compose plugin.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
