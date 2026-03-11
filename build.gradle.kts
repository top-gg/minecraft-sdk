plugins {
    kotlin("jvm") version "2.1.0" apply false
    id("com.gradleup.shadow") version "8.3.6" apply false
    id("fabric-loom") version "1.11.8" apply false
}

val modVersion: String by project
val modName: String by project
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
    apply(plugin = "org.jetbrains.kotlin.jvm")

    repositories {
        mavenCentral()
    }

    dependencies {
        "implementation"(kotlin("stdlib"))
    }

    tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
        compilerOptions {
            freeCompilerArgs.add("-Xjvm-default=all")
        }
    }

    tasks.withType<ProcessResources> {
        val props = mapOf(
            "version" to modVersion,
            "name" to modName,
        )
        inputs.properties(props)
        filesMatching(listOf("plugin.yml", "fabric.mod.json", "META-INF/mods.toml", "META-INF/neoforge.mods.toml", "META-INF/sponge_plugins.json")) {
            expand(props)
        }
    }
}
