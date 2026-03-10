plugins {
    id("com.gradleup.shadow")
}

kotlin {
    jvmToolchain(21)
}

repositories {
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    implementation(project(":common"))
    compileOnly("io.papermc.paper:paper-api:1.21.4-R0.1-SNAPSHOT")
}

tasks.shadowJar {
    relocate("kotlin", "gg.top.minecraft.libs.kotlin")
    relocate("kotlinx", "gg.top.minecraft.libs.kotlinx")
    archiveBaseName.set("topgg-spigot")
    archiveClassifier.set("")
}

tasks.jar {
    enabled = false
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
