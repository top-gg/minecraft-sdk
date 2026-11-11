plugins {
    id("com.gradleup.shadow")
}

val spigotApiVersion = property("spigotApiVersion") as String

kotlin {
    jvmToolchain(8)
}

repositories {
    maven("https://hub.spigotmc.org/nexus/content/repositories/snapshots/")
    maven("https://hub.spigotmc.org/nexus/content/groups/public/")
}

dependencies {
    compileOnly("org.spigotmc:spigot-api:$spigotApiVersion")
    shade(project(":common"))
}

tasks.jar {
    enabled = false
}

tasks.shadowJar {
    archiveBaseName = "Topgg-Bukkit"
    archiveClassifier = ""
    // The jar has no NMS references, so Paper 1.20.5+ can load it without remapping.
    manifest.attributes("paperweight-mappings-namespace" to "mojang")
}
