// ec.detekt for the sample apps: the shared rules plus the relaxed overlay in config/detekt/detekt-samples.yml.
import dev.detekt.gradle.extensions.DetektExtension

// Applied imperatively for the same reason as in ec.detekt.
apply(plugin = "ec.detekt")

configure<DetektExtension> {
    config.from(isolated.rootProject.projectDirectory.file("config/detekt/detekt-samples.yml"))
}
