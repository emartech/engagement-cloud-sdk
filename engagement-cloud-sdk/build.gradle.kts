@file:OptIn(ExperimentalKotlinGradlePluginApi::class)

import co.touchlab.kmmbridge.KmmBridgeExtension
import co.touchlab.skie.configuration.DefaultArgumentInterop
import co.touchlab.skie.configuration.EnumInterop
import co.touchlab.skie.configuration.FlowInterop
import co.touchlab.skie.configuration.SealedInterop
import com.android.build.gradle.internal.lint.AndroidLintAnalysisTask
import com.github.gmazzo.buildconfig.BuildConfigTask
import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.KotlinMultiplatform
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation
import java.util.Base64

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.kotlinMultiplatformLibrary)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.dokka)
    alias(libs.plugins.ksp)
    alias(libs.plugins.buildConfig)
    alias(libs.plugins.mokkery)
    alias(libs.plugins.skie)
    alias(libs.plugins.sqlDelight)
    alias(libs.plugins.mavenPublish)
    alias(libs.plugins.kmmbridge) apply false
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.jetbrainsCompose)
}

val isMac = System.getProperty("os.name").contains("Mac", ignoreCase = true)
if (isMac) {
    apply(plugin = "co.touchlab.kmmbridge")
}

group = "com.sap.engagement-cloud"
version = project.extra["SDK_VERSION"] as String

