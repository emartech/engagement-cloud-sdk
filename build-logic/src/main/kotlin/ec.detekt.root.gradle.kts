// Root-project Detekt tasks: one aggregate per module task, and the merged SARIF report for GitHub code scanning.
// Applied only to the root project; every module applies ec.detekt (or ec.detekt.samples) itself.
// Like ec.detekt, this script imports Detekt classes instead of using a `plugins {}` block (see there).
import dev.detekt.gradle.report.ReportMergeTask

// Run a Detekt task in every module. The Makefile's detekt targets call these.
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

// GitHub's upload-sarif accepts one run per tool and category, so the per-module SARIF files are merged into one.
val detektSarif = tasks.register<ReportMergeTask>("detektSarif") {
    group = "verification"
    description = "Merges the SARIF reports of all modules into build/reports/detekt/detekt.sarif."
    input.from(subprojects.map { it.layout.buildDirectory.file("reports/detekt/detekt.sarif") })
    output = layout.buildDirectory.file("reports/detekt/detekt.sarif")
}
// The merge finalizes every module's `detekt` task, not detektAll: when a module fails on findings, Gradle skips
// detektAll and with it any finalizer attached to it, but the merged file must exist exactly then.
// With `--continue` (the Makefile passes it) the merge sees the reports of all modules.
subprojects {
    tasks.configureEach {
        if (name == "detekt") finalizedBy(detektSarif)
    }
}
