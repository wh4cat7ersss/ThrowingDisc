plugins {
    kotlin("jvm")
    id("com.gradleup.shadow")
}

group = "dev.whersss"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    implementation(kotlin("stdlib"))
}

kotlin {
    jvmToolchain(21)
}

tasks {
    processResources {
        filteringCharset = "UTF-8"
        filesMatching("plugin.yml") {
            expand("version" to project.version)
        }
    }

    shadowJar {
        archiveBaseName.set("ThrowingDisc")
        archiveVersion.set("1.0.0-1.21.11")
        archiveClassifier.set("")
        relocate("kotlin", "dev.whersss.throwingdisc.libs.kotlin")
        relocate("org.jetbrains.annotations", "dev.whersss.throwingdisc.libs.annotations")
        relocate("org.intellij.lang.annotations", "dev.whersss.throwingdisc.libs.ijannotations")
        minimize()
    }

    build {
        dependsOn(shadowJar)
    }
}