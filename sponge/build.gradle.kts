plugins {
    id("org.spongepowered.gradle.plugin") version "2.3.0"
    id("com.gradleup.shadow")
}

kotlin {
    jvmToolchain(21)
}

val mcVersion: String by project
val spongeApiVersion: String by project
val modVersion: String by project
val modName: String by project

repositories {
    maven("https://repo.spongepowered.org/repository/maven-public/")
}

sponge {
    apiVersion(spongeApiVersion)
    license("MIT")
    loader {
        name(org.spongepowered.gradle.plugin.config.PluginLoaders.JAVA_PLAIN)
        version("1.0")
    }
    plugin("topgg") {
        displayName(modName)
        entrypoint("gg.top.minecraft.sponge.TopggSpongePlugin")
        description("Top.gg server statistics and integration plugin")
        dependency("spongeapi") {
            loadOrder(org.spongepowered.plugin.metadata.model.PluginDependency.LoadOrder.AFTER)
            optional(false)
        }
    }
}

dependencies {
    implementation(project(":common"))
    compileOnly("org.slf4j:slf4j-api:1.7.36")
}

tasks.shadowJar {
    relocate("kotlin", "gg.top.minecraft.libs.kotlin")
    relocate("kotlinx", "gg.top.minecraft.libs.kotlinx")
    relocate("okhttp3", "gg.top.minecraft.libs.okhttp3")
    relocate("okio", "gg.top.minecraft.libs.okio")
    relocate("com.google.gson", "gg.top.minecraft.libs.gson")
    relocate("com.moandjiezana.toml", "gg.top.minecraft.libs.toml")
    archiveFileName.set("Topgg-Sponge-${project.version}+mc${mcVersion}.jar")
}

tasks.jar {
    enabled = false
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
