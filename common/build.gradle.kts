plugins {
    // No shadow here — common is bundled into platform JARs
    `java-library`
}

java {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
}

kotlin {
    jvmToolchain(8)
}

dependencies {
    // No Minecraft dependencies — platform-agnostic
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("com.moandjiezana.toml:toml4j:0.7.2")
    compileOnly("org.slf4j:slf4j-api:1.7.36")
    api(project(":api"))
}
