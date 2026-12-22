import com.gtnewhorizons.retrofuturagradle.modutils.ModUtils

buildscript {
    // Make the project's plugin types available to this applied Kotlin script.
    dependencies {
        classpath(files(rootProject.buildscript.configurations.getByName("classpath")))
    }
}

val modUtils = extensions.getByType<ModUtils>()

repositories {
    // build.gradle.kts adds CleanroomMC and Maven Central. RFG adds Forge and Mojang.
    exclusiveContent {
        forRepository { maven("https://curse.cleanroommc.com") { name = "CleanroomCurseMaven" } }
        filter { includeGroup("curse.maven") }
    }
    exclusiveContent {
        forRepository { maven("https://api.modrinth.com/maven") { name = "Modrinth" } }
        filter { includeGroup("maven.modrinth") }
    }
    exclusiveContent {
        forRepository { maven("https://maven.taumc.org/releases") { name = "TauMC" } }
        filter { includeGroup("org.embeddedt.celeritas") }
    }
    if (providers.gradleProperty("enable_maven_local").orElse("false").get().toBoolean()) mavenLocal()
}

dependencies {
    // Celeritas's settings API (org.taumc.celeritas.api.*), Java 8 build. Celeritas shades this module unrelocated, so
    // these are the classes the settings page links against at runtime; it is only loaded when Celeritas is installed.
    add("compileOnly", "org.embeddedt.celeritas:celeritas-common:${providers.gradleProperty("celeritas_common_version").get()}:downgraded-8") {
        isTransitive = false
    }
    // The Forge 1.12.2 Celeritas jar, which is not on any Maven: libs/celeritas-*.jar (built from Celeritas's forge122
    // project). It's an SRG jar whose mixins target SRG names directly (no refmap), so only the obfuscated runs
    // (runObfClient) can load it; runClient runs the mod on vanilla rendering.
    // -Pobf_celeritas_jar=<path> runs another Celeritas build instead (e.g. the one an add-on in obf_extra_mods expects).
    val celeritasJar = providers.gradleProperty("obf_celeritas_jar").orNull?.trim()?.takeIf(String::isNotEmpty)
    add("obfuscatedRuntimeClasspath", if (celeritasJar != null) files(celeritasJar) else fileTree("libs") { include("celeritas-*.jar") })
    // More release (SRG) jars for the obfuscated run only, for trying the mod alongside them, e.g. Celeritas Extra:
    //   ./gradlew runObfClient -Pobf_extra_mods="../Celeritas-Extra/build/libs/celeritasextra-x.y.z.jar"
    // Paths separated by ';', relative to this project.
    providers.gradleProperty("obf_extra_mods").orNull?.split(';')?.map(String::trim)?.filter(String::isNotEmpty)?.let {
        add("obfuscatedRuntimeClasspath", files(it))
    }

    // SRG Mod (deobfuscated by RFG): add("implementation", modUtils.deobfuscate("curse.maven:had-enough-items-557549:4543375"))
    // Local SRG Mod: add("compileOnly", modUtils.deobfuscate(files("libs/other-mod.jar")))
    // MCP development jar: add("implementation", "group:artifact:version:dev")
    // Ordinary library: add("implementation", "group:artifact:version")
    // Shaded library (enable_shadow=true): add("shade", "group:artifact:version")
    // Relocation rules go in extra.gradle.kts.
}
