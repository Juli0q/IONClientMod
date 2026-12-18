// The ION Client as a LabyMod 4 addon. LabyGradle needs Gradle 9 and its own root project
// (named after the addon namespace, or Laby skips the mixins outside development), so this is a
// separate build from IONClientMod's: run ./gradlew in this folder.
plugins {
    id("net.labymod.labygradle")
    id("net.labymod.labygradle.addon")
}

val versions = providers.gradleProperty("net.labymod.minecraft-versions").get().split(";")

// Same version as the other ION Client jars, from IONClientMod's gradle.properties.
val modVersion = file("../gradle.properties").readLines()
    .first { it.startsWith("mod_version=") }.substringAfter("=").trim()

group = "de.ionnetwork"
version = providers.environmentVariable("VERSION").getOrElse(modVersion)

labyMod {
    defaultPackageName = "de.ionnetwork.client.laby"

    minecraft {
        registerVersion(versions.toTypedArray()) {
            runs {
                getByName("client") {
                    // devLogin = true
                }
            }
        }
    }

    addonInfo {
        namespace = "ionclient"
        displayName = "ION Client"
        author = "ION Network"
        description = "The ION Network client mod for LabyMod."
        minecraftVersion = versions.joinToString(",")
        version = rootProject.version.toString()
    }
}

// The jar IONLauncher installs into LabyMod: next to the other release jars, named so the launcher
// finds it among a release's assets (ionclient-<version>-labymod.jar).
tasks.register<Copy>("releaseJar") {
    group = "build"
    description = "Builds the addon and copies it to ../build/libs for the GitHub release."
    dependsOn("createReleaseJar")
    from(layout.buildDirectory.file("libs/ionclient-release.jar"))
    into(rootDir.resolve("../build/libs"))
    rename { "ionclient-${project.version}-labymod.jar" }
}

subprojects {
    plugins.apply("net.labymod.labygradle")
    plugins.apply("net.labymod.labygradle.addon")

    group = rootProject.group
    version = rootProject.version

    extensions.findByType(JavaPluginExtension::class.java)?.apply {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}