kotlin {
    // Explicit API mode (warning level for now): every public declaration needs an explicit visibility modifier and
    // return type, so nothing becomes public API by accident. Switch to explicitApi() once the warnings are fixed.
    explicitApiWarning()

    compilerOptions {
        // Pinned independently of the compiler version: consumers need at least this Kotlin compiler (languageVersion)
        // and standard library (apiVersion). Raising either is a breaking change, see COMPATIBILITY.md.
        languageVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_3)
        apiVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_3)
        freeCompilerArgs.add("-opt-in=com.sap.ec.InternalSdkApi")
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
    // Tests are not published, so they use the compiler's language version (Mokkery's API needs context parameters).
    targets.configureEach {
        compilations.configureEach {
            if (name.contains("test", ignoreCase = true)) {
                compileTaskProvider.configure {
                    compilerOptions.languageVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_4)
                }
            }
        }
    }
    jvmToolchain(17)

    // Binary compatibility validation (official KGP feature), see COMPATIBILITY.md.
    // Covers Android and the KLib targets (iOS + JS). Reference dumps: api/
    // Run with -Pjs.variant=canvas (the JS variant published to Maven); the html variant has a different JS ABI.
    @OptIn(ExperimentalAbiValidation::class)
    abiValidation {
        filters {
            exclude {
                annotatedWith.add("com.sap.ec.InternalSdkApi")
            }
        }
    }

    android {
        namespace = "com.sap.ec"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()

        androidResources {
            enable = true
        }

        withHostTest {
            isIncludeAndroidResources = true
        }

        withDeviceTest {
            instrumentationRunner = "com.sap.ec.SdkTestInstrumentationRunner"
            execution = "HOST"
        }
    }

    val jsVariant = project.findProperty("js.variant")?.toString() ?: "html"
    println("Building JS variant: $jsVariant")

    js(IR) {
        browser {
            commonWebpackConfig {
                // The html core is loaded by the engagement-cloud-sdk.js entry script (jsHtml resources),
                // so it must not take the entry script's file name.
                outputFileName = if (jsVariant == "html") "engagement-cloud-sdk-core.js" else "engagement-cloud-sdk-core-$jsVariant.js"
                cssSupport {
                    enabled.set(false)
                }
            }
            webpackTask {
                mode =
                    org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpackConfig.Mode.PRODUCTION
            }
            testTask {
                useKarma {
                    useChromeHeadless()
                    environment("TZ", "Europe/Budapest")
                }
            }
        }
        binaries.executable()

        compilerOptions {
            moduleKind.set(org.jetbrains.kotlin.gradle.dsl.JsModuleKind.MODULE_ES)
            sourceMap.set(true)
            sourceMapEmbedSources.set(org.jetbrains.kotlin.gradle.dsl.JsSourceMapEmbedMode.SOURCE_MAP_SOURCE_CONTENT_NEVER)
            freeCompilerArgs.addAll(
                listOf(
                    // Experimental: enables @JsExport of suspend functions as JS async functions (Kotlin 2.3+)
                    "-Xenable-suspend-function-exporting",
                    "-Xir-dce",
                    "-Xir-minimized-member-names=true",
                    "-Xir-per-module-output-name=false",
                    "-Xpartial-linkage=enable"
                )
            )
        }
        generateTypeScriptDefinitions()

        compilations["main"].packageJson {
            name = "@sap/engagement-cloud-sdk"
            customField("version", version)
            customField("description", "SAP Engagement Cloud SDK for Web")
            customField("license", "Apache-2.0")
            customField(
                "repository", mapOf(
                    "type" to "git",
                    "url" to "git+https://github.com/emartech/engagement-cloud-sdk.git"
                )
            )
            customField(
                "publishConfig", mapOf(
                    "registry" to "https://registry.npmjs.org"
                )
            )
            customField(
                "homepage",
                "https://emartech.github.io/engagement-cloud-sdk/docs/index.html"
            )
            customField(
                "author", mapOf(
                    "name" to "SAP"
                )
            )
            customField(
                "keywords", listOf(
                    "sap",
                    "engagement-cloud",
                    "engagement cloud",
                    "sdk",
                    "push-notifications",
                    "push notifications",
                    "in-app-messaging",
                    "in app messaging",
                    "analytics",
                    "embedded messaging"
                )
            )
        }
    }

    applyDefaultHierarchyTemplate()

    listOf(
        iosX64(),
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        if (isMac) {
            iosTarget.binaries.framework {
                baseName = "EngagementCloudSDK"
                isStatic = false
            }
        }
    }

    sourceSets {
        val commonMain by getting {
            dependencies {
                implementation(libs.kotlinx.datetime)
                implementation(libs.koin.core)
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.okio)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.ktor.client.core)
                implementation(project.dependencies.platform(libs.cryptography))
                implementation(libs.cryptography.core)
                implementation(libs.compose.runtime)
                implementation(libs.androidx.paging.common)
                implementation(libs.androidx.paging.compose)
            }
        }
        val commonTest by getting {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.koin.test)
                implementation(libs.ktor.client.mock)
                implementation(libs.kotest.framework.engine)
                implementation(libs.kotest.assertions.core)
                implementation(libs.kotest.assertions.table)
                implementation(libs.kotlinx.coroutines.test)
            }
        }
        val commonComposeMain by creating {
            dependsOn(commonMain)
            dependencies {
                implementation(libs.compose.foundation)
                implementation(libs.compose.material)
                implementation(libs.compose.ui)
                implementation(libs.compose.resources)
                implementation(libs.compose.plugin.ui.tooling.preview)
                implementation(libs.compose.material.icons)
                implementation(libs.androidx.lifecycle.runtime)

                implementation(libs.compose.adaptive)
                implementation(libs.compose.adaptive.navigation)
                implementation(libs.compose.ui.backhandler)
            }
        }
        val commonComposeTest by creating {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.compose.ui.test)
            }
        }
        val androidMain by getting {
            dependsOn(commonComposeMain)
            dependencies {
                implementation(libs.koin.android)
                implementation(libs.kotlinx.datetime)
                implementation(libs.kotlinx.coroutines.android)
                implementation(libs.ktor.client.android)
                implementation(libs.androidx.core.ktx)
                implementation(libs.cryptography.provider.jdk)
                implementation(libs.startup.runtime)
                implementation(libs.androidx.lifecycle.common)
                implementation(libs.androidx.lifecycle.process)
                implementation(libs.androidx.appcompat)
                implementation(libs.sqlDelight.android)
                implementation(libs.google.play.services.location)
                implementation(libs.compose.ui.tooling.preview)
                implementation(libs.compose.ui.tooling)
                implementation(libs.androidx.paging.runtime)
            }
        }

        val androidHostTest by getting {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.mockk.android)
            }
        }
        val androidDeviceTest by getting {
            dependsOn(commonComposeTest)
            dependencies {
                implementation(libs.compose.ui.test.manifest)
                implementation(libs.kotlin.test)
                implementation(libs.koin.test)
                implementation(libs.mockk.android)
                implementation(libs.androidx.runner)
                implementation(libs.androidx.test.junit)
                implementation(libs.kotest.assertions.core)
                implementation(libs.kotest.assertions.table)
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.okio.fakefilesystem)
            }
        }
        if (isMac) {
            val iosMain by getting {
                dependsOn(commonComposeMain)
                dependencies {
                    implementation(libs.ktor.client.apple)
                    implementation(libs.cryptography.provider.apple)
                    implementation(libs.sqlDelight.native)
                }
            }
            val iosTest by getting {
                // Same sources as commonComposeTest, but not via dependsOn: a second root source set in this
                // compilation makes Mokkery generate its module property twice (signature clash on Kotlin/Native).
                kotlin.srcDir("src/commonComposeTest/kotlin")
                dependencies {
                    implementation(libs.kotlin.test)
                    implementation(libs.compose.ui.test)
                    implementation(libs.kotest.assertions.table)
                    implementation(libs.kotlinx.coroutines.test)
                }
            }
        }

        val jsMain by getting {
            dependencies {
                implementation(libs.ktor.client.js)
                implementation(libs.kotlin.wrapper.browser)
                implementation(libs.cryptography.provider.webcrypto)
                implementation(npm( "bowser", libs.versions.bowser.get()))
                // Used by webpack.config.d/optimization.js; no longer a transitive dependency of webpack (Kotlin 2.4+).
                implementation(devNpm("terser-webpack-plugin", libs.versions.terserWebpackPlugin.get()))
            }
        }

        val jsTest by getting {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.kotest.assertions.table)
                implementation(libs.kotlinx.coroutines.test)
            }
        }

        val jsHtml by creating {
            dependsOn(commonMain)
            dependencies {
                implementation(libs.compose.html.core)
                implementation(libs.compose.html.svg)
                implementation(libs.kotlin.wrapper.browser)
            }
        }

        when (jsVariant) {
            "html" -> jsMain.dependsOn(jsHtml)
            "canvas" -> jsMain.dependsOn(commonComposeMain)
            else -> error("Invalid js.variant: $jsVariant. Use 'html' or 'canvas'")
        }

    }
}

