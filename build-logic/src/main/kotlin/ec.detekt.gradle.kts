// Shared Detekt setup: plain (source-only) analysis of every Kotlin source set plus the module's
// build scripts, one baseline per module, and a ktlint-only `detektFormat` task.
// The rules and their reasons live in config/detekt/detekt.yml.
import dev.detekt.gradle.Detekt
import dev.detekt.gradle.extensions.DetektExtension
import dev.detekt.gradle.plugin.DetektPlugin

// Applied imperatively: a `plugins {}` block would make Gradle apply the Detekt plugin while generating
// accessors for build-logic, and that needs the Kotlin Gradle plugin, which only the consuming build provides.
apply<DetektPlugin>()

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
val repoRoot = isolated.rootProject.projectDirectory
val detektConfigDir = repoRoot.dir("config/detekt")

// KMP source sets live in src/<set>/kotlin; the Android library modules keep Kotlin in src/main/java.
val kotlinSources = fileTree("src") { include("*/kotlin/**/*.kt", "*/java/**/*.kt") }
val buildScripts = fileTree(".") { include("*.gradle.kts") }

configure<DetektExtension> {
    toolVersion = libs.findVersion("detekt").get().requiredVersion
    source.setFrom(kotlinSources, buildScripts)
    config.setFrom(detektConfigDir.file("detekt.yml"))
    baseline = detektConfigDir.file("baseline/${project.name}.xml")
    basePath = repoRoot
    parallel = true
    buildUponDefaultConfig = true
}

dependencies {
    "detektPlugins"(libs.findLibrary("detekt-compose").get())
    "detektPlugins"(libs.findLibrary("detekt-ktlint").get())
}

tasks.withType<Detekt>().configureEach {
    // detektFormat rewrites files; the analysis tasks write the reports.
    val writesReports = name != "detektFormat"
    reports {
        sarif.required = writesReports
        markdown.required = writesReports
        html.required = writesReports
        checkstyle.required = false
    }
}

// Only the ktlint wrapper goes on the format task's plugin classpath: other rule sets autocorrect too, and
// Compose's ModifierWithoutDefault crashes the run when it rewrites a file.
val detektFormatPlugins = configurations.dependencyScope("detektFormatPlugins")
val detektFormatPluginsClasspath = configurations.resolvable("detektFormatPluginsClasspath") {
    extendsFrom(detektFormatPlugins.get())
}
dependencies {
    detektFormatPlugins(libs.findLibrary("detekt-ktlint").get())
}

tasks.register<Detekt>("detektFormat") {
    group = "formatting"
    description = "Rewrites Kotlin sources and build scripts with the ktlint rules from detekt.yml."
    setSource(kotlinSources + buildScripts)
    config.setFrom(detektConfigDir.file("detekt.yml"), detektConfigDir.file("detekt-format.yml"))
    basePath = repoRoot.asFile.absolutePath
    pluginClasspath.setFrom(detektFormatPluginsClasspath)
    // Serial on purpose: parallel autocorrect gives the same result, but took 4 min instead of 20 s on engagement-cloud-sdk.
    parallel = false
    buildUponDefaultConfig = true
    disableDefaultRuleSets = true
    autoCorrect = true
    // Findings that ktlint cannot fix are reported by `detekt`; formatting itself always succeeds.
    ignoreFailures = true
}
