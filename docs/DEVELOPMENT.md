# How ION Client works

Notes for people who work on the mod: what each feature does in detail, which hooks it uses and how to
test it. For what the mod is and how to install it, see the [README](../README.md).

## The main menu and the server list

- **Pins the ION Network server** to the top of the multiplayer server list, drawn in the
  network's look (the website's greys and periwinkle, the logo gradient on "ION" and a left-edge
  stripe, the live MOTD and player count), while staying a plain Minecraft list entry. The entry
  is never written to `servers.dat`: it can be joined, but not edited, deleted or moved, and the
  player's own servers keep their order. Any ION entries the player had saved themselves (any
  spelling of the address, with or without a port, any subdomain) are dropped so the pinned
  entry is always the only one.
- **Shows the player's ION coins** in the main menu's top-right corner (a coin and the number,
  "ION Coins" on hover). The balance comes from the public ION stats API for the logged-in
  account's UUID, refreshes every five minutes, and the display stays hidden when the account
  has no ION profile or the API cannot be reached.
- **Replaces the main menu panorama** with shots of the ION lobby (two by day, three by night,
  one indoors, rendered with Complementary Reimagined + Euphoria Patches). One set is picked at
  random per launch. 1.21.1 ships 1024px faces like vanilla; 1.8.9 blurs its panorama heavily, so
  it gets 512px faces to keep the jar small.

## Settings

Options has an **ION Client...** button (on 1.8.9 it takes the slot of "Broadcast Settings...",
whose Twitch API is long gone; on 1.21.1 it is a full-width row under the grid). Forge's and
NeoForge's mod lists open the same screen from their "Config" button. It looks like vanilla's
options screens, with "ION" in the logo gradient and a gradient line under the header:

| Setting       | Values                                         | Default |
|---------------|------------------------------------------------|---------|
| Panorama      | Random, one of the lobby sets, Minecraft       | Random  |
| ION Coins     | ON / OFF                                       | ON      |
| Pinned Server | ON / OFF (off leaves the server list vanilla)  | ON      |
| Desktop Scale | ON / OFF, 1.8.9 only; active under LWJGL3 on a scaled desktop | ON |
| Modern Textures | ON / OFF, 1.8.9 only; selects the "ION Modern Textures" resource pack | ON |
| Modern Blocks | ON / OFF, 1.8.9 only; draws blocks newer than 1.8 where the server names them | ON |

