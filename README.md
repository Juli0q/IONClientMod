<p align="center">
  <img src="docs/images/header.jpg" alt="ION Client" width="100%">
</p>

<p align="center">
  <a href="https://ion-network.de">Website</a> ·
  <a href="https://discord.gg/rNP4Qfvj9B">Discord</a> ·
  <a href="https://github.com/Juli0q/IONClientMod/releases">Downloads</a> ·
  <a href="docs/DEVELOPMENT.md">How it works</a>
</p>

ION Client is the official mod for playing on [ION Network](https://ion-network.de). It puts our server at the
top of your list, adds a HUD you can arrange yourself, and teaches Minecraft 1.8.9 a lot of things it was never
meant to know. It works on other servers and in singleplayer too.

<a href="https://launcher.ion-network.de">
  <img src="docs/images/launcher.png" alt="Easiest with ION Launcher: it installs Java, Minecraft and the mods for you. Download at launcher.ion-network.de" width="100%">
</a>

## What you get

### A HUD you arrange yourself

![FPS, coordinates, keystrokes, armor, potion effects and the sidebar on screen](docs/images/hud.webp)

FPS, ping, CPS, coordinates, keystrokes, armor, potion effects and more. Drag widgets where you want them, click
one to change its look, and move or resize the server's sidebar while you're at it. The whole HUD starts out
empty, so you only see what you add.

<p>
  <img src="docs/images/hud-editor.webp" alt="The HUD editor with the armor widget's settings open" width="49%">
  <img src="docs/images/bowbash.webp" alt="Hit marker, damage direction and bow stats, shown with sample values" width="49%">
</p>

On ION, rounds can fill in extra widgets: when the next gold drops, how many resources you carry, your bow
accuracy. Bowbash adds a hit marker with the distance and an arc pointing at whoever just shot you. (The
pictures here use sample values.)

### Newer Minecraft, on 1.8.9

| Plain 1.8.9 | With ION Client |
|:---:|:---:|
| ![Acacia door, wooden chests and slime blocks](docs/images/blocks-off.webp) | ![Cherry door, copper chests, shulker boxes and honey blocks](docs/images/blocks-on.webp) |

Both pictures show the same spot on the same server. Where the server supports it, 1.8.9 draws the real modern
blocks and items instead of their old stand-ins. You also get current textures, glowing outlines, coloured boss
bars, RGB text and modern sounds. On Linux, 1.8.9 runs natively on Wayland.

### ION in your menus

<p>
  <img src="docs/images/menu.webp" alt="Main menu with the ION lobby in the background" width="49%">
  <img src="docs/images/server-list.webp" alt="ION Network pinned to the top of the server list" width="49%">
</p>

Our lobby is the menu background, your ION coins are in the corner, and the server stays pinned above your own.
Each of these can be turned off.

### And the small stuff

- Zoom on <kbd>C</kbd>, with the mouse wheel to go closer
- Fullbright, low fire, item physics, and your own choice of sky time and weather
- Toggle sprint and sneak on 1.8.9
- Chat timestamps, stacked repeats, right-click to copy, and a ping when someone says your name
- OptiFine, LabyMod and MinecraftCapes capes, without those mods
- A screenshot browser on <kbd>F9</kbd> that copies straight to your clipboard
- Macros that send chat messages or commands
- Feedback on <kbd>F7</kbd>: point at what's broken and tell us

Everything is set under **Options > ION Client...**

## Installing it yourself

Prefer your own launcher? Grab the jar for your version from the
[releases page](https://github.com/Juli0q/IONClientMod/releases) and drop it into your `mods` folder. It needs no
other mods, not even Fabric API.

| Minecraft | Loader | File ends in |
|---|---|---|
| 1.8.9 | Forge | `forge-1.8.9.jar` |
| 1.21.1 | Fabric | `fabric-1.21.1.jar` |
| 1.21.1 | NeoForge | `neoforge-1.21.1.jar` |
| 1.21.1 | Forge | `forge-1.21.1.jar` |
| 1.8.9 and 1.21.1 | LabyMod 4 | `labymod.jar`, goes into LabyMod's `addons` folder |

Most of what's on this page is new in 1.2.0, which is still in beta, so pick a 1.2.0 pre-release for now. The
LabyMod addon is smaller, because LabyMod already has its own HUD, zoom and capes.

## Building

With JDK 21:

```bash
./gradlew buildAll
```

The jars land in `build/libs/`. The LabyMod addon is [built separately](labymod/README.md). How each feature works,
the project layout and the self-tests are in [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).

## License

[GPL-3.0](LICENSE). Use it, change it, share it, as long as what you share stays under the same license with its
source. The 1.8.9 Wayland support is based on [LLLLLwjgl3](https://github.com/xiaoyu1738/LLLLLwjgl3-1.8.9-Forge).

ION Client is not affiliated with Mojang or Microsoft.
