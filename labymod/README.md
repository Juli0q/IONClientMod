# ION Client for LabyMod

The ION Client as a LabyMod 4 addon, for players who play with LabyMod. It only carries what is
ION's own; anything LabyMod already does is left to LabyMod.

This is a separate Gradle build from the rest of IONClientMod: LabyGradle needs Gradle 9 and a JDK
25 to run, and the root project must be named after the addon namespace (`ionclient`), or LabyMod
skips the addon's mixins outside development.

```bash
export JAVA_HOME=/usr/lib/jvm/java-25-openjdk   # or any JDK 25
./gradlew releaseJar
```

`releaseJar` builds the addon and copies it to `../build/libs/ionclient-<version>-labymod.jar`, next
to the other release jars (`buildAll` keeps it there). Upload it with them: IONLauncher looks for
that file name among the release's assets and installs it into
`<.minecraft>/labymod-neo/addons`, where LabyMod loads it on its next start. No LabyMod review is
involved; to try a build by hand, copy `build/libs/ionclient-release.jar` into that folder.

The version comes from `mod_version` in `../gradle.properties`. Minecraft versions are listed in
`gradle.properties` (`net.labymod.minecraft-versions`).