plus buttons under "Game" that open the HUD editor and pages of their own (Gameplay, Chat & Tab List, see
[HUD, zoom and chat](#hud-zoom-and-chat-both-versions); Macros, see [Macros](#macros-both-versions);
Capes, see [Capes](#capes-both-versions);
Game Modes, see [Game modes](#game-modes-both-versions)),
and links to the website and Discord.
Changes apply right away (the server list on its next load) and are saved to
`config/ionclient.json` when the screen closes. The wording and layout live in `common/`
(`IonSettings`, `IonSettingsMenu`); each version only draws them.

A screen too short for the options first folds one-option sections into their neighbours, then
drops the headings. When even that does not fit, the headings stay and the band between header
and footer scrolls like one of vanilla's lists: mouse wheel, the scrollbar right of the buttons,
and the arrow and page keys on 1.8.9 or the keyboard focus on 1.21.1. `IonSettingsMenu` lays
everything out once and says how far the band scrolls; the screens move their buttons and clip
them to the band. The pages scroll the same way.

## Capes (both versions)

Players wear the cape they have at OptiFine, LabyMod or MinecraftCapes, on any server and without
those mods installed. That goes for the players around you and for yourself in third person.

| Service | Asked by | Answer |
|---------|----------|--------|
| OptiFine | name: `http://s.optifine.net/capes/<name>.png` | the image, 46x22 or 92x44; 404 without a cape |
| LabyMod | UUID: `https://dl.labymod.net/capes/<uuid>` | the image, 22x17 or a multiple; 404 without one |
| MinecraftCapes | UUID: `https://api.minecraftcapes.net/profile/<uuid>` | a profile whose `cape_url` names the image |

None of the three documents an API; these are the addresses their own mods use, as they answered
in December 2026. They are asked in that order and the first cape found is worn, over the player's
Minecraft cape. Each service has its own switch (ON by default) on the settings' Capes page.

- **The image.** Vanilla draws a cape from a 64x32 texture. None of the services sends that, but
  all send its top-left part, so `IonCapeImage` copies the image to the top-left of the smallest
  64x32-shaped canvas that holds it (HD capes get a larger one, up to 1024x512). An animated
  MinecraftCapes cape stands still on its first frame.
- **Who is asked about.** Only players that are drawn, when they are first drawn, and only real
  accounts: a version 4 UUID and a valid name. NPCs and offline-mode players are skipped. The answer,
  cape or none, is kept for half an hour (`IonCapeCache`), for at most 512 players. A service that
  cannot be reached is left alone for a minute, so a dead one does not cost every player in a lobby
  a timeout.
- **What is sent.** The player's name or UUID in the address, to the services that are switched on.
  Nothing about you beyond the request itself.
- **1.8.9.** `NetworkPlayerInfoMixin` answers the cape layer's question for the texture. With
  OptiFine installed its own capes are left to it (the switch is locked), and its "Show Capes"
  turns these off too.
- **1.21.1.** `AbstractClientPlayerMixin` swaps the cape in the player's skin. An elytra is
  textured from the cape there; a LabyMod cloak has no elytra part, so the wings keep what the
  player had.
- **LabyMod addon.** Not included: LabyMod draws cloaks itself.

`IONCLIENT_AUTOTEST=capes` with `IONCLIENT_DEV_UUID` and `IONCLIENT_DEV_NAME` set to an account
that has a cape opens a flat world and saves `screenshots/ionclient-autotest-cape.png`, the player
from behind (and `ionclient-autotest-cape-elytra.png` on 1.21.1).

## OptiFine and other coremods (1.8.9)

OptiFine replaces whole Minecraft classes at load time (the main menu, world and entity
rendering, `Minecraft` itself), so a mixin target that exists in vanilla can be gone or renamed
with it installed. The 1.8.9 mixins are therefore optional (`defaultRequire: 0` in
`ionclient.mixins.json`): a hook that finds nothing is skipped and only that feature is missing,
instead of Mixin stopping the game at start ("could not find any targets matching
'func_183501_a'", seen with OptiFine HD U I7 and ReplayMod). Add `-Dmixin.debug.countInjections=true`
to see which hooks applied.

## LWJGL3 on Linux (1.8.9)

Minecraft 1.8.9 ships LWJGL 2, which only speaks X11. On a Wayland desktop it runs through XWayland,
where the camera snaps on clicks (faked pointer warps), fullscreen can crash ("No modes available")
and scaled outputs are blurry. The 1.8.9 jar therefore also carries a coremod, built from
`mc-1.8.9-lwjgl3/`, that swaps LWJGL 2 for LWJGL 3/GLFW with native Wayland, real pointer lock and
full-resolution rendering, plus LWJGL 3 and its Linux natives (about 3 MB). It is derived from
[LLLLLwjgl3](https://github.com/xiaoyu1738/LLLLLwjgl3-1.8.9-Forge); see
`mc-1.8.9-lwjgl3/THIRD_PARTY_NOTICES.md` for its origin and ION's changes.

Forge ignores `FMLCorePlugin` in jars that start through a `TweakClass`; the bundled Mixin picks it up
instead and hands the coremod to FML. It only activates on Linux Wayland sessions and otherwise leaves
the game on LWJGL 2; on Linux, `-Dionclient.lwjgl3=true` or `=false` overrides the detection. Forge's
loading screen is turned off while it is active. ION Client also multiplies the chosen GUI scale by the
desktop scale (`ScaledResolutionMixin`), so "Large" keeps its size on a 1.45x display.

## GUI scale (1.8.9)

Vanilla's GUI Scale button stops at Large (3x) and Auto takes the largest scale that fits, which at 1440p
is 6x with nothing in between. `GameSettingsScaleMixin` lets the button go on to 4x, 5x and so on, up to
the largest scale the window has room for (4x at 1080p, 6x at 1440p, 9x at 4K). On a scaled desktop
every step is multiplied like Large is, so the button reaches the end sooner; with "Desktop Scale" off
the numbers are exact. OptiFine has more steps of its own, so beside it the button is left alone.

`IONCLIENT_AUTOTEST=guiscale` goes through the steps at 2560x1440, logs the scale each one gives and
saves `screenshots/ionclient-guiscale-*.png`.

## Glowing and modern sounds (1.8.9)

ION's servers talk the current protocol, and two things in it mean nothing to a vanilla 1.8.9 client.
The mod reads both as a 1.9 client would, so the server needs no special casing for 1.8 players:

- **Glowing.** Since 1.9 an entity glows when bit 6 of its entity flags byte is set (the byte that also
  carries on fire, sneaking and invisible). ViaRewind passes that byte through unchanged and a 1.8
  server can set the bit itself, so it arrives either way; vanilla just ignores it. `RenderGlobalMixin`
  draws the outline with the spectator-outline framebuffer and shader 1.8.9 already has, through
  walls, in the entity's team colour (the Teams packet's colour field, which 1.8 already carries; the
  team prefix's colour as the 1.8.9 fallback; white otherwise). Invisible glowing entities still show
  their outline, as in 1.9. Dropped items, arrows, boats and the like are coloured by replacing their
  texture with the flat colour, which is what 1.9's outline mode does. `-Dionclient.glow=false` turns
  the outlines off.
- **Modern sound names.** The sound packet has carried the event name as a string since 1.8, so a
  server can send `entity.player.levelup` or `block.note_block.pling` to a 1.8 client, which knows
  them as `random.levelup` and `note.pling` and would otherwise drop them. `SoundHandlerMixin` plays a
  name the registry lacks as its 1.8.9 sound, from `assets/ionclient/sounds/legacy_names.txt`: 2013
  names of 1.9 to 26.4, generated by `mc-1.8.9/tools/legacy_sound_names.py` from the mapping data
  ViaVersion and ViaBackwards use, so each one sounds exactly as it does for a 1.8 player on a
  Via-proxied modern server (including Via's substitutes for sounds 1.8 never had). Resource packs
  that define a modern name themselves still win, because the registry is asked first.

`IONCLIENT_AUTOTEST=glow ./gradlew :mc-1.8.9:forgeRunClient` opens a flat world, flags a few entities and
saves `screenshots/ionclient-autotest-glow.png` to eyeball the outline.

## Boss bars, RGB text and long scoreboard text (1.8.9)

Three more things a modern server shows that the 1.8 protocol cannot carry. ViaVersion flattens
each of them on the way to a 1.8 client, so the server has to say them another way to a client that
declares it understands:

- **Boss bars.** 1.8 has one bar, the health of a wither or dragon nearby, and ViaRewind shows a
  modern bar by spawning a wither: pink, uncut, one at a time. The server sends the 1.9 boss bar
  packet on the `ionclient:bossbar` plugin channel instead (`IonBossBarProtocol`, field for field:
  add, remove, health, title, colour and notches, flags). The bars are drawn from the top, title
  above each, until a third of the screen is used, and the filled part slides to a new health in a
  tenth of a second, all as on a modern client. A wither's own bar keeps the first place. No bar
  texture ships: the six colours other than pink are the pink bar of the player's resource pack
  with its colour swapped, so they match the pack.
- **RGB text.** A chat component may say `"color":"#ffaa00"` (`ChatStyleSerializerMixin`), and plain
  text may use the code Spigot writes for it, `§x§f§f§a§a§0§0` (`FontRendererMixin`, `IonRgbText`).
  The second is what reaches the client where the first cannot: ViaBackwards replaces a
  component's RGB colour with the nearest of the sixteen but does not touch its text, and
  everything 1.8 keeps as a plain string (scoreboards, item names, the action bar) can only hold
  codes anyway. Text wrapped onto a second line keeps its colour, and a style with an RGB colour
  also answers with the nearest of the sixteen where the game asks for one. A vanilla 1.8 client
  shows such a code as the colour of its last digit.
- **Long scoreboard text.** 1.8.9 disconnects on a team prefix or suffix over 16 characters, a
  title over 32 or an entry over 40; a sidebar line is a prefix, an entry and a suffix, so those
  are what keeps lines short. The limits are lifted in the four scoreboard packets and in the
  scoreboard (`ScoreboardPacketLimitsMixin`, `ScoreboardLimitsMixin`), which is all a 1.8 server
  needs to send long lines. A modern server's lines are cut to the 1.8 lengths by ViaBackwards, so
  it sends a team's whole prefix and suffix, or an objective's whole title, on `ionclient:board`
  right after the packet with the cut one (`IonBoardProtocol`); that text is shown until a packet
  sets the team's or objective's own again.

The hooks are optional like every 1.8.9 hook, and a server acts on these three, so none is
declared blind (`IonFeatures`): before the hello the client reads long strings through the
scoreboard packets, turns a `#rrggbb` component into text and checks the font's hook has run, and
only declares what worked. A server that believed in RGB text would otherwise send codes a
replaced font shows as the wrong colour, and one that believed in long strings would disconnect the
player. `-Dionclient.bossBars=false`, `-Dionclient.rgb=false` and `-Dionclient.longScoreboard=false`
turn one off. The LabyMod addon carries none of the three.

`IONCLIENT_AUTOTEST=hud ./gradlew :mc-1.8.9:forgeRunClient` opens a flat world and shows four bars,
RGB chat (one line long enough to wrap), a title and a sidebar whose packets are read from bytes,
one line arriving on the board channel; it logs the capability bits and saves
`screenshots/ionclient-autotest-hud.png`. Should it be disconnected, or not get that far within a
minute in the world, it saves `ionclient-autotest-hud-failed.png` and quits.

## Telling the server (both versions)

Right after every Join Game the mod sends a plugin message on `ionclient:hello`: the format version,
the mod version and a bit set of what the client renders beyond its Minecraft version (glow outlines,
modern sound names, the 1.13 command line, modern blocks, boss bars, RGB text, long scoreboard text, the round's info). ION's servers decide per player what to send from the client's protocol version,
which says "1.8" for the 1.8.9 mod, so the hello is what lets IONCore send the glowing flag and modern
sound names to it. Join Game is sent again on every server switch behind the proxy, so each backend
hears its own; the channel name is a valid 1.13 identifier within 1.8's 20-character limit, so Velocity
and ViaVersion pass it through unchanged. The encoder is `common/.../IonClientHello.java`; the server
side is `IonClientContract` in IONPlugins' `core/utilities`, read by IONCore (Spigot), IONCore-Velocity
and the Minestom nodes into `ClientProfiles`.

**The round's info** comes back on `ionclient:game`: the timers of the Next Event widget, the items the
Resources widget counts, the player's kit items and numbers, their hits and the shots that hit them
(`IonGameProtocol`, the server's `IonGameContract`). The server names a
timer once, in the player's language, and `IonGameInfo` counts it down; the server speaks up again only
when that would be wrong (a pause, lag, a changed interval). A new timer on the server therefore needs
no new client. Everything is forgotten on Join Game. On 1.8.9 the channel is in the REGISTER message; on
1.21.1 the hello's capability bit is enough, since each mod loader has its own type for that message.

## Game modes (both versions)

What ION's rounds draw at fixed places of the HUD, each with its own switch on the settings' Game Modes
page, all ON by default. They only appear when the server says so, which so far is in Bowbash:

- **Kit Items on XP Bar**: "3/8" in the level's place. The bar itself is the game's, filled by the server
  as the next item charges. A shine runs along it while no more items fit, and it pulses red once none are
  charged any more (deathmatch).
- **Flawless Hearts**: hardcore's hearts until the first death of the round.
- **Hit Marker**: four strokes around the crosshair for a second when a shot hits someone, with the
  distance; in gold for a kit item.
- **Damage Direction**: a red arc around the crosshair that points to whoever fired the shot, and turns
  with the player.

`RoundOverlay` holds the timing and geometry for both versions, `IonRoundHud` draws it. 1.21.1 hooks the
game's own methods in `GuiHudMixin`. 1.8.9 uses Forge's overlay events, and changes the level and the
world's hardcore flag for just the moment the game draws the part.

These came from the Bowbash mod, which they replace.

## Beta feedback (both versions)

Players leave feedback from inside the game, into the same list as the website's beta feedback
(Strapi `/api/dev-feedback`, kind `game`), where developers read and answer it.

- **The key.** "Beta Feedback", F7 by default, rebindable in Controls under "ION Client".
- **Aiming (in the world).** The cursor is captured there, so the crosshair picks: the key takes the
  screenshot and starts aiming, and each left click adds (or takes out) the block or entity under
  the crosshair (a sign's text, an entity's type, name, health and held item) instead of attacking
  or using. A banner at the top shows the picks, a line under the crosshair what is aimed at. The
  key or Enter writes, Esc cancels (without the pause menu).
- **Picking.** In any screen (inventory, chest, chat, menus) the key starts picking: an amber banner
  says so, and a left click adds what is under the mouse instead of acting on it (a container slot
  with its item and tooltip, the whole chat message under the pointer even when it wraps, a
  button, or the screen itself); clicking it again takes it out. Picked slots are marked with
  their number. Every mouse button is swallowed while picking, the wheel still scrolls. The key or
  Enter opens the composer, Esc cancels, and closing the screen drops the picks.
- **The composer.** The picks (each with ✕), the text, Screenshot ON/OFF (the frame from the moment
  the key was pressed, JPEG, at most 1280 px wide), "Pick more" back in the screen or back to
  aiming (the text is kept), and "All feedback...". What cannot be clicked sits in one row of small
  buttons under the picks: "+ Held item" in the world, and whatever the HUD showed when the key was
  pressed: "+ Action bar", "+ Title", "+ Subtitle", "+ Boss bar" (each bar on 1.21.1), "+ Sidebar".
- **Wording edit.** With a chat line, the action bar, a title or subtitle or a boss bar picked,
  "Edit wording" asks how the line should read in English and in German. The game does not
  change; the comment carries the original and both rewrites for a developer to apply to the
  language files.
- **The list.** The pause menu's "Beta Feedback" button (bottom left) lists everyone's game
  feedback, newest first; a row opens it with its replies, a reply field and Mark done / Reopen.
  "New feedback" closes the menus and starts aiming.
- **Marks.** Open feedback is drawn where it was made, so players work on it together: a tag over
  each commented block (only while the block there is still the same kind) and entity (the same
  UUID, or the same name within four blocks, since server NPCs get new UUIDs) within 48 blocks,
  faint through walls; the comments under the crosshair when it rests on one, with "F7: open the
  feedback" (F7 there opens that comment's thread instead of aiming); a corner mark on commented
  menu slots and buttons with the comments beside the mouse on hover; and a gold "✎#12" after a
  chat message that has feedback, its comments on hover. Matching is shared
  (`FeedbackMarkers`), refreshed with the notices poll and after every send or status change.
- **Notices.** While in a world the mod asks the service every 20 seconds what changed, and chat
  says when someone else leaves feedback, or when yours gets a reply or is marked done.
- **The setting.** "Feedback" in the ION Client settings: Marks + Chat (default), Marks Only, Chat
  Only, or OFF.
- **Telemetry.** Each comment carries the mod, Minecraft and loader, OS, Java, memory, GPU, FPS,
  window and GUI scale, language, render distance, server and ping, position, rotation, dimension,
  biome, game mode, health, food, effects, the held item, the open screen, the sidebar, the tab
  list's header and footer, the boss bar(s), the resource packs and the last 40 chat messages.
- **Signing in.** No website account: the mod proves the Minecraft account the way a server checks a
  joining client. The service hands out a one-off server id, the game tells Mojang it joins it
  (`joinServer` with its own session), the service asks Mojang (`hasJoined`) and answers a session
  token kept in memory for the day. Nobody can write as someone else.

The shared part (the draft, sending, the feed, the API, the screenshot encoding) is
`common/.../feedback/`. 1.8.9 drives it from Forge events (`FeedbackForge`); 1.21.1 has no event
bus in its shared sources, so mixins call `FeedbackClient`: `KeyboardHandler.keyPress` (the key,
and Enter/Esc while aiming), `MouseHandler.onPress` (aiming and picking clicks), `Gui.render` (the
aiming banner), `Screen.renderWithTooltip` (the picking banner and slot marks),
`PauseScreen.init` (the button), `ChatComponent.addMessage` (the chat log and the pen),
`LevelRenderer.renderLevel` (the tags, drawn like name tags), `Minecraft.tick`, and
`Options`' constructor, which adds the key to the game's keys before `options.txt` is read, so
Controls lists and saves it without Fabric API.

`IONCLIENT_AUTOTEST=feedback` runs the flow against a local Strapi started with
`DEV_FEEDBACK_GAME_OFFLINE=true`, with `-Dionclient.api=http://127.0.0.1:<port>` and
`-Dionclient.feedback.offline=true` (which skips Mojang's join) in `JAVA_TOOL_OPTIONS`. It creates a
flat world, aims at a wall and sends a comment about it, picks a hotbar slot in the inventory, sends a wording edit
of a chat line and shows the list, saving `screenshots/ionclient-feedback-*.png` along the way.
Then it looks at the commented wall and resends the commented chat line (the tag, the crosshair
note and the pen: `ionclient-feedback-markers.png`) and steps aside (`-tag.png`). 1.21.1 also finds
the chat line the way a click would (and logs it, with a long message that has to come back
whole), sends the picked slot and shows its mark (`-slotmark.png`), presses F7 on the commented
wall (`-open.png`: its thread), and shows the pause menu, one comment opened and the settings.

## Screenshots (both versions)

The game's screenshots can be looked through, and copied, without leaving it.

- **Getting there.** The "Screenshots" key, F9 by default and rebindable in Controls under "ION Client",
  in the world, on the main menu and in the pause menu; the pause menu's "Screenshots" button (bottom
  right); and the file name in chat's "Saved screenshot as ...", which opens that screenshot here
  instead of in the desktop's image viewer (other file links are left alone).
- **The list.** Every PNG in `screenshots/`, newest first, as rows of thumbnails under a heading per
  day ("Today", "Yesterday", then dates). Under the title stands how many there are and what they take
  up; while the mouse is on a thumbnail, that screenshot's file name, time, pixels and size instead.
  "Open Folder" opens the folder.
- **The full view.** A click shows the screenshot as large as the window allows, over a strip with
  its name and place in the list, the date, pixels and size, and the buttons: `<` and `>` (also the
  arrow keys and the mouse wheel), "Copy", "Open File" (the desktop's viewer) and "Done". A click on
  the picture hides the strip, another one brings it back.
- **Copy** (or Ctrl+C) puts the picture on the clipboard, to paste into a chat or an image editor.

Nothing of this reads a file on the game's thread. Two worker threads list the folder and decode
(`ScreenshotLoader`); the screen uploads a few finished pictures per frame. Thumbnails are 320 px
wide JPEGs kept in `ionclient/screenshot-thumbs/` (named after the screenshot, its size and its
date, and deleted when the screenshot is gone), so only the first look at a screenshot decodes the
whole PNG. The full picture is scaled to the window while it is read, which is sharper than letting
the graphics card shrink a 4K picture and needs far less memory. The listing, the layout
(`ScreenshotGrid`), the decoding and the clipboard are in `common/.../screenshots/`; each version
adds its two screens and its textures.

**The clipboard.** LWJGL and GLFW only copy text, so a picture goes other ways (`ScreenshotClipboard`):

- AWT is the general one. 1.8.9 uses it in the game's own JVM. 1.21.1 runs AWT headless, which has
  no clipboard, so a small helper (`ClipboardImageHelper`, one class written out of the mod jar)
  is started with the game's Java. Windows and macOS keep the picture themselves; under X11 the
  helper stays until something else is copied or the game ends.
- On Linux `wl-copy` (Wayland) and `xclip` (X11) are tried first, because AWT only speaks X11.
- KWin takes the clipboard from X11 programs only while an X11 window has the focus. With a
  Wayland-native game window (the LWJGL3 runtime on 1.8.9) AWT would report success and change
  nothing, so it is not used there.
- Without `wl-copy` that window puts the picture on the clipboard itself (`WaylandImageClipboard` in
  `mc-1.8.9-lwjgl3`), over GLFW's Wayland connection. This is what happens inside a Flatpak launcher,
  and it needs no permission. The game serves the picture, so it is gone from the clipboard once the
  game ends; `wl-copy` outlives the game, which is why it goes first (in a Flatpak the host's, through
  `flatpak-spawn --host`, if the launcher may talk to `org.freedesktop.Flatpak`).

`-Dionclient.screenshots.clipboard=wl-copy|xclip|window|awt|helper` forces one way. `IONCLIENT_AUTOTEST=screenshots`
opens the list from the main menu, then the newest screenshot, copies it and logs how that went, saving
`screenshots/ionclient-shots-list.png`, `-view.png` and `-copied.png`; 1.8.9 then opens a flat world for
the pause menu (`-pause.png`).

## HUD, zoom and chat (both versions)

What players otherwise install LabyMod or OptiFine for. Everything here is off until it is switched
on in the settings, except the zoom key and right-click copy. None of it is in the LabyMod addon,
which leaves these to LabyMod.

**HUD widgets** (ION Client > HUD..., or the unbound "Edit HUD Layout" key). This opens the editor over
the game. "+ Add Widget" lists the widgets that are not on screen yet, with a search; a click adds one.
Clicking a widget in the editor opens its settings beside it, with "Reset Position" and "Remove"
at the bottom (the sidebar cannot be removed).

| Widget         | Shows                                                                    |
|----------------|--------------------------------------------------------------------------|
| FPS            | frames per second                                                        |
| Ping           | the player's own ping, as the tab list knows it                          |
| CPS            | left and right clicks per second                                         |
| Coordinates    | the block position and the direction faced                               |
| Sprint Status  | 1.8.9: what Toggle Sprint and Toggle Sneak hold right now                |
| Keystrokes     | W A S D, both mouse buttons and jump, lit while held                     |
| Armor          | armor and held item with their remaining durability, arrows under a bow  |
| Potion Effects | icon, name, level and time left; on 1.21.1 it replaces the corner icons  |
| Next Event     | on ION: when the round's next items, crystals or reveal come             |
| Resources      | on ION: what the player carries of the items a Bedwars or PirateCraft round is played for |
| Bow Stats      | on ION: accuracy, kill streak and longest hit in this Bowbash round      |

| Widget              | Settings (the default first)                                             |
|---------------------|--------------------------------------------------------------------------|
| FPS, Ping, CPS, Coordinates | Style: Label ("FPS: 144") or Short ("144 FPS"); Background: OFF or ON |
| CPS                 | Buttons: Both or Left                                                    |
| Coordinates         | Position: ON or OFF; Facing: ON or OFF                                   |
| Sprint Status       | Sprint: ON or OFF; Sneak: ON or OFF; Background: OFF or ON               |
| Keystrokes          | Mouse: Names, Clicks (clicks per second while clicking) or OFF; Jump Bar: ON or OFF |
| Armor               | Layout: Column or Row; Durability: Number, Percent, Bar or OFF; Held Item: ON or OFF; Arrows: With Bow, Always or OFF |
| Potion Effects      | Style: Full or Compact (icon and time)                                   |
| Next Event          | Show: Next, Next 2, Next 3 or Next 5; Background: OFF or ON              |
| Resources           | Layout: Column or Row                                                    |
| Bow Stats           | Style: Label (a line each) or Short (the values in one line); Accuracy: percent and hits, either one, or OFF; Streak: ON or OFF; Longest Hit: ON or OFF; Background: OFF or ON |
| Sidebar             | Mirrored: OFF or ON; Numbers: ON or OFF                                  |
| All, the sidebar too | Size: 100%, 125%, 150%, 200%, 50% or 75%, on top of the GUI scale       |

A widget with all its lines off shows nothing in the game, and its name in the editor.

A new setting is a line in `HudOption`, named in its widget's list in `HudWidget`: the panel, the
settings file and its default follow from that, and the drawing asks `HudLayout.option` for it.
Size comes with every widget by itself: a widget measures itself at 100%, gets its place from
`Placer.box`, and draws from (0, 0) between `IonHud.begin` and the matching pop.

Text widgets are plain shadowed text, the label in periwinkle and the value in white. Unmoved
widgets stack in the top-left corner without gaps (armor sits at the right edge, potion effects in
the top-right corner). Drag a widget anywhere in the editor; it snaps to the edges and the centre
lines, and to the widgets near it, with the space between two lines of text (Shift turns that off). It
remembers the screen third it was dropped in and its distance from that edge, so it stays put when the
window or GUI scale changes. "Reset Positions" sends everything home, "Reset Position" in a widget's
settings only that one.

Next Event, Resources and Bow Stats show nothing where the server says nothing: in the lobby, in other modes, on
other servers. The editor draws them with sample values.

**The sidebar** is always in the editor, to be dragged like a widget. "Mirrored" flips it for the left
side of the screen (scores at its left, names ending at its right). "Numbers: OFF" (also on the chat
page) leaves the red scores out and narrows the sidebar to its names. Untouched, the game draws its
own sidebar; once it is moved, resized, mirrored or without numbers the mod draws it instead, with vanilla's
measurements (`SidebarLayout`).

**Gameplay** (ION Client > Gameplay...):

- **Zoom.** Hold C (rebindable; left out beside OptiFine on 1.8.9, which has its own on that
  key). The field of view is divided by the Zoom Level (4x by default), the mouse turns slower
  by as much, and the wheel zooms further in and out until the key is let go.
- **Fullbright.** The light map is built with a brightness far past the slider's end; the
  Brightness setting itself is not touched. Also on the unbound "Fullbright" key.
- **Toggle Sprint, Toggle Sneak** (1.8.9; 1.21.1 has both in vanilla's Controls).

**Chat & Tab List** (ION Client > Chat & Tab List...):

- **Timestamps**: `[14:05]` in grey in front of every message.
- **Stack Repeats**: a message that comes several times in a row is shown once, with `[x3]`.
- **Right-Click Copy** (on by default): a right click on a chat message copies its text.
- **Name Mention**: the player's name in yellow, optionally with a sound. The echo of what the
  player just sent does not count.
- **Ping Numbers**: the tab list shows the ping as a number in place of the bars, in the bars'
  colour.

The rules live in `common/` (`hud/`, `game/`, `chat/`) and are unit-tested from `mc-1.8.9`
(`HudLayoutTest`, `IonChatRulesTest`, `IonZoomTest`); each version only draws and hooks. On 1.8.9 the
hooks are `GameForge` (keys, mouse, the HUD pass) and mixins into `EntityRenderer` (field of view,
mouse speed, light map), `GuiNewChat`, `GuiChat`, `GuiPlayerTabOverlay` and `GuiIngame`; on 1.21.1
mixins into `GameRenderer`, `MouseHandler`, `LightTexture`, `Gui`, `ChatComponent`, `ChatScreen` and
`PlayerTabOverlay`, with the keys added to `Options` the way the feedback key is.

`IONCLIENT_AUTOTEST=widgets` opens a flat world with armor, a bow, effects and a sidebar, switches
everything on and saves `screenshots/ionclient-hud-*.png`: the widgets, the editor, a widget's settings
panel, the list of widgets to add, the sidebar
mirrored and without numbers, the chat, the tab list, the zoom, Fullbright at night, the
settings pages, and a made-up Bowbash round (`-round`, `-round-deathmatch`, `-round-over`).

## Macros (both versions)

ION Client > Macros... lists the player's macros. A macro has a key and up to 20 chat messages or
commands, and the key sends them. "On Press: Open Chat" makes it an auto text instead: the key opens the
chat with the text already in it, to be finished and sent by hand.

- **Key.** Any key, or a mouse button other than left and right, with CTRL, SHIFT or ALT if wanted.
  Modifiers the macro does not ask for are ignored, so G also works while sneaking or sprinting; when
  both G and CTRL + G have a macro, CTRL + G only sets off its own. The key keeps what it does in the
  game, and macros only start in the world, not while a screen is open.
- **Wait.** Every message after the first can wait up to 30 seconds after the one above it. Pressing
  the key again while the macro runs stops it. So does leaving the server.
- **Only on Server.** One or more addresses, separated by commas; subdomains count. Empty means everywhere,
  singleplayer too.
- **Spam limit.** Vanilla servers disconnect whoever sends about ten messages at once. `MacroRunner`
  counts along the way the server does and holds the rest back until there is room again.
- **Length.** 256 characters per message. On 1.8.9 what is sent is cut to what the server accepts, as in
  the chat box: 100 characters, unless the server announced more.

Macros only write to chat; they press no keys and click nothing. They are saved in
`config/ionclient.json` under `macros`. The rules and the layout live in `common/` (`macros/`, tested by
`IonMacrosTest`); each version has the two screens and a `MacroGame` for the keys and the chat. The
LabyMod addon leaves them out, since LabyMod has its own.

`IONCLIENT_AUTOTEST=macros` opens a flat world and saves `screenshots/ionclient-macros-*.png`: the list,
the editor, the chat after a macro ran and the chat box an auto text opened.

## Modern textures (1.8.9)

The 1.8.9 jar builds `resourcepacks/ION Modern Textures.zip`, the textures of Minecraft 26.3
moved to their 1.8.9 paths and layouts. It is selected by default, below the player's own
packs; the "Modern Textures" setting and the vanilla Resource Packs screen both turn it on and off,
and each shows what the other chose. No Mojang texture ships in the ION jar: they are taken from Mojang's own client jar on
the player's machine. At the start of every launch a background thread checks the pack's stamp
(source version, converter revision, table hash, stored as the zip comment) and only rebuilds it
when that changed; the build takes a few seconds.

The client jar (41 MB) is taken from, in order: `-Dionclient.modernTextures.jar=<path>`,
`<gameDir>/ionclient/modern-textures/client-26.3.jar`, `<gameDir>/versions/26.3/26.3.jar`, and only
then downloaded from `piston-data.mojang.com` into the second location. Every copy is checked
against the pinned SHA-1. `-Dionclient.modernTextures=false` turns the feature off.

`mc-1.8.9/src/main/resources/assets/ionclient/modern_textures/mapping.txt` says where each 1.8.9
texture comes from (renames since 1.13, the clock and compass frames stitched back into strips,
water tinted blue). Block and item textures it doesn't list are taken by the same name. It also
covers the entities whose texture layout is unchanged, armor, banners, sky, weather, colour maps
and the font, and it puts the atlases back together that modern versions split into sprites: HUD
icons, widgets, particles, status effect icons, moon phases, map markers and redstone dust. What
stays vanilla, and why, is noted in the table: among others the remodelled mobs (cows, pigs,
horses, villagers, bats), signs, spawn eggs, the enchantment glint and the container screens.

**Precaching from the ION Launcher.** Put the jar where the mod looks for it, before the game starts.
Helios already does this for a `File` module in the server's `modules`, with no launcher changes
(`path` is relative to the instance directory, which is the game directory):

```json
{
    "id": "net.minecraft:client-textures:26.3",
    "name": "Minecraft 26.3 textures (for ION Modern Textures)",
    "type": "File",
    "artifact": {
        "size": 41483720,
        "MD5": "cdfae0ad6fd58d11ed5500f22abe205a",
        "path": "ionclient/modern-textures/client-26.3.jar",
        "url": "https://piston-data.mojang.com/v1/objects/e877b6a07acd633fb3bb475002175cec036e7b87/client.jar"
    }
}
```

When the pinned version changes (`ModernTextureSource`), this entry has to change with it,
otherwise the mod ignores the precached jar and downloads the new one itself.

## Modern blocks (1.8.9)

On a server that runs a newer Minecraft, ViaVersion sends a 1.8 client the closest 1.8 block for
everything newer: cherry planks arrive as acacia planks. ION's build server also names the real block,
and the mod draws it with the models and textures of the 26.3 client jar that Modern Textures fetches
anyway. This is looks only. The world keeps the 1.8 block, so what you walk into, the outline and
the breaking are that block's.

- **The setting** Modern Blocks turns the drawing off. Then everything is as in plain 1.8.
- **The lever** beside the creative inventory picks what it lists: every block of the server's version, or
  1.8's only. It does not change how the world looks, and it is only there on servers that take modern blocks.
- **The server** can move the lever. The build server does so when you arrive on a map and when the map's
  profile is changed: up on modern maps, down on 1.8 maps. After that it is yours until the server's next word.
  Off the maps your own last choice counts (`creativeModernBlocks` in `config/ionclient.json`).
- **Pick block** gives the modern block you look at, wherever the lever is.
- **Items that are no blocks** are on the list too, on the tabs they belong to: netherite and copper gear, spears,
  spawn eggs, boats, discs and so on. Like the blocks they are 1.8 items underneath (a netherite helmet is a diamond
  one) and look and are named like the real thing. Modern armor also shows on whoever wears it, armor stands included,
  and an elytra as folded wings.

- **Placing and opening.** The game puts the 1.8 block into the world itself and the server answers a moment
  later. `ModernPlacing` shows the modern block at once, in the state its stand-in suggests, and the server's
  answer corrects it. Items that only stand in as a block (raw iron as iron ore, a shield as a banner) place nothing.
- **Sounds.** Placing, hitting and breaking a modern block sounds as it does in 26.2, whoever does it. Your own placed
  block is heard at once, as on a modern client, and the server's 1.8 sound for it is dropped. `ModernSounds` picks the
  sounds. The files (1117, 10 MB) are not in the client jar: `ModernSoundFiles` takes them from the launcher's assets
  or downloads them from Mojang into `<gameDir>/ionclient/modern-sounds`, checked against their SHA-1. Until a
  sound's files are there, the 1.8 one plays. Footsteps are still the 1.8 block's.
- **Names.** ViaVersion calls such items "1.19.4 Cherry Planks". They get the game's own (English) name back,
  items that are no blocks included; names given by a player or a server stay.

- **Height.** With Ionium installed, blocks from y -64 to 319 show and can be stood on, broken and placed, where
  1.8 ends at 0 and 255. `TallWorld` keeps the extra sections beside the chunk's own sixteen, with the light the
  server sends for them. Without Ionium the mod does not ask for them and the world stays as it was: neither
  vanilla's renderer nor OptiFine's can draw them. `-Dionclient.tallWorlds=false` turns it off.

Decorated pots, heads, banners, conduits and copper golem statues have no block model in the modern game
and keep the 1.8 look. The LabyMod addon does not draw modern blocks and does not claim to
(`IonBlocks` in `labymod/`).

The channel is `ionclient:blocks`, described in `common/.../IonBlocksProtocol.java`; the server side is
`IonBlocksContract` in IONPlugins' `core/utilities`. The code is in `mc-1.8.9/.../client/blocks/`: `ModernOverlay`
holds what the server named, the `ModernBlocks*Mixin`s hand it to the renderer (vanilla's, OptiFine's and
Ionium's), `BlockView` knows the setting and the lever. The lists of items and of
block states are generated:

```bash
python3 mc-1.8.9/tools/ask_item_stand_ins.py <port of ModernBlocksTestServer> <IONPlugins checkout> <26.3 client jar>
python3 mc-1.8.9/tools/generate_modern_block_items.py <IONPlugins checkout> <26.3 client jar> <minestom data jar>
python3 mc-1.8.9/tools/generate_modern_block_sounds.py 26.2 <minestom data jar>
```

`IONCLIENT_AUTOTEST=modernblocks` checks all of it against IONPlugins' `ModernBlocksTestServer` (Minestom behind
ViaProxy, port with `-Dionclient.autotest.server=127.0.0.1:25599`) and saves
`screenshots/ionclient-modernblocks-*.png`. It works with the built jar as well, which is how to try it next to
OptiFine or Ionium. `IONCLIENT_AUTOTEST=tallworld` does the same for the blocks below 0 and above 255 on the same
server and saves `ionclient-tallworld-*.png`; it needs Ionium, or `-Dionclient.tallWorlds=force` for everything but
the pictures. Start the server afresh for every run, the test breaks and places blocks.
`IONCLIENT_AUTOTEST=modernsounds` checks the sounds in a world of its own and needs no server.

## The coins API

The main menu asks `GET <api>/api/stats/player/<uuid>/coins` (answer `{"uuid", "coins"}`, 404
for an unknown player), a public read-only route added to the Strapi backend
(`API-IONNNetworkNewWebsite`, `src/api/stats`). Until that route is deployed, and on any 404,
the mod falls back to the public player search (`/api/stats/players/search?q=<name>`) and picks
the row with the player's UUID. Nothing but the player's own UUID and name is sent.

The base URL defaults to `https://beta-api.ion-network.de` and can be changed with
`-Dionclient.api=https://...`.

## Building

The build needs a JDK 21 for Gradle (Gradle 8.14 does not run on Java 25) and provisions the
Java 8 and 21 toolchains it compiles with by itself.

```bash
export JAVA_HOME=~/.gradle/jdks/eclipse_adoptium-21-amd64-linux.2   # or any JDK 21
./gradlew buildAll
```

`buildAll` builds every target and collects the four jars in `build/libs/`. The targets can also
be built one at a time:

```bash
./gradlew :mc-1.8.9:build                 # Forge 1.8.9
./gradlew -p mc-1.21.1 :fabric:build      # or :neoforge:build, :forge:build
```

## Layout

```
common/      brand constants and the entry's layout rules; pure Java 8, compiled into every target
mc-1.8.9/    unimined build: src/main (MCP names: the entry, its mixins) + src/forge (the @Mod)
mc-1.8.9-lwjgl3/  plain Java build of the LWJGL3 coremod merged into the 1.8.9 jar (no Minecraft classes)
mc-1.21.1/   Architectury Loom build, included from the root: src/main (mojmap: the entry, its
             mixins) + fabric/, neoforge/, forge/ (one entrypoint and metadata file each)
```

Two build systems because neither covers everything: unimined handles Forge 1.8.9 but cannot
apply the binary patches of NeoForge 21.1 / Forge 52, and Architectury Loom handles the 1.21.1
trio but not 1.8.9. They cannot share a buildscript classpath, so `mc-1.21.1` is an included
build. Versions live in the root `gradle.properties`, which the included build reads too.

### How the pin works

`ServerList` gets a mixin that inserts an `IonServerData` (a `ServerData` subclass) at index 0
after loading and takes it out again around saving, and refuses `remove`/`swap`/`replace` on it.
Because the pinned entry sits in the same list the screen indexes into, every index-based
operation on the player's own servers stays correct. The selection list swaps the vanilla row
for `IonServerEntry`, which extends the vanilla entry (so joining works untouched) and only
overrides the drawing and clicks. The screen's edit and delete buttons are disabled while the
pinned entry is selected.

## Running in the IDE / self-test

```bash
./gradlew :mc-1.8.9:forgeRunClient
./gradlew -p mc-1.21.1 :fabric:runClient    # :neoforge:runClient, :forge:runClient
```

With `IONCLIENT_AUTOTEST=1` in the environment the client saves
`screenshots/ionclient-autotest-title.png` from the main menu, then opens the multiplayer screen
on its own, waits for the ping, writes `screenshots/ionclient-autotest.png`, then shows Options
and the ION Client settings (`ionclient-autotest-options.png`, `ionclient-autotest-settings.png`,
and scrolled to the end `ionclient-autotest-settings-scrolled.png`) and quits. That is how the displays are checked without a person at the keyboard. Dev sessions are offline and
have no ION profile, so `IONCLIENT_DEV_UUID` and `IONCLIENT_DEV_NAME` point the coin lookup (and
the cape lookup for your own player) at a real account.

### Capturing panoramas

With `IONCLIENT_PANORAMA=1` set, or a file named `ionclient-panorama` in the game directory
(handy in a launcher instance), pressing F6 in-world hides the HUD, sets FOV 90, turns the camera
through the six cube faces starting from the current view direction (a second per face, so
shader TAA and exposure settle) and saves `panoramas/<time>/panorama_0..5.png`. It captures the
normal frame rather than using vanilla's offscreen panorama grabber, which Sodium and Iris leave
empty. New sets go under `assets/ionclient/textures/gui/title/background/<set>/` in both
versions and into `IonPanoramas.SETS`.

The Forge 1.21.1 dev run does not launch under Architectury Loom 1.11 (FML's
`ImmediateWindowHandler` cannot find the `minecraft` module in the userdev game layer, with or
without the early window). The Forge 1.21.1 jar is therefore compile-verified only; its entry
code is the same as the Fabric and NeoForge jars, which were run.
