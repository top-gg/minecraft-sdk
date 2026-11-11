import org.apache.tools.ant.filters.ReplaceTokens

plugins {
    id("net.neoforged.moddev")
    id("com.gradleup.shadow")
}

val mcVersion = property("mcVersion") as String

// A -P override wins over the value neoforge/gradle.properties keys by Minecraft version.
fun versioned(name: String) = findProperty(name) as String? ?: findProperty("$name.$mcVersion") as String?
    ?: error("neoforge/gradle.properties has no $name.$mcVersion")
val neoforgeVersion = versioned("neoforgeVersion")
val ranges = mapOf(
    "mcVersionRange" to versioned("mcVersionRange"),
    "neoforgeVersionRange" to versioned("neoforgeVersionRange"),
)

// KotlinVersion compares numerically, so year-based 26.x sorts after 1.21.x.
fun parseVersion(version: String) = version.split('.').map(String::toInt).let { KotlinVersion(it[0], it[1], it.getOrElse(2) { 0 }) }
val mc = parseVersion(mcVersion)

kotlin {
    jvmToolchain(if (mc.major >= 26) 25 else 21)
    sourceSets.main {
        kotlin.srcDir(if (mc >= parseVersion("1.21.11")) "src/compat-1.21.11/kotlin" else "src/compat-pre1.21.11/kotlin")
    }
}

neoForge {
    enable {
        version = neoforgeVersion
        // Compiling against binary-patched Minecraft skips the slow decompile and recompile.
        isDisableRecompilation = true
    }
}

dependencies {
    shade(project(":common"))
}

tasks.processResources {
    inputs.properties(ranges)
    // The root build owns ${} expansion, so the per-build ranges use @tokens@.
    filesMatching("META-INF/neoforge.mods.toml") {
        filter<ReplaceTokens>("tokens" to ranges)
    }
}

// The shaded jar is the only artifact, so build/libs holds just the runnable jar.
tasks.jar { enabled = false }

tasks.shadowJar {
    archiveBaseName = "Topgg-NeoForge"
    archiveVersion = "$version+mc$mcVersion"
    archiveClassifier = ""
}
