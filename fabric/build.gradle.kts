plugins {
    id("fabric-loom")
}

kotlin {
    jvmToolchain(17)
}

val fabricMcVersion: String by project
val yarnVersion: String by project
val fabricLoaderVersion: String by project
val fabricApiVersion: String by project

val mcMinor = fabricMcVersion.split(".")[1].filter { it.isDigit() }.toInt()
val compatSourceSet = if (mcMinor >= 20) "compat-1.20" else "compat-pre1.20"
sourceSets.main {
    kotlin.srcDir("src/$compatSourceSet/kotlin")
}

repositories {
    maven("https://maven.fabricmc.net/")
}

dependencies {
    minecraft("com.mojang:minecraft:$fabricMcVersion")
    mappings("net.fabricmc:yarn:$yarnVersion:v2")
    modImplementation("net.fabricmc:fabric-loader:$fabricLoaderVersion")
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")

    implementation(project(":common"))
    include(project(":common"))
    include(project(":api"))

    // Bundle transitive dependencies from common
    include("com.squareup.okhttp3:okhttp:4.12.0")
    include("com.squareup.okio:okio:3.6.0")
    include("com.squareup.okio:okio-jvm:3.6.0")
    include("com.google.code.gson:gson:2.11.0")
    include("com.moandjiezana.toml:toml4j:0.7.2")

    // Bundle Kotlin stdlib into the jar
    include(kotlin("stdlib"))
}

tasks.jar {
    archiveClassifier.set("dev")
}

tasks.remapJar {
    archiveFileName.set("Topgg-Fabric-${project.version}+mc${fabricMcVersion}.jar")
}

