// DampfBar for 1.21.11: this game version is still obfuscated, so it needs the remapping Loom
// and Mojang's mappings. Same shared code as the main build (../src/main), plus src/v1.21.11.
plugins {
    id("fabric-loom") version "1.20.2"
}

val mcVersion = "1.21.11"
version = "0.1.0+mc$mcVersion"
group = "de.lenno"
base { archivesName.set("dampfbar") }

sourceSets["main"].java.setSrcDirs(listOf("../src/main/java", "../src/v1.21.11/java"))
sourceSets["main"].resources.setSrcDirs(listOf("../src/main/resources"))

java {
    toolchain { languageVersion.set(JavaLanguageVersion.of(25)) }
}

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
}

dependencies {
    minecraft("com.mojang:minecraft:$mcVersion")
    mappings(loom.officialMojangMappings())
    modImplementation("net.fabricmc:fabric-loader:0.19.5")
    modImplementation("net.fabricmc.fabric-api:fabric-api:0.141.7+1.21.11")
}

tasks.processResources {
    val props = mapOf("version" to version.toString(), "minecraft_dep" to "1.21.11")
    inputs.properties(props)
    filesMatching("fabric.mod.json") { expand(props) }
    // 1.21.11 runs on Java 21.
    filesMatching("dampfbar.mixins.json") { filter { line: String -> line.replace("JAVA_25", "JAVA_21") } }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(21)
}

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

sourceSets.matching { it.name == "gametest" }.configureEach {
    java.setSrcDirs(listOf("../src/gametest/java"))
    resources.setSrcDirs(listOf("../src/gametest/resources"))
}

tasks.matching { it.name == "runClientGameTest" }.configureEach {
    (this as JavaExec).systemProperty("dampfbar.relay", "ws://127.0.0.1:18100/ws")
}
