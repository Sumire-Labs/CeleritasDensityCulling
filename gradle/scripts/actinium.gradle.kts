import com.gtnewhorizons.retrofuturagradle.modutils.ModUtils

buildscript {
    dependencies {
        classpath(files(rootProject.buildscript.configurations.getByName("classpath")))
    }
}

// The settings page for Actinium (src/actinium): the Celeritas successor for Cleanroom, with no celeritas mod id but a
// copy of Celeritas's settings API under dhj.embeddedt.embeddium. Its own source set is compiled against Actinium and
// goes into the jar with the main classes. The mod entry loads it only when Actinium is installed.

val modUtils = extensions.getByType<ModUtils>()
val sourceSets = extensions.getByType<SourceSetContainer>()
val main = sourceSets.getByName("main")
val actinium = sourceSets.create("actinium")

dependencies {
    add(actinium.compileOnlyConfigurationName, modUtils.deobfuscate("curse.maven:actinium-1650442:${providers.gradleProperty("actinium_file_id").get()}"))
}
actinium.compileClasspath += main.output + main.compileClasspath.filter { !it.name.startsWith("celeritas-") }
main.runtimeClasspath += actinium.output
tasks.named<Jar>("jar") { from(actinium.output) }
tasks.withType<Jar>().matching { it.name == "sourcesJar" }.configureEach { from(actinium.allSource) }

if (providers.gradleProperty("enable_modern_java_syntax").get().toBoolean()) {
    // Same compiler as the main classes (build.gradle.kts): JvmDowngrader downgrades the jar afterwards.
    val modernJavaVersion = providers.gradleProperty("modern_java_version").orElse("25").get().trim().toInt()
    val toolchains = extensions.getByType<JavaToolchainService>()
    tasks.named<JavaCompile>(actinium.compileJavaTaskName) {
        javaCompiler.set(toolchains.compilerFor { languageVersion.set(JavaLanguageVersion.of(modernJavaVersion)) })
        options.release.set(modernJavaVersion)
    }
    // JvmDowngrader looks up the classes the downgraded code uses: here Actinium's, which main's classpath lacks
    tasks.withType<xyz.wagyourtail.jvmdg.gradle.task.DowngradeJar>().configureEach {
        classpath = classpath + configurations.getByName(actinium.compileClasspathConfigurationName)
    }
}
