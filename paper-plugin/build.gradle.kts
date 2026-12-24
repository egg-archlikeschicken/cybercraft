plugins {
    java
}

group = "dev.cyberware"
version = "2.0.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    // Version auf https://papermc.io/downloads pruefen
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
}

// Gemeinsamer, Minecraft-freier Core
sourceSets["main"].java.srcDir("../core/src/main/java")

java.toolchain.languageVersion.set(JavaLanguageVersion.of(21))

tasks.withType<JavaCompile>().configureEach { options.release.set(21) }

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("plugin.yml") { expand("version" to project.version) }
}

tasks.jar { archiveBaseName.set("Cyberware-Paper") }
