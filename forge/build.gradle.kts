plugins {
    id("net.minecraftforge.gradle") version "[6.0,6.2)"
    id("com.gradleup.shadow")
}

kotlin {
    jvmToolchain(17)
}

val forgeMcVersion: String by project
val forgeVersion: String by project

val mcMinor = forgeMcVersion.split(".")[1].filter { it.isDigit() }.toInt()
val compatSourceSet = if (mcMinor >= 20) "compat-1.20" else "compat-pre1.20"
sourceSets.main {
    kotlin.srcDir("src/$compatSourceSet/kotlin")
}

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
    shade(project(":api"))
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
    relocate("com.moandjiezana.toml", "gg.top.minecraft.libs.toml")
    // Remove the intermediate jar so only the shadow jar remains in libs
    doLast {
        val intermediateJar = tasks.jar.get().archiveFile.get().asFile
        if (intermediateJar.exists()) intermediateJar.delete()
    }
}

// Reobfuscate the shadow jar (not the regular jar) so SRG names are correct at runtime
reobf {
    create("shadowJar")
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