run {
    val androidTarget = (kotlin as org.gradle.api.plugins.ExtensionAware).extensions
        .findByType(com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget::class.java)
        ?: error("Android KMP library target not found")
    androidTarget.optimization.consumerKeepRules.publish = true
    androidTarget.optimization.consumerKeepRules.file("proguard-rules.pro")
}

buildConfig {
    packageName("com.sap.ec.core.device")
    buildConfigField("String", "VERSION_NAME", "\"$version\"")
}

afterEvaluate {
    tasks.withType<AndroidLintAnalysisTask>()
        .configureEach {
            mustRunAfter(tasks.withType<BuildConfigTask>())
        }
}

sqldelight {
    databases {
        create("SapEngagementCloudDB") {
            packageName.set("com.sap.ec.sqldelight")
        }
    }
}

tasks.withType<app.cash.sqldelight.gradle.SqlDelightTask>().configureEach {
    doLast {
        outputDirectory.get().asFile.walk()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                file.writeText(
                    file.readText()
                        .replace("public data class Events", "internal data class Events")
                        .replace(
                            "public interface SapEngagementCloudDB",
                            "internal interface SapEngagementCloudDB"
                        )
                        .replace("public class EventsQueries", "internal class EventsQueries")
                )
            }
    }
}

tasks.register<Exec>("sdkLoaderTest") {
    group = "verification"
    description = "Run Node.js tests using the built-in node:test runner"

    workingDir = projectDir

    commandLine(
        "npm",
        "test",
    )
}

