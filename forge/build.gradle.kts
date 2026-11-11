import org.apache.tools.ant.filters.ReplaceTokens

plugins {
    id("net.minecraftforge.gradle")
    id("net.minecraftforge.renamer")
    id("com.gradleup.shadow")
}

val mcVersion = property("mcVersion") as String

// A -P override wins over the value forge/gradle.properties keys by Minecraft version.
fun versioned(name: String) = findProperty(name) as String? ?: findProperty("$name.$mcVersion") as String?
    ?: error("forge/gradle.properties has no $name.$mcVersion")
val forgeVersion = versioned("forgeVersion")
val loaderVersionRange = versioned("loaderVersionRange")
val mcVersionRange = versioned("mcVersionRange")

val mc = mcVersion.split('.').map(String::toInt).let { KotlinVersion(it[0], it[1], it.getOrElse(2) { 0 }) }
fun since(major: Int, minor: Int, patch: Int = 0) = mc >= KotlinVersion(major, minor, patch)

// Forge runs on SRG member names up to 1.20.4, on official names from 1.20.5 and 26.x ships unobfuscated.
val srgRuntime = !since(1, 20, 5)

kotlin {
    jvmToolchain(if (since(26, 0)) 25 else if (since(1, 20, 5)) 21 else 17)
    sourceSets.main {
        kotlin.srcDir(if (since(1, 21, 6)) "src/eventbus7/kotlin" else "src/eventbus6/kotlin")
        kotlin.srcDir(if (since(1, 20)) "src/chat-supplier/kotlin" else "src/chat-component/kotlin")
        kotlin.srcDir(if (since(1, 21, 11)) "src/permission-api/kotlin" else "src/permission-level/kotlin")
        kotlin.srcDir(if (since(26, 0)) "src/modlist-static/kotlin" else "src/modlist-instance/kotlin")
    }
}

// One build directory serves every Minecraft version, and incremental state from another version goes stale.
tasks.compileKotlin { incremental = false }

minecraft {
    if (!since(26, 0)) mappings("official", mcVersion)
}

repositories {
    minecraft.mavenizer(this)
    maven(fg.forgeMaven)
    maven(fg.minecraftLibsMaven)
}

dependencies {
    implementation(minecraft.dependency("net.minecraftforge:forge:$mcVersion-$forgeVersion"))
    shade(project(":common"))
}

tasks.processResources {
    val tokens = mapOf("loaderVersionRange" to loaderVersionRange, "mcVersionRange" to mcVersionRange)
    inputs.properties(tokens)
    // The root build already expands ${version} and ${name}, and its template engine rejects unknown names.
    filesMatching("META-INF/mods.toml") { filter<ReplaceTokens>("tokens" to tokens) }
}

// The shaded jar is the only artifact, so build/libs holds just the runnable jar.
tasks.jar { enabled = false }

tasks.shadowJar {
    archiveBaseName = "Topgg-Forge"
    archiveVersion = "$version+mc$mcVersion"
    archiveClassifier = ""
    // The shaded META-INF/versions entries are all excluded, and Forge 1.18.2 fails on a Multi-Release jar without them.
    addMultiReleaseAttribute = false
}

if (srgRuntime) {
    // Only the renamer reads the official-named jar; its output still lands in build/libs.
    tasks.shadowJar { destinationDirectory = layout.buildDirectory.dir("tmp/official") }
    renamer.mappings(minecraft.dependency.toSrgFile)
    renamer.classes(tasks.shadowJar) { archiveClassifier = "" }
}
