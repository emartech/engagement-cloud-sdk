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

// Fast loop for one or a few files: `-Pdetekt.files=a.kt,b.kt` (comma- or space-separated, relative to the
// repository root or absolute). Each module analyses the requested files that are among its own sources.
// The lambdas capture only locals: a reference to a script property would break the configuration cache.
val requestedFiles = run {
    val root = repoRoot.asFile
    providers.gradleProperty("detekt.files").map { value ->
        value.split(Regex("[,\\s]+")).filter(String::isNotBlank).map { path ->
            File(path).let { if (it.isAbsolute) it else root.resolve(path) }.canonicalFile
        }.toSet()
    }.orElse(emptySet())
}

val detektExtension = the<DetektExtension>()
tasks.register<Detekt>("detektFiles") {
    group = "verification"
    description = "Runs detekt on the files passed in -Pdetekt.files, with the module's config and baseline."
    val wanted = requestedFiles
    setSource((kotlinSources + buildScripts).filter { it.canonicalFile in wanted.get() })
    config.setFrom(detektExtension.config)
    baseline = detektExtension.baseline
    basePath = repoRoot.asFile.absolutePath
    parallel = true
    buildUponDefaultConfig = true
}

// The root project's merged SARIF report (detektSarif) finalizes every module's `detekt` task, not detektAll: when a
// module fails on findings, Gradle skips detektAll and with it any finalizer attached to it, but the merged file must
// exist exactly then. With `--continue` (the Makefile passes it) the merge sees the reports of all modules.
tasks.named("detekt") { finalizedBy(":detektSarif") }
