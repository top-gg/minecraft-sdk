plugins {
    id("net.neoforged.moddev") version "2.0.42-beta"
    id("com.gradleup.shadow")
}

kotlin {
    jvmToolchain(21)
}

val mcVersion: String by project
val neoforgeVersion: String by project

val shade: Configuration by configurations.creating
configurations.implementation.get().extendsFrom(shade)

repositories {
    maven("https://maven.neoforged.net/releases")
}

neoForge {
    version = neoforgeVersion

    runs {
        register("server") {
            server()
        }
    }

    mods {
        register("topgg") {
            sourceSet(sourceSets.main.get())
        }
    }
}

dependencies {
    shade(project(":common"))
    shade(project(":api"))
    shade(kotlin("stdlib"))
}

tasks.shadowJar {
    configurations = listOf(shade)
    archiveFileName.set("Topgg-NeoForge-${project.version}+mc${mcVersion}.jar")
    relocate("kotlin", "gg.top.minecraft.libs.kotlin")
    relocate("kotlinx", "gg.top.minecraft.libs.kotlinx")
    relocate("okhttp3", "gg.top.minecraft.libs.okhttp3")
    relocate("okio", "gg.top.minecraft.libs.okio")
    relocate("com.google.gson", "gg.top.minecraft.libs.gson")
    relocate("com.moandjiezana.toml", "gg.top.minecraft.libs.toml")
}

tasks.jar {
    enabled = false
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
