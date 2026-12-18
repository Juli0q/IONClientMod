import net.labymod.labygradle.common.extension.LabyModAnnotationProcessorExtension.ReferenceType

dependencies {
    labyProcessor()
    api(project(":api"))

    // An example of how to add an external dependency that is used by the addon.
    // addonMavenDependency("org.jeasy:easy-random:5.0.0")
}

labyModAnnotationProcessor {
    referenceType = ReferenceType.DEFAULT
}

// IONClientMod's version-agnostic code (brand constants, the ION address rules, the coins API),
// shared with the Forge/Fabric/NeoForge targets.
sourceSets {
    main {
        java.srcDir(rootDir.resolve("../common/src/main/java"))
    }
}
