import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import net.fabricmc.loom.api.LoomGradleExtensionAPI
import net.fabricmc.loom.task.RemapJarTask

val mcVersion = property("mcVersion") as String
fun keyed(name: String) = "$name.$mcVersion".let {
    findProperty(it) as String? ?: error("fabric/gradle.properties has no $it, so Fabric cannot build for Minecraft $mcVersion")
}
val mcRange = keyed("mcRange")
val fabricLoaderVersion = property("fabricLoaderVersion") as String
val fabricApiVersion = findProperty("fabricApiVersion") as String? ?: keyed("fabricApiVersion")

fun versionOf(value: String) = value.split('.').map(String::toInt).let { KotlinVersion(it[0], it[1], it.getOrElse(2) { 0 }) }
val mc = versionOf(mcVersion)

// Minecraft 26.x ships unobfuscated; older versions are remapped from Mojang mappings.
val remap = mc.major < 26

apply(plugin = if (remap) "net.fabricmc.fabric-loom-remap" else "net.fabricmc.fabric-loom")
apply(plugin = "com.gradleup.shadow")

val modConfiguration = if (remap) "modImplementation" else "implementation"

kotlin {
    jvmToolchain(if (mc.major >= 26) 25 else if (mc >= versionOf("1.20.5")) 21 else 17)
    // Each threshold swaps in the code for the Minecraft API that changed at that version.
    sourceSets.named("main") {
        for (threshold in listOf("1.19", "1.20", "1.21.11")) {
            kotlin.srcDir(if (mc >= versionOf(threshold)) "src/since-$threshold/kotlin" else "src/before-$threshold/kotlin")
        }
    }
}

dependencies {
    "minecraft"("com.mojang:minecraft:$mcVersion")
    if (remap) "mappings"(project.the<LoomGradleExtensionAPI>().officialMojangMappings())
    modConfiguration("net.fabricmc:fabric-loader:$fabricLoaderVersion")
    modConfiguration("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")
    "shade"(project(":common"))
}

tasks.processResources {
    inputs.property("mcRange", mcRange)
    filesMatching("fabric.mod.json") { filter { it.replace("@mcRange@", mcRange) } }
}

val jarName = "Topgg-Fabric-$version+mc$mcVersion.jar"
val shadowJar = tasks.named<ShadowJar>("shadowJar")
// Only the release jar goes to build/libs, so a glob there cannot pick up an unshaded or unmapped jar.
val devlibs = layout.buildDirectory.dir("devlibs")
tasks.jar { destinationDirectory.set(devlibs) }
if (remap) {
    shadowJar.configure { destinationDirectory.set(devlibs) }
    tasks.named<RemapJarTask>("remapJar") {
        inputFile.set(shadowJar.flatMap { it.archiveFile })
        archiveFileName.set(jarName)
    }
} else {
    shadowJar.configure { archiveFileName.set(jarName) }
}
