import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    kotlin("jvm") version "2.4.21" apply false
    id("com.gradleup.shadow") version "9.6.1" apply false
    id("net.fabricmc.fabric-loom") version "1.19.4" apply false
    id("net.fabricmc.fabric-loom-remap") version "1.19.4" apply false
    id("net.minecraftforge.gradle") version "7.0.40" apply false
    id("net.minecraftforge.renamer") version "1.1.8" apply false
    id("net.neoforged.moddev") version "2.0.148" apply false
    id("net.neoforged.moddev.legacyforge") version "2.0.148" apply false
}

val modVersion = property("modVersion") as String
val modName = property("modName") as String
val buildSha: String? = findProperty("buildSha") as String?

val fullVersion = if (buildSha != null) "$modVersion-dev.$buildSha" else modVersion

allprojects {
    group = "gg.top.minecraft"
    version = fullVersion

    repositories {
        mavenCentral()
    }
}

subprojects {
    if (name != "api") apply(plugin = "org.jetbrains.kotlin.jvm")

    tasks.withType<KotlinCompile>().configureEach {
        compilerOptions.jvmDefault.set(JvmDefaultMode.NO_COMPATIBILITY)
    }

    plugins.withId("com.gradleup.shadow") {
        val shade = configurations.create("shade")
        configurations.named("implementation") { extendsFrom(shade) }

        tasks.named<ShadowJar>("shadowJar") {
            configurations.set(listOf(shade))
            relocate("kotlin", "gg.top.minecraft.libs.kotlin")
            relocate("kotlinx", "gg.top.minecraft.libs.kotlinx")
            relocate("okhttp3", "gg.top.minecraft.libs.okhttp3")
            relocate("okio", "gg.top.minecraft.libs.okio")
            relocate("com.google.gson", "gg.top.minecraft.libs.gson")
            exclude(
                "**/module-info.class",
                "META-INF/versions/*/module-info.class",
                "org/jetbrains/annotations/**",
                "org/intellij/lang/annotations/**",
                "com/google/errorprone/**",
                "META-INF/maven/**",
            )
            mergeServiceFiles()
        }
    }

    tasks.withType<ProcessResources>().configureEach {
        val props = mapOf(
            "version" to fullVersion,
            "name" to modName,
        )
        inputs.properties(props)
        filesMatching(
            listOf(
                "plugin.yml",
                "fabric.mod.json",
                "META-INF/mods.toml",
                "META-INF/neoforge.mods.toml",
                "META-INF/sponge_plugins.json",
            ),
        ) {
            expand(props)
        }
    }
}
