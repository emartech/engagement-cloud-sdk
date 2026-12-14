buildscript {
    dependencies {
        classpath("com.android.tools.build:gradle:${property("agpVersion")}")
    }
}

plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.jetbrainsCompose) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinMultiplatformLibrary) apply false
    alias(libs.plugins.kotlin) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.dokka) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.buildConfig) apply false
    alias(libs.plugins.googleServices) apply false
    alias(libs.plugins.agconnect) apply false
    alias(libs.plugins.mavenPublish) apply false
    alias(libs.plugins.dotenv)
}

val sdkVersion = System.getenv("VERSION_OVERRIDE") ?: "4.0.0-LOCAL"

allprojects {
	extra["SDK_VERSION"] = sdkVersion
}

// Run a Detekt task in every module; each one applies ec.detekt. The Makefile's detekt targets call these.
val detektModules = subprojects.map { it.path }
mapOf(
    "detektAll" to "detekt",
    "detektFormatAll" to "detektFormat",
    "detektBaselineAll" to "detektBaseline",
    "detektFiles" to "detektFiles",
).forEach { (aggregate, moduleTask) ->
    tasks.register(aggregate) {
        group = "verification"
        description = "Runs $moduleTask in every module that applies ec.detekt."
        dependsOn(detektModules.map { "$it:$moduleTask" })
    }
}
