#!/usr/bin/env python3
"""Exercise Android binary API tasks with tiny AARs, without an Android SDK.

Run: python3 scripts/compatibility/test_android_binary_api.py
The fixture uses the repository's Gradle wrapper and shared task configuration.
"""

import hashlib
from pathlib import Path
import shutil
import subprocess
import tempfile
import tomllib

ROOT = Path(__file__).resolve().parents[2]
MODULES = ("engagement-cloud-sdk", "engagement-cloud-sdk-android-fcm", "engagement-cloud-sdk-android-hms")
KOTLIN_VERSION = tomllib.loads((ROOT / "gradle/libs.versions.toml").read_text())["versions"]["kotlin"]
SOURCE = '''package fixture

data class PublicApi(val id: String) {
    fun feature(): String = id
}
internal class NotPublic
'''


def main():
    with tempfile.TemporaryDirectory(prefix="android-binary-api-") as directory:
        fixture = Path(directory)
        (fixture / "gradle").mkdir()
        (fixture / "settings.gradle.kts").write_text(
            'pluginManagement { repositories { gradlePluginPortal(); mavenCentral() } }\n'
            'dependencyResolutionManagement { repositories { mavenCentral() } }\n'
            'rootProject.name = "binary-api-fixture"\n'
            + 'include(' + ', '.join(f'"{m}"' for m in MODULES) + ')\n'
        )
        # Use the same pinned dependencies/task implementation as the SDK.
        shutil.copy2(ROOT / "gradle/libs.versions.toml", fixture / "gradle/libs.versions.toml")
        (fixture / "gradle.properties").write_text(
            "org.gradle.jvmargs=-Xmx1536m\norg.gradle.parallel=false\nkotlin.daemon.jvmargs=-Xmx768m\n"
        )
        (fixture / "build.gradle.kts").write_text('''
plugins {
    kotlin("jvm") version "''' + KOTLIN_VERSION + '''" apply false
}
apply(from = "''' + str(ROOT / "gradle/android-binary-api.gradle.kts") + '''")
''')
        embedded = fixture / "embedded"
        embedded.mkdir()
        (embedded / "EmbeddedApi.java").write_text(
            "package fixture; public class EmbeddedApi { public String bundled() { return \"ok\"; } }"
        )
        subprocess.run(["javac", "--release", "17", "-d", str(embedded), str(embedded / "EmbeddedApi.java")], check=True)
        subprocess.run(["jar", "--create", "--file", str(fixture / "embedded-api.jar"),
                        "-C", str(embedded), "fixture"], check=True)
        for module in MODULES:
            project = fixture / module
            source = project / "src/main/kotlin/PublicApi.kt"
            source.parent.mkdir(parents=True)
            source.write_text(SOURCE)
            bundle = "bundleAndroidMainAar" if module == MODULES[0] else "bundleReleaseAar"
            (project / "build.gradle.kts").write_text('''
plugins { kotlin("jvm") }
kotlin { jvmToolchain(17) }
tasks.register<Zip>("''' + bundle + '''") {
    dependsOn(tasks.named("jar"))
    if (!providers.gradleProperty("fixtureMissingClasses").isPresent) {
        from(tasks.named<Jar>("jar").flatMap { it.archiveFile }) {
            rename { "classes.jar" }
        }
    }
    from(rootProject.layout.projectDirectory.file("embedded-api.jar")) { into("libs") }
    archiveFileName.set("fixture.aar")
    destinationDirectory.set(layout.buildDirectory.dir("outputs/aar"))
}
''')

        def run(task, success=True, configuration_cache=False, extra_args=()):
            cache_flag = "--configuration-cache" if configuration_cache else "--no-configuration-cache"
            result = subprocess.run(
                [str(ROOT / "gradlew"), "-p", str(fixture), task, "--console=plain", cache_flag, *extra_args],
                stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, timeout=240,
            )
            if (result.returncode == 0) != success:
                raise AssertionError(f"Unexpected result for {task}:\n{result.stdout}")
            return result.stdout

        # RED: an absent baseline must fail, not initialize itself.
        missing = run("androidBinaryApiCheck", success=False)
        assert "does not exist" in missing or "Missing Android binary API baseline" in missing, missing
        print("PASS: missing baselines fail closed")
        run("androidBinaryApiDump")
        alias = run(f":{MODULES[0]}:apiDump", extra_args=("--dry-run",))
        assert "androidBinaryApiDump" in alias, alias
        baselines = [fixture / m / "api/android" / f"{m}.api" for m in MODULES]
        for baseline in baselines:
            text = baseline.read_text()
            assert "fixture/PublicApi" in text and "feature" in text and "copy" in text, text
            assert "NotPublic" not in text, text
            assert "fixture/EmbeddedApi" in text and "bundled" in text, text
        before = [hashlib.sha256(p.read_bytes()).hexdigest() for p in baselines]
        run("androidBinaryApiCheck")
        print("PASS: all three AAR APIs include bundled-JAR APIs and unchanged APIs pass")
        run("androidBinaryApiCheck", configuration_cache=True)
        cached = run("androidBinaryApiCheck", configuration_cache=True)
        assert "Reusing configuration cache" in cached, cached
        print("PASS: configuration cache stores and reuses the Android API check")
        source = fixture / MODULES[0] / "src/main/kotlin/PublicApi.kt"
        source.write_text(SOURCE.replace("feature()", "renamedFeature()"))
        removed = run("androidBinaryApiCheck", success=False)
        assert "feature" in removed and "renamedFeature" in removed, removed
        assert before == [hashlib.sha256(p.read_bytes()).hexdigest() for p in baselines]
        print("PASS: renamed method fails with a diff and does not update baselines")
        source.write_text(SOURCE.replace("feature()", "feature(input: Int = 0)"))
        changed = run("androidBinaryApiCheck", success=False)
        assert "feature" in changed, changed
        print("PASS: adding a default argument is detected as a binary API change")
        source.write_text(SOURCE)
        run("androidBinaryApiCheck")
        assert before == [hashlib.sha256(p.read_bytes()).hexdigest() for p in baselines]
        print("PASS: restoring code passes without regenerating baselines")
        baselines[0].write_text("")
        empty = run("androidBinaryApiCheck", success=False)
        assert "empty" in empty.lower(), empty
        print("PASS: empty baselines cannot produce a green check")
        missing_classes = run("androidBinaryApiJar", success=False, extra_args=("-PfixtureMissingClasses=true",))
        assert "missing classes.jar" in missing_classes, missing_classes
        print("PASS: an AAR without classes.jar cannot produce a green input")


if __name__ == "__main__":
    main()