if (isMac) {
    extensions.configure<KmmBridgeExtension>("kmmbridge") {
        frameworkName.set("EngagementCloudSDK")
        val spmBuildType = System.getenv("SPM_BUILD") ?: "dev"
        when (spmBuildType) {
            "dev" -> {
                println("Building for local SPM development")
                spm()
            }

            "release" -> {
                println("Building for release")
                // XCFramework build only - CI workflow handles GitHub Release upload and Package.swift generation
            }

            else -> {
                println("Unknown SPM build type: $spmBuildType. Defaulting to local SPM development.")
            }
        }
    }
}

skie {
    features {
        group {
            DefaultArgumentInterop.Enabled(true)
            EnumInterop.Enabled(true)
            SealedInterop.Enabled(true)
            FlowInterop.Enabled(true)
        }
    }

    build {
        if (project.findProperty("ENABLE_PUBLISHING") == "true") {
            enableSwiftLibraryEvolution = true
            produceDistributableFramework()
        }
    }

    analytics {
        disableUpload.set(true)
    }
}

if (project.findProperty("ENABLE_PUBLISHING") == "true") {
    publishing {
        repositories {
            maven {
                name = "GitHubPackages"
                url =
                    uri("https://maven.pkg.github.com/${System.getenv("GITHUB_REPO") ?: "emartech/engagement-cloud-sdk"}")
                credentials {
                    username = System.getenv("GITHUB_ACTOR")
                    password = System.getenv("GITHUB_TOKEN")
                }
            }
        }
    }
}


mavenPublishing {
    configure(KotlinMultiplatform(javadocJar = JavadocJar.None()))
    if (project.findProperty("PROMOTE_TO_MAVEN_CENTRAL") == "true") {
        publishToMavenCentral()
    }
    if (project.hasProperty("signing.keyId") || System.getenv("GPG_PRIVATE_KEY") != null) {
        signAllPublications()
    }

    coordinates(group.toString(), "engagement-cloud-sdk", version.toString())

    pom {
        name = "SAP Engagement Cloud SDK"
        description = "SAP Engagement Cloud SDK"
        inceptionYear = "2025"
        url = "https://github.com/emartech/engagement-cloud-sdk/"
        licenses {
            license {
                name = "Apache License 2.0"
                url = "https://github.com/emartech/engagement-cloud-sdk/blob/main/LICENSE"
                distribution = "https://github.com/emartech/engagement-cloud-sdk/blob/main/LICENSE"
            }
        }
        developers {
            developer {
                id = "sap"
                name = "SAP"
                url = "https://sap.com"
            }
        }
        scm {
            url = "https://github.com/emartech/engagement-cloud-sdk"
            connection = "scm:git:https://github.com/emartech/engagement-cloud-sdk.git"
            developerConnection = "scm:git:https://github.com/emartech/engagement-cloud-sdk.git"
        }
    }
}

tasks {
    register("base64EnvToFile") {
        val propertyName = providers.gradleProperty("propertyName")
        val filePath = providers.gradleProperty("file")
        val base64Content = propertyName.flatMap { providers.environmentVariable(it) }
        val projectDir = layout.projectDirectory.asFile

        doLast {
            val name = propertyName.orNull
                ?: throw IllegalArgumentException("Property 'propertyName' is not provided.")
            val file = filePath.orNull
                ?: throw IllegalArgumentException("Property 'file' is not provided.")
            val base64String = base64Content.orNull
                ?: throw IllegalArgumentException("Environment variable '$name' is not set.")
            val decodedBytes = Base64.getDecoder().decode(base64String)

            projectDir.resolve(file).writeBytes(decodedBytes)
        }
    }
}

tasks.withType<ProcessResources> {
    outputs.upToDateWhen { false }  // always run this task to ensure the file is updated with the correct version
    val sdkVersion = version.toString()
    val isSnapshot = sdkVersion.contains("-")
    filesMatching("**/engagement-cloud-sdk.js") {
        val targetPath =
            if (isSnapshot) "/snapshots/engagement-cloud-sdk-core.js" else "/${sdkVersion}/engagement-cloud-sdk-core.js"
        println("Replacing fallback core URL with $targetPath in ${this.path}")
        filter { line ->
            line.replace("/latest/engagement-cloud-sdk-core.js", targetPath)
        }
    }
}