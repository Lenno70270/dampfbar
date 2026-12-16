import java.util.Properties

plugins {
    id("net.fabricmc.fabric-loom") version "1.20.2"
}

// One code base for several game versions: shared code in src/main, the bits that differ in
// src/v<version>, version numbers in versions/<version>.properties.
val mc = property("mc").toString()
val versionProps = Properties().apply { file("versions/$mc.properties").inputStream().use { load(it) } }
fun vp(name: String): String = versionProps.getProperty(name) ?: error("versions/$mc.properties: $name missing")
val mcVersion = vp("minecraft_version")
version = "${property("mod_version")}+mc$mcVersion"
group = property("maven_group").toString()

base {
    archivesName.set(property("archives_base_name").toString())
}

// Versions close enough to another share its folder (src_dir in the properties).
sourceSets["main"].java.srcDir("src/v${versionProps.getProperty("src_dir") ?: mc}/java")

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
}

dependencies {
    "minecraft"("com.mojang:minecraft:$mcVersion")
    implementation("net.fabricmc:fabric-loader:${versionProps.getProperty("fabric_loader_version") ?: property("fabric_loader_version")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${vp("fabric_api_version")}")
}

tasks.processResources {
    val props = mapOf("version" to version.toString(), "minecraft_dep" to vp("minecraft_dep"))
    inputs.properties(props)
    filesMatching("fabric.mod.json") { expand(props) }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

// Automated in-game test: fake players smoke in front of the camera, screenshots of every step.
fabricApi {
    configureTests {
        createSourceSet.set(true)
        modId.set("dampfbar-gametest")
        enableGameTests.set(false)
        enableClientGameTests.set(true)
        eula.set(true)
        clearRunDirectory.set(true)
    }
}

tasks.matching { it.name == "runClientGameTest" }.configureEach {
    (this as JavaExec).systemProperty("dampfbar.relay", "ws://127.0.0.1:18100/ws")
    // 26.4 starts on Vulkan, which loses the device in the test window here: test on OpenGL.
    versionProps.getProperty("test_graphics")?.let { (this as JavaExec).args("--graphicsBackend", it) }
}
