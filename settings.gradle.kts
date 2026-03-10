pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/")
        maven("https://maven.neoforged.net/releases")
        maven("https://repo.spongepowered.org/repository/maven-public/")
    }
}

rootProject.name = "topgg-minecraft"

include("common")
include("spigot")
include("spigot-legacy")
include("fabric")
include("neoforge")
include("sponge")
