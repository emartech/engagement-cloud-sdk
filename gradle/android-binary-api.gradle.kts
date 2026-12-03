import kotlinx.validation.KotlinApiBuildTask
import kotlinx.validation.KotlinApiCompareTask
import org.gradle.api.artifacts.VersionCatalogsExtension
import java.util.jar.JarEntry
import java.util.jar.JarInputStream
import java.util.jar.JarOutputStream
import java.util.zip.ZipFile

buildscript {
    repositories { mavenCentral() }
    dependencies {
        classpath(project.extensions.getByType<VersionCatalogsExtension>()
            .named("libs").findLibrary("binary-compatibility-validator").get())
    }
}

// BCV's automatic Android wiring expects a "release" Kotlin compilation. AGP's
// new KMP target has "main", and built-in Kotlin does not apply kotlin-android.
// Use BCV's JVM tasks explicitly, with the classes actually packaged in each AAR.
@CacheableTask
abstract class AndroidBinaryApiJar : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val aarFile: RegularFileProperty

    @get:OutputFile
    abstract val outputJar: RegularFileProperty

    @TaskAction
    fun collectClasses() {
        val classes = sortedMapOf<String, ByteArray>()
        ZipFile(aarFile.get().asFile).use { aar ->
            check(aar.getEntry("classes.jar") != null) { "AAR is missing classes.jar" }
            val jars = aar.entries().asSequence().filter {
                !it.isDirectory && (it.name == "classes.jar" ||
                    (it.name.startsWith("libs/") && it.name.endsWith(".jar")))
            }.sortedBy { it.name }.toList()
            for (jar in jars) {
                JarInputStream(aar.getInputStream(jar)).use { input ->
                    var entry = input.nextJarEntry
                    while (entry != null) {
                        val name = entry.name
                        if (!entry.isDirectory && name.endsWith(".class") && !name.startsWith("META-INF/")) {
                            check(!name.startsWith("/") && name.split('/').none { it == ".." }) {
                                "Invalid class entry in AAR: $name"
                            }
                            val bytes = input.readBytes()
                            val previous = classes.putIfAbsent(name, bytes)
                            check(previous == null || previous.contentEquals(bytes)) {
                                "Conflicting bundled classes in AAR: $name"
                            }
                        }
                        entry = input.nextJarEntry
                    }
                }
            }
        }
        check(classes.isNotEmpty()) { "AAR contains no JVM classes; refusing an empty API input" }
        val output = outputJar.get().asFile
        output.parentFile.mkdirs()
        JarOutputStream(output.outputStream()).use { jar ->
            for ((name, bytes) in classes) {
                jar.putNextEntry(JarEntry(name).apply { time = 0 })
                jar.write(bytes)
                jar.closeEntry()
            }
        }
    }
}

val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")
val runtimeDependencies = listOf(
    "binary-compatibility-validator", "binary-api-asm", "binary-api-asm-tree", "binary-api-kotlin-metadata",
).map { catalog.findLibrary(it).get() }
val allChecks = tasks.register("androidBinaryApiCheck") {
    group = "verification"
    description = "Compare the three Android AAR binary APIs with committed baselines."
}
val allDumps = tasks.register("androidBinaryApiDump") {
    group = "other"
    description = "Explicitly update Android binary API baselines; review the resulting diff."
}
tasks.matching { it.name == "check" }.configureEach { dependsOn(allChecks) }

val aarTasks = mapOf(
    ":engagement-cloud-sdk" to "bundleAndroidMainAar",
    ":engagement-cloud-sdk-android-fcm" to "bundleReleaseAar",
    ":engagement-cloud-sdk-android-hms" to "bundleReleaseAar",
)
gradle.projectsEvaluated {
    aarTasks.forEach { (path, bundleTaskName) ->
        val library = project(path)
        val moduleName = library.name
        // Each library owns its resolver: a root-project Configuration cannot be
        // safely resolved from another project under Gradle 9 configuration caching.
        val binaryApiRuntime = library.configurations.create("androidBinaryApiRuntime") {
            isCanBeConsumed = false
            isCanBeResolved = true
            description = "Isolated JVM binary API validator runtime; not an SDK dependency."
        }
        runtimeDependencies.forEach { library.dependencies.add(binaryApiRuntime.name, it) }
        val bundle = library.tasks.named(bundleTaskName)
        val collect = library.tasks.register<AndroidBinaryApiJar>("androidBinaryApiJar") {
            aarFile.set(library.layout.file(bundle.map { it.outputs.files.singleFile }))
            outputJar.set(library.layout.buildDirectory.file("binary-api/android/classes.jar"))
        }
        val build = library.tasks.register<KotlinApiBuildTask>("androidBinaryApiBuild") {
            inputJar.set(collect.flatMap { it.outputJar })
            outputApiFile.set(library.layout.buildDirectory.file("binary-api/android/$moduleName.api"))
            runtimeClasspath.from(binaryApiRuntime)
            // No package allowlist or generated-class exclusions: public binary API
            // stays protected, including public declarations marked InternalSdkApi.
            doLast {
                check((this as KotlinApiBuildTask).outputApiFile.get().asFile.readText().isNotBlank()) {
                    "Generated Android binary API is empty"
                }
            }
        }
        val baseline = library.layout.projectDirectory.file("api/android/$moduleName.api")
        val checkApi = library.tasks.register<KotlinApiCompareTask>("androidBinaryApiCheck") {
            projectApiFile.set(baseline)
            generatedApiFile.set(build.flatMap { it.outputApiFile })
            doFirst {
                val api = this as KotlinApiCompareTask
                check(api.projectApiFile.get().asFile.isFile) {
                    "Missing Android binary API baseline. Run ./gradlew androidBinaryApiDump and review the files."
                }
                check(api.projectApiFile.get().asFile.readText().isNotBlank()) { "Android binary API baseline is empty" }
                check(api.generatedApiFile.get().asFile.readText().isNotBlank()) { "Generated Android binary API is empty" }
            }
        }
        val dump = library.tasks.register<Copy>("androidBinaryApiDump") {
            from(build.flatMap { it.outputApiFile })
            into(library.layout.projectDirectory.dir("api/android"))
        }
        // BCV's stock failure message suggests :<module>:apiDump. Keep that
        // explicit update command valid; it covers Android only in this slice.
        library.tasks.register("apiDump") { dependsOn(dump) }
        library.tasks.matching { it.name == "check" }.configureEach { dependsOn(checkApi) }
        allChecks.configure { dependsOn(checkApi) }
        allDumps.configure { dependsOn(dump) }
    }
}
