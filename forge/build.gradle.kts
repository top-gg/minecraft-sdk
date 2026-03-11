plugins {
    id("net.minecraftforge.gradle") version "[6.0,6.2)"
    id("com.gradleup.shadow")
}

val forgeMcVersion: String by project
val forgeVersion: String by project

minecraft {
    mappings("official", forgeMcVersion)

    runs {
        create("server") {
            workingDirectory(project.file("run"))
            args("--nogui")
        }
    }
}

val shade: Configuration by configurations.creating
configurations.implementation.get().extendsFrom(shade)

dependencies {
    minecraft("net.minecraftforge:forge:$forgeMcVersion-$forgeVersion")
    shade(project(":common"))
    shade(kotlin("stdlib"))
}

// Keep jar enabled so ForgeGradle's reobfJar can process it.
// Then shadowJar bundles the reobfed jar with shaded deps.
tasks.shadowJar {
    configurations = listOf(shade)
    archiveFileName.set("Topgg-Forge-${project.version}+mc${forgeMcVersion}.jar")
    relocate("kotlin", "gg.top.minecraft.libs.kotlin")
    relocate("kotlinx", "gg.top.minecraft.libs.kotlinx")
    relocate("okhttp3", "gg.top.minecraft.libs.okhttp3")
    relocate("okio", "gg.top.minecraft.libs.okio")
    relocate("com.google.gson", "gg.top.minecraft.libs.gson")
    // Depend on reobfJar so the jar is reobfuscated before we shadow it
    dependsOn("reobfJar")
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
