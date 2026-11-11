plugins {
    id("com.gradleup.shadow")
}

val mcVersion = property("mcVersion") as String
val spongeApiVersion = property("spongeApiVersion") as String

kotlin {
    jvmToolchain(
        when (spongeApiVersion.substringBefore('.').toInt()) {
            in 9..10 -> 17
            in 11..18 -> 21
            else -> 25
        },
    )
}

repositories {
    maven("https://repo.spongepowered.org/repository/maven-public/")
}

dependencies {
    compileOnly("org.spongepowered:spongeapi:$spongeApiVersion")
    shade(project(":common"))
}

tasks.processResources {
    inputs.property("spongeApiVersion", spongeApiVersion)
    filesMatching("META-INF/sponge_plugins.json") { filter { it.replace("@spongeApiVersion@", spongeApiVersion) } }
}

tasks.jar {
    enabled = false
}

tasks.shadowJar {
    archiveFileName = "Topgg-Sponge-$version+mc$mcVersion.jar"
}
