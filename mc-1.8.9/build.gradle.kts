
plugins {
    java
    id("xyz.wagyourtail.unimined")
    id("com.gradleup.shadow") version "8.3.6"
}

val modId: String by rootProject.extra { property("mod_id") as String }
val mcVersion = "1.8.9"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(8))
    }
}

base {
    archivesName.set(modId)
}

// `main` holds the loader-agnostic 1.8.9 code (MCP names): the pinned entry, its renderer and
// the mixins. The forge source set adds the @Mod entrypoint, mcmod.info and the Mixin bootstrap.
sourceSets {
    create("forge")
}

unimined.minecraft(sourceSets.main.get()) {
    version(mcVersion)
    side("client")

    mappings {
        searge()
        mcp(property("mc189_mcp_channel") as String, property("mc189_mcp_version") as String)
    }

    defaultRemapJar = false
}

unimined.minecraft(sourceSets["forge"]) {
    combineWith(sourceSets.main.get())

    minecraftForge {
        loader(property("mc189_forge_version") as String)
        mixinConfig("$modId.mixins.json")
    }

    runs {
        config("client") {
            // Forge 1.8.9 has no Mixin of its own: in the dev run the tweaker is handed to
            // LaunchWrapper explicitly, in the shipped jar it comes from the manifest below.
            args("--tweakClass", "org.spongepowered.asm.launch.MixinTweaker")
        }
    }

    defaultRemapJar = true
}

// Mixin runtime bundled into the Forge jar. 0.7.11 is the build the 1.8.9 ecosystem has
// standardised on (Essential, Skytils, SkyHanni all ship it), so co-existing with those mods
// is a known-good configuration. Compilation uses the 0.8.5 API, which is a superset.
val forgeShade: Configuration by configurations.creating {
    isTransitive = false
}

// The LWJGL3 runtime (mc-1.8.9-lwjgl3: coremod, LWJGL3 and its Linux natives), merged into the same
// jar. The bundled Mixin loads it from the FMLCorePlugin manifest entry; it only activates on Linux
// Wayland and otherwise leaves the game on LWJGL2.
val lwjgl3Bundle: Configuration by configurations.creating {
    isTransitive = false
}

// Brigadier (MIT, Java 8), the parser behind the 1.13+ command line, moved into our own package so
// another mod's copy can never stand in for it on 1.8.9's single class loader. The code compiles
// against the moved classes and the Forge jar bundles them.
val brigadier: Configuration by configurations.creating {
    isTransitive = false
}

val relocatedBrigadier by tasks.registering(com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar::class) {
    configurations = listOf(brigadier)
    relocate("com.mojang.brigadier", "de.ionnetwork.client.lib.brigadier")
    exclude("META-INF/**")
    destinationDirectory.set(layout.buildDirectory.dir("relocated"))
    archiveFileName.set("brigadier-relocated.jar")
}

dependencies {
    brigadier("com.mojang:brigadier:1.3.10")
    implementation(files(relocatedBrigadier))
    forgeShade(files(relocatedBrigadier))
    // The dev run starts from the forge source set's classpath, which does not take main's.
    "forgeRuntimeOnly"(files(relocatedBrigadier))
    testImplementation("junit:junit:4.13.2")
    // The settings classes read and write JSON; the tests get the Gson that Minecraft 1.8.9 ships.
    testImplementation("com.google.code.gson:gson:2.2.4")
    // The modern block models log what they cannot read.
    testImplementation("org.apache.logging.log4j:log4j-api:2.0-beta9")
    implementation("org.spongepowered:mixin:0.8.5")
    forgeShade("org.spongepowered:mixin:0.7.11-SNAPSHOT")
    lwjgl3Bundle(project(":mc-1.8.9-lwjgl3"))
    // The dev run needs the same Mixin build the shipped jar bundles: 0.8.x expects ASM 9, which
    // Minecraft 1.8.9's LaunchWrapper classpath (ASM 5) does not have.
    "forgeRuntimeOnly"("org.spongepowered:mixin:0.7.11-SNAPSHOT") {
        isTransitive = false
    }
    // Without it the dev run is thrown off every server and world while joining.
    "forgeRuntimeOnly"(files(relocatedBrigadier))
}

tasks.jar {
    enabled = false
}

tasks.named<Jar>("forgeJar") {
    archiveClassifier.set("forge-$mcVersion-dev")
    dependsOn(relocatedBrigadier)
    from({ forgeShade.map { zipTree(it) } }) {
        exclude("META-INF/MANIFEST.MF", "META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA", "module-info.class")
    }
    // Resolved lazily, so Gradle builds the bundle before this jar.
    dependsOn(lwjgl3Bundle)
    from({ lwjgl3Bundle.map { zipTree(it) } }) {
        exclude("META-INF/MANIFEST.MF")
    }
    manifest {
        attributes(
            "ModSide" to "CLIENT",
            "TweakClass" to "org.spongepowered.asm.launch.MixinTweaker",
            "TweakOrder" to "0",
            "ForceLoadAsMod" to "true",
            "FMLCorePlugin" to "com.lllllwjgl3.boot.Lwjgl3Coremod",
            "FMLCorePluginContainsFMLMod" to "true",
            "MixinConfigs" to "$modId.mixins.json",
        )
    }
}

tasks.named<Jar>("remapForgeJar") {
    archiveClassifier.set("forge-$mcVersion")
}

val expandProps = mapOf(
    "version" to project.version.toString(),
    "mod_id" to modId,
    "mod_name" to property("mod_name"),
    "mod_description" to property("mod_description"),
    "mod_author" to property("mod_author"),
    "mod_homepage" to property("mod_homepage"),
)

tasks.withType<ProcessResources>().configureEach {
    inputs.properties(expandProps)
    filesMatching(listOf("mcmod.info")) {
        expand(expandProps)
    }
}

// Forge 1.8.9 reads the version from the @Mod annotation, which cannot be expanded at build time,
// so the constant in IonClient.java has to match gradle.properties. Fail loudly if it drifts.
tasks.named("compileJava") {
    doFirst {
        val source = file("src/main/java/de/ionnetwork/client/IonClient.java").readText()
        val expected = "VERSION = \"${project.version}\""
        check(source.contains(expected)) { "IonClient.VERSION does not match mod_version=${project.version} in gradle.properties" }
    }
}

// The shadow plugin is here only for relocatedBrigadier; its default all-in-one jar is not a mod jar.
tasks.named("shadowJar") {
    enabled = false
}
