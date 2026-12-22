import com.gtnewhorizons.retrofuturagradle.modutils.ModUtils

buildscript {
    dependencies {
        classpath(files(rootProject.buildscript.configurations.getByName("classpath")))
    }
}

// The settings page for Pintonium (src/pintonium): a Celeritas fork for Cleanroom that keeps Celeritas's mod id and
// package names but has an older settings API. Its own source set is compiled against Pintonium, without Celeritas
// (whose classes have the same names), and goes into the jar with the main classes. compat.celeritas.CeleritasCompat
// loads it only when the installed Celeritas has Pintonium's API.

val modUtils = extensions.getByType<ModUtils>()
val sourceSets = extensions.getByType<SourceSetContainer>()
val main = sourceSets.getByName("main")
val pintonium = sourceSets.create("pintonium")

dependencies {
    add(pintonium.compileOnlyConfigurationName, modUtils.deobfuscate("curse.maven:pintonium-1549315:${providers.gradleProperty("pintonium_file_id").get()}"))
}
pintonium.compileClasspath += main.output + main.compileClasspath.filter { !it.name.startsWith("celeritas-") }
main.runtimeClasspath += pintonium.output
tasks.named<Jar>("jar") { from(pintonium.output) }
tasks.withType<Jar>().matching { it.name == "sourcesJar" }.configureEach { from(pintonium.allSource) }

if (providers.gradleProperty("enable_modern_java_syntax").get().toBoolean()) {
    // Same compiler as the main classes (build.gradle.kts): JvmDowngrader downgrades the jar afterwards.
    val modernJavaVersion = providers.gradleProperty("modern_java_version").orElse("25").get().trim().toInt()
    val toolchains = extensions.getByType<JavaToolchainService>()
    tasks.named<JavaCompile>(pintonium.compileJavaTaskName) {
        javaCompiler.set(toolchains.compilerFor { languageVersion.set(JavaLanguageVersion.of(modernJavaVersion)) })
        options.release.set(modernJavaVersion)
    }
    // JvmDowngrader looks up the classes the downgraded code uses: here Pintonium's, which main's classpath lacks
    tasks.withType<xyz.wagyourtail.jvmdg.gradle.task.DowngradeJar>().configureEach {
        classpath = classpath + configurations.getByName(pintonium.compileClasspathConfigurationName)
    }
}
