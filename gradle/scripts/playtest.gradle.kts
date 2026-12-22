import com.gtnewhorizons.retrofuturagradle.mcp.ReobfuscatedJar
import com.gtnewhorizons.retrofuturagradle.minecraft.RunMinecraftTask
import org.gradle.api.tasks.SourceSetContainer

buildscript {
    // Make the project's plugin task types available to this applied Kotlin script.
    dependencies {
        classpath(files(rootProject.buildscript.configurations.getByName("classpath")))
    }
}

// Playtests: scripted checks inside the real game (src/playtest; the scripts are listed in its Director).
// Like the original mod's src/playtest, they are compiled on every build but only go into the jar for a playtest run:
//   ./gradlew runObfClient -Pplaytest=all     (or pens, screen, page, extra, fork, actinium, perf, baseline, showcase, profile)
// The run fails when a check fails. Without -Pplaytest the jar, and so every release, has no playtest classes.

val sourceSets = extensions.getByType<SourceSetContainer>()
val main = sourceSets.getByName("main")
val playtest = sourceSets.create("playtest") {
    compileClasspath += main.output + main.compileClasspath
}

if (providers.gradleProperty("enable_modern_java_syntax").get().toBoolean()) {
    // Same compiler as the main classes (build.gradle.kts): JvmDowngrader downgrades the jar afterwards.
    val modernJavaVersion = providers.gradleProperty("modern_java_version").orElse("25").get().trim().toInt()
    val toolchains = extensions.getByType<JavaToolchainService>()
    tasks.named<JavaCompile>(playtest.compileJavaTaskName) {
        javaCompiler.set(toolchains.compilerFor { languageVersion.set(JavaLanguageVersion.of(modernJavaVersion)) })
        options.release.set(modernJavaVersion)
    }
}
// Every build compiles the playtests, so a change that breaks them shows up right away.
tasks.named("assemble") { dependsOn(playtest.classesTaskName) }

val script = providers.gradleProperty("playtest").orElse("").get().trim().let { if (it == "true") "all" else it }
val scripts = listOf("all", "pens", "screen", "page", "extra", "fork", "actinium", "perf", "baseline", "showcase", "profile")
if (script.isNotEmpty()) {
    require(script in scripts) { "Unknown playtest script '$script'. Scripts: ${scripts.joinToString()}" }
    val publishing = gradle.startParameter.taskNames.any { it.contains("publish", ignoreCase = true) }
    require(!publishing) { "-Pplaytest puts the playtest classes into the jar: never publish such a build." }

    tasks.named<Jar>("jar") { from(playtest.output) }
    // A playtest jar must never pass for a release one.
    tasks.named<ReobfuscatedJar>("reobfJar") { archiveClassifier.set("playtest") }

    listOf("runClient", "runObfClient").forEach { runName ->
        tasks.named<RunMinecraftTask>(runName) {
            extraJvmArgs.add("-Dceleritas_density_culling.playtest=$script")
            // baseline: the same timings with the mod's mixins not applied, i.e. as if the mod were not installed
            if (script == "baseline") extraJvmArgs.add("-Dceleritas_density_culling.playtest.nohooks=true")
            // a fixed window size, so that the screenshots and frame times compare between runs
            extraArgs.addAll("--width", "1280", "--height", "720")
            // the game writes its results into its own run folder (resolved when the run starts)
            fun results() = (this as JavaExec).workingDir.resolve("playtest/$script.txt")
            doFirst { results().delete() }
            doLast {
                val results = results()
                if (!results.isFile) throw GradleException("The playtest wrote no results ($results): see the game log.")
                val lines = results.readLines()
                lines.forEach { logger.lifecycle(it) }
                val failed = lines.filter { it.startsWith("FAIL ") }
                if (failed.isNotEmpty()) throw GradleException("${failed.size} playtest check(s) failed:\n" + failed.joinToString("\n"))
                if (lines.none { it.startsWith("CHECKS ") }) throw GradleException("The playtest did not finish: see the game log.")
            }
        }
    }
}
