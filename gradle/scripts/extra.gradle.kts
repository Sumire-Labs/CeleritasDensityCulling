import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

buildscript {
    // Make the project's plugin task types available to this applied Kotlin script.
    dependencies {
        classpath(files(rootProject.buildscript.configurations.getByName("classpath")))
    }
}

// Project-specific customizations. Applied after the template scripts.
// With enable_shadow=true:
// tasks.named<ShadowJar>("shadowJar") {
//     relocate("org.example.library", "${providers.gradleProperty("root_package").get()}.internal.library")
// }

// The settings page for Pintonium (src/pintonium), compiled against Pintonium's own settings API.
apply(from = "gradle/scripts/pintonium.gradle.kts")
// The settings page for Actinium (src/actinium), compiled against Actinium's copy of the settings API.
apply(from = "gradle/scripts/actinium.gradle.kts")

// In-game playtests (src/playtest): only part of the jar with -Pplaytest=<script>.
apply(from = "gradle/scripts/playtest.gradle.kts")
