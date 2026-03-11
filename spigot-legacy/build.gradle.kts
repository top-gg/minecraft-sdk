plugins {
    id("com.gradleup.shadow")
}

repositories {
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    implementation(project(":common"))
    compileOnly("com.destroystokyo.paper:paper-api:1.16.5-R0.1-SNAPSHOT")
    compileOnly("org.slf4j:slf4j-api:1.7.36")
}

kotlin {
    jvmToolchain(8)
}

tasks.shadowJar {
    relocate("kotlin", "gg.top.minecraft.libs.kotlin")
    relocate("kotlinx", "gg.top.minecraft.libs.kotlinx")
    archiveFileName.set("Topgg-Spigot-Legacy-${project.version}.jar")
}

tasks.jar {
    enabled = false
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
