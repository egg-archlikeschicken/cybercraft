plugins {
    id("fabric-loom") version providers.gradleProperty("loom_version").get()
}

group = "dev.cyberware"
version = providers.gradleProperty("mod_version").get()
base.archivesName.set("cyberware-fabric")

repositories { mavenCentral() }

dependencies {
    minecraft("com.mojang:minecraft:${property("minecraft_version")}")
    mappings("net.fabricmc:yarn:${property("yarn_mappings")}:v2")
    modImplementation("net.fabricmc:fabric-loader:${property("loader_version")}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${property("fabric_api_version")}")
}

// Gemeinsamer, Minecraft-freier Core
sourceSets["main"].java.srcDir("../core/src/main/java")

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
    withSourcesJar()
}

tasks.withType<JavaCompile>().configureEach { options.release.set(21) }

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("fabric.mod.json") { expand("version" to project.version) }
}
