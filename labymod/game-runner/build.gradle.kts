import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

// The 1.8.9 game code is IONClient's own mc-1.8.9 sources, compiled in as they are: LabyMod's
// 1.8.9 dev environment uses the same MCP names. Only the features the addon carries are taken
// (no feedback, panorama, server list or settings screens; LabyMod has its own). Their mixins are
// listed in src/v1_8_9/resources/1.8.9-ionclient.mixins.json, because LabyGradle only generates a
// config for mixins in the addon's own <package>.v1_8_9.mixins package.
plugins {
    id("com.gradleup.shadow")
}

val shared189 = rootDir.parentFile.resolve("mc-1.8.9/src/main/java")

sourceSets {
    named("v1_8_9") {
        java.srcDir(shared189)
        // The addon's own GlCompat (LWJGL 3) stands in for mc-1.8.9's (LWJGL 2).
        // So does its own IonBlocks: no modern blocks here, LabyMod's Mixin cannot compile their accessors.
        java.exclude {
            it.file.toPath().startsWith(shared189.toPath()) && it.name in setOf("GlCompat.java", "IonBlocks.java")
        }
        java.include(
            "de/ionnetwork/client/laby/**",
            "de/ionnetwork/client/IonClient.java",
            "de/ionnetwork/client/IonBlocks.java",
            "de/ionnetwork/client/IonServerChannels.java",
            // Modern sound names
            "de/ionnetwork/client/sound/**",
            "de/ionnetwork/client/mixin/SoundHandlerMixin.java",
            // Glowing
            "de/ionnetwork/client/glow/**",
            "de/ionnetwork/client/mixin/RendererLivingEntityMixin.java",
            "de/ionnetwork/client/mixin/RenderGlobalMixin.java",
            // The hello and the 1.13 command line. IonFeatures tries each of boss bars, RGB text and
            // long scoreboard text before the hello declares it; their hooks are not taken here, so
            // under LabyMod it finds none of them and the hello says so.
            "de/ionnetwork/client/mixin/NetHandlerPlayClientMixin.java",
            "de/ionnetwork/client/IonFeatures.java",
            "de/ionnetwork/client/hud/IonBoardText.java",
            "de/ionnetwork/client/commands/**",
            "de/ionnetwork/client/mixin/GuiChatMixin.java",
            "de/ionnetwork/client/mixin/GuiTextFieldMixin.java",
            "de/ionnetwork/client/mixin/C01PacketChatMessageMixin.java",
            // Modern textures
            "de/ionnetwork/client/textures/**",
            "de/ionnetwork/client/mixin/ModernTexturesMixin.java",
            "de/ionnetwork/client/mixin/ResourcePackRepositoryMixin.java",
        )
    }
}

// Brigadier (MIT), moved into our own package exactly as in the 1.8.9 jar, and bundled.
val brigadier: Configuration by configurations.creating {
    isTransitive = false
}

val relocatedBrigadier by tasks.registering(ShadowJar::class) {
    configurations = listOf(brigadier)
    relocate("com.mojang.brigadier", "de.ionnetwork.client.lib.brigadier")
    exclude("META-INF/**")
    destinationDirectory.set(layout.buildDirectory.dir("relocated"))
    archiveFileName.set("brigadier-relocated.jar")
}

dependencies {
    brigadier("com.mojang:brigadier:1.3.10")
    "v1_8_9Implementation"(files(relocatedBrigadier))
}

tasks.named<org.gradle.jvm.tasks.Jar>("v1_8_9Jar") {
    dependsOn(relocatedBrigadier)
    from(relocatedBrigadier.map { zipTree(it.archiveFile) })
}

// The tables the shared code reads from the classpath. Copied in rather than added as a resource
// folder: LabyGradle writes a resources_index.json per folder.
val shared189Assets = rootDir.parentFile.resolve("mc-1.8.9/src/main/resources/assets/ionclient")

tasks.named<ProcessResources>("processV1_8_9Resources") {
    from(shared189Assets.resolve("sounds")) { into("assets/ionclient/sounds") }
    from(shared189Assets.resolve("modern_textures")) { into("assets/ionclient/modern_textures") }
}
