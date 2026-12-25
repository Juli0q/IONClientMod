package de.ionnetwork.client;

import de.ionnetwork.client.capes.IonCapeSource;
import de.ionnetwork.client.capes.IonCapes;
import de.ionnetwork.client.game.IonGameModes;
import de.ionnetwork.client.game.IonVisuals;
import de.ionnetwork.client.hud.HudLayout;
import de.ionnetwork.client.hud.HudOption;
import de.ionnetwork.client.hud.HudWidget;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * What the ION Client settings screen shows and where, shared by every version's screen.
 *
 * <p>Each version draws with its own widgets (GuiButton in 1.8.9, CycleButton in 1.21), but the
 * sections, the options, their wording and the layout are decided here, so the screen reads the
 * same everywhere. The look follows vanilla's options screens: a header with the title, a darker
 * band holding two columns of 150px buttons, a footer with Done. The ION accents are the title's
 * "ION" in the logo gradient and the gradient line under the header.
 *
 * <p>When the options are taller than the band, the band scrolls like one of vanilla's lists: the
 * {@link Layout} says how far and where the scrollbar goes, each screen moves and clips its buttons.
 */
public final class IonSettingsMenu {

    private IonSettingsMenu() {
    }

    /** The title is {@link IonEntryStyle#BRAND_WORD} in the logo gradient, then this in white. */
    public static final String TITLE_REST = " Client";
    /** The options-screen button that opens this screen, drawn the same way as the title. */
    public static final String BUTTON_REST = " Client...";

    public static final int HEADER_HEIGHT = 33;
    public static final int FOOTER_HEIGHT = 33;
    /** The gradient line at the bottom of the header (where vanilla draws its separator). */
    public static final int SEPARATOR_HEIGHT = 2;
    public static final int BUTTON_WIDTH = 150;
    public static final int BUTTON_HEIGHT = 20;
    public static final int COLUMN_GAP = 10;
    public static final int ROW_HEIGHT = BUTTON_HEIGHT + 4;
    /** A section heading's line, including the gap to its buttons. */
    public static final int HEADING_HEIGHT = 13;
    public static final int SECTION_GAP = 6;
    public static final int DONE_WIDTH = 200;
    /** The widest a tooltip wraps to. */
    public static final int TOOLTIP_WIDTH = 200;
    public static final int HEADING_COLOR = IonBrand.TEXT_MUTED;
    /**
     * Where a version has no texture for them (1.8.9), the band and the footer separator are
     * filled in the colours of 1.21's {@code menu_list_background} and {@code footer_separator}.
     */
    public static final int BAND_FILL = 0x70000000;
    public static final int FOOTER_LINE_DARK = 0xBF000000;
    public static final int FOOTER_LINE_LIGHT = 0x33FFFFFF;
    /** How far one notch of the mouse wheel scrolls: half a row, as in vanilla's lists. */
    public static final int SCROLL_STEP = ROW_HEIGHT / 2;
    public static final int SCROLLBAR_WIDTH = 6;
    public static final int SCROLLBAR_GAP = 4;
    /** The shortest the scrollbar's thumb gets, as in vanilla's lists. */
    public static final int THUMB_MIN_HEIGHT = 32;
    /** Vanilla's scrollbar colours: the track, the thumb, the thumb's lit top-left. */
    public static final int SCROLLBAR_TRACK = 0xFF000000;
    public static final int SCROLLBAR_THUMB = 0xFF808080;
    public static final int SCROLLBAR_THUMB_LIGHT = 0xFFC0C0C0;

    // ---- options ----------------------------------------------------------------------------

    /** A labelled group of options. */
    public static final class Section {
        public final String title;
        public final List<Item> items;

        Section(String title, Item... items) {
            this.title = title;
            this.items = Collections.unmodifiableList(Arrays.asList(items));
        }
    }

    /** One button. */
    public abstract static class Item {
        public final String label;

        Item(String label) {
            this.label = label;
        }

        public abstract String tooltip();
    }

    /** A setting that cycles through fixed values: "Label: Value". */
    public abstract static class Choice extends Item {
        private final String tooltip;
        private final boolean enabled;
        /** Whether changing it changes the screen's scaled size, so the screen must lay out again. */
        public final boolean resizesScreen;

        public Choice(String label, String tooltip, boolean enabled, boolean resizesScreen) {
            super(label);
            this.tooltip = tooltip;
            this.enabled = enabled;
            this.resizesScreen = resizesScreen;
        }

        /** The display text of every value, in cycling order. */
        public abstract List<String> values();

        public abstract int selected();

        /** Applies value {@code index}; saving is left to the screen closing, as in vanilla. */
        public abstract void select(int index);

        public boolean enabled() {
            return enabled;
        }

        @Override
        public String tooltip() {
            return tooltip;
        }

        /** Vanilla's wording: {@code Label: Value}. */
        public String message() {
            return label + ": " + values().get(selected());
        }

        /** Moves to the next value, or the previous one (shift-click, as vanilla). */
        public void cycle(boolean backwards) {
            int count = values().size();
            select(Math.floorMod(selected() + (backwards ? -1 : 1), count));
        }
    }

    /** A button that opens a web page, after vanilla's "open this link?" prompt. */
    public static final class Link extends Item {
        public final String url;

        Link(String label, String url) {
            super(label);
            this.url = url;
        }

        @Override
        public String tooltip() {
            return url.replaceFirst("^https?://", "");
        }
    }

    /** A button that opens one of the settings' own pages (see {@link #page}). */
    public static final class Page extends Item {
        public final String id;
        private final String tooltip;

        Page(String label, String id, String tooltip) {
            super(label);
            this.id = id;
            this.tooltip = tooltip;
        }

        @Override
        public String tooltip() {
            return tooltip;
        }
    }

    /** A button the version's screen acts on itself, told apart by its id. */
    public static final class Action extends Item {
        public final String id;
        private final String tooltip;

        Action(String label, String id, String tooltip) {
            super(label);
            this.id = id;
            this.tooltip = tooltip;
        }

        @Override
        public String tooltip() {
            return tooltip;
        }
    }

    public static final String PAGE_GAMEPLAY = "gameplay";
    public static final String PAGE_CHAT = "chat";
    public static final String PAGE_VISUALS = "visuals";
    public static final String PAGE_CAPES = "capes";
    public static final String PAGE_GAME_MODES = "gamemodes";
    /** Opens the screen in which HUD widgets are added, set up and dragged into place. */
    public static final String ACTION_HUD_EDITOR = "hud_editor";
    /** Opens the list of macros. */
    public static final String ACTION_MACROS = "macros";

    private static final String ON = "ON";
    private static final String OFF = "OFF";
    private static final List<String> ON_OFF = Collections.unmodifiableList(Arrays.asList(ON, OFF));

    /**
     * The screen's sections.
     *
     * @param desktopScale the desktop scale factor when the version supports matching it (1.8.9),
     *                     or {@code 0} to leave the option out; {@code 1} shows it disabled, since
     *                     only the LWJGL3 runtime reports a scaled desktop
     * @param modernTextures whether the version builds the modern texture pack and draws modern blocks (1.8.9)
     */
    public static List<Section> sections(double desktopScale, boolean modernTextures) {
        List<Section> sections = new ArrayList<>();
        sections.add(new Section("Menus", panorama(), coins(), pin()));
        List<Item> display = new ArrayList<>();
        if (desktopScale > 0) {
            display.add(desktopScale(desktopScale));
        }
        if (modernTextures) {
            display.add(modernTextures());
            display.add(modernBlocks());
        }
        if (!display.isEmpty()) {
            sections.add(new Section("Display", display.toArray(new Item[0])));
        }
        sections.add(new Section("Game",
                new Action("HUD...", ACTION_HUD_EDITOR, "Add widgets to your screen, such as FPS, keystrokes and armor, "
                        + "drag them where you want them and click one to change how it looks. The sidebar can be moved "
                        + "and mirrored there too."),
                new Page("Gameplay...", PAGE_GAMEPLAY, "Zoom, full brightness and the sprint and sneak toggles."),
                new Page("Visuals...", PAGE_VISUALS, "How your own screen is drawn: view bobbing, the fire while you burn, "
                        + "your name tag in third person, and the sky's time and weather."),
                new Page("Chat & Tab List...", PAGE_CHAT, "Timestamps, repeated messages, copying, your name in chat, "
                        + "ping numbers in the tab list and the sidebar's score numbers."),
                new Action("Macros...", ACTION_MACROS, "Keys that send chat messages or commands for you, or open the chat "
                        + "with a text already written."),
                new Page("Capes...", PAGE_CAPES, "The capes players wear at OptiFine, LabyMod and MinecraftCapes, shown "
                        + "on them and on you, each service on its own switch."),
                new Page("Game Modes...", PAGE_GAME_MODES, "What ION's rounds add to the crosshair, the hearts and the "
                        + "experience bar. More for them is in the HUD's widgets.")));
        sections.add(new Section("Steam Deck", steamKeyboard(), chatLift()));
        sections.add(new Section("Beta Feedback", feedbackNotices()));
        sections.add(new Section(IonBrand.SERVER_NAME,
                new Link("Website", IonBrand.WEBSITE),
                new Link("Discord", IonBrand.DISCORD_INVITE)));
        return sections;
    }

    /** A page's title, shown after the screen's own ("ION Client · Capes"). */
    public static String pageTitle(String page) {
        return PAGE_GAMEPLAY.equals(page) ? "Gameplay"
                : PAGE_VISUALS.equals(page) ? "Visuals" : PAGE_CAPES.equals(page) ? "Capes"
                : PAGE_GAME_MODES.equals(page) ? "Game Modes" : "Chat & Tab List";
    }

    /**
     * The sections of one of the pages the main screen's "Game" buttons open.
     *
     * @param legacy whether this is 1.8.9, which gets what later versions have in vanilla (the sprint and
     *               sneak toggles)
     * @param zoom   whether this mod's zoom key exists (not beside OptiFine, which brings its own)
     */
    public static List<Section> page(String page, boolean legacy, boolean zoom) {
        List<Section> sections = new ArrayList<>();
        if (PAGE_GAMEPLAY.equals(page)) {
            if (zoom) {
                sections.add(new Section("Zoom", zoomLevel(), toggle("Scroll to Zoom",
                        "While you hold the zoom key, the mouse wheel zooms further in and back out instead of "
                                + "changing the hotbar slot.", true, false, IonSettings::zoomScroll, IonSettings::setZoomScroll)));
            }
            sections.add(new Section("View", toggle("Fullbright", "Draws the world at full brightness, however dark it is. "
                    + "The Fullbright key (unbound, see Controls) switches it too.", true, false,
                    IonSettings::fullbright, IonSettings::setFullbright)));
            if (legacy) {
                sections.add(new Section("Movement",
                        toggle("Toggle Sprint", "A press of the sprint key keeps you sprinting until you press it again.",
                                true, false, IonSettings::toggleSprint, IonSettings::setToggleSprint),
                        toggle("Toggle Sneak", "A press of the sneak key keeps you sneaking until you press it again.",
                                true, false, IonSettings::toggleSneak, IonSettings::setToggleSneak)));
            }
        } else if (PAGE_VISUALS.equals(page)) {
            sections.addAll(visuals(legacy));
        } else if (PAGE_GAME_MODES.equals(page)) {
            sections.add(new Section("Bowbash",
                    toggle("Kit Items on XP Bar", "Counts your kit items (\"3/8\") where the level is. The bar shines while no "
                            + "more fit, and pulses red once none are charged any more.", true, false,
                            IonGameModes::kitBar, IonGameModes::setKitBar),
                    toggle("Flawless Hearts", "Your hearts look like hardcore's until your first death of the round.",
                            true, false, IonGameModes::flawlessHearts, IonGameModes::setFlawlessHearts),
                    toggle("Hit Marker", "Marks the crosshair when your shot hits someone and says from how far, in gold "
                            + "for a kit item.", true, false, IonGameModes::hitMarker, IonGameModes::setHitMarker),
                    toggle("Damage Direction", "A red arc around the crosshair points to where a shot that hit you came from.",
                            true, false, IonGameModes::damageDirection, IonGameModes::setDamageDirection)));
        } else if (PAGE_CAPES.equals(page)) {
            sections.add(new Section("Services", cape(IonCapeSource.OPTIFINE), cape(IonCapeSource.LABYMOD),
                    cape(IonCapeSource.MINECRAFT_CAPES)));
        } else {
            sections.add(new Section("Chat",
                    toggle("Timestamps", "Starts every chat message with the time it arrived.", true, false,
                            IonSettings::chatTimestamps, IonSettings::setChatTimestamps),
                    toggle("Stack Repeats", "Shows a message that comes several times in a row once, with a count.",
                            true, false, IonSettings::chatStacking, IonSettings::setChatStacking),
                    toggle("Right-Click Copy", "A right click on a chat message copies its text.", true, false,
                            IonSettings::chatCopy, IonSettings::setChatCopy),
                    mention()));
            sections.add(new Section("Tab List & Sidebar",
                    toggle("Ping Numbers", "Shows each player's ping in the tab list as a number instead of bars.",
                            true, false, IonSettings::tabPing, IonSettings::setTabPing),
                    sidebarNumbers("Sidebar Numbers")));
        }
        return sections;
    }

    /** One widget's own settings, for the panel the HUD editor opens beside it. */
    public static List<Choice> widget(HudWidget widget) {
        List<Choice> choices = new ArrayList<>();
        for (HudOption option : widget.options) {
            choices.add(new Choice(option.label, option.tooltip, true, false) {
                @Override
                public List<String> values() {
                    return option.valueLabels;
                }

                @Override
                public int selected() {
                    return HudLayout.optionIndex(widget, option);
                }

                @Override
                public void select(int index) {
                    HudLayout.setOption(widget, option, index);
                }
            });
        }
        if (widget == HudWidget.SIDEBAR) {
            choices.add(toggle("Mirrored", "Flips the sidebar for the left side of the screen: the scores at its left, "
                    + "the names ending at its right.", true, false, IonSettings::sidebarMirrored, IonSettings::setSidebarMirrored));
            choices.add(sidebarNumbers("Numbers"));
        }
        return choices;
    }

    private static Choice sidebarNumbers(String label) {
        return toggle(label, "The red score numbers at the right of the sidebar.", true, false,
                () -> !IonSettings.hideScoreNumbers(), on -> IonSettings.setHideScoreNumbers(!on));
    }

    /**
     * The Visuals page. 1.8.9 gets four options more, for what later versions have in vanilla's own
     * settings: Menu Background Blur, FOV Effects and Damage Tilt.
     */
    private static List<Section> visuals(boolean legacy) {
        List<Item> view = new ArrayList<>();
        if (legacy) {
            view.add(toggle("Menu Blur", "Blurs the world behind inventories and menus, as newer Minecraft versions do.",
                    true, false, IonVisuals::menuBlur, IonVisuals::setMenuBlur));
        }
        view.add(toggle("Minimal Bobbing", "With View Bobbing on (see Video Settings), only your hand sways as you "
                + "walk; the world stays still.", true, false, IonVisuals::minimalBobbing, IonVisuals::setMinimalBobbing));
        if (legacy) {
            view.add(toggle("Dynamic FOV", "The field of view widening when you sprint, fly or have a speed effect. "
                    + "OFF keeps it still; drawing a bow still zooms in.", true, false,
                    IonVisuals::dynamicFov, IonVisuals::setDynamicFov));
            view.add(fovStrength());
            view.add(toggle("Damage Tilt", "The camera's jolt when you take damage.", true, false,
                    IonVisuals::damageTilt, IonVisuals::setDamageTilt));
        }
        view.add(toggle("Low Fire", "Draws the flames that cover the screen while you burn lower, so they hide less "
                + "of it.", true, false, IonVisuals::lowFire, IonVisuals::setLowFire));
        view.add(toggle("Own Name Tag", "Shows your name tag over your own head in third person (F5).", true, false,
                IonVisuals::ownNameTag, IonVisuals::setOwnNameTag));
        view.add(toggle("Item Physics", "Dropped items tumble as they fall and lie on the ground, piled on top of each "
                + "other, instead of floating and spinning.", true, false,
                IonVisuals::itemPhysics, IonVisuals::setItemPhysics));

        List<String> times = Collections.unmodifiableList(Arrays.asList("Server", "Sunrise", "Day", "Sunset", "Night"));
        Choice time = new Choice("Time of Day", "The time of day your sky shows. Only what you see changes; the "
                + "server's clock runs on.", true, false) {
            @Override
            public List<String> values() {
                return times;
            }

            @Override
            public int selected() {
                int index = IonVisuals.TIMES.indexOf(IonVisuals.time());
                return index < 0 ? 0 : index;
            }

            @Override
            public void select(int index) {
                IonVisuals.setTime(IonVisuals.TIMES.get(index));
            }
        };
        List<String> weathers = Collections.unmodifiableList(Arrays.asList("Server", "Clear"));
        Choice weather = new Choice("Weather", "Clear leaves out rain and snow, and the dark sky that comes with them, "
                + "on your screen only.", true, false) {
            @Override
            public List<String> values() {
                return weathers;
            }

            @Override
            public int selected() {
                return IonVisuals.clearWeather() ? 1 : 0;
            }

            @Override
            public void select(int index) {
                IonVisuals.setClearWeather(index == 1);
            }
        };
        return Arrays.asList(new Section("View", view.toArray(new Item[0])), new Section("Sky", time, weather));
    }

    private static Choice fovStrength() {
        List<String> values = new ArrayList<>();
        for (int percent : IonVisuals.FOV_STRENGTHS) {
            values.add(percent + "%");
        }
        List<String> names = Collections.unmodifiableList(values);
        return new Choice("FOV Strength", "How far Dynamic FOV changes the field of view when you sprint, fly or have a "
                + "speed effect. 100% is Minecraft's own amount; shift-click goes back up.", true, false) {
            @Override
            public List<String> values() {
                return names;
            }

            @Override
            public int selected() {
                return Math.max(0, IonVisuals.FOV_STRENGTHS.indexOf(IonVisuals.fovStrength()));
            }

            @Override
            public void select(int index) {
                IonVisuals.setFovStrength(IonVisuals.FOV_STRENGTHS.get(index));
            }
        };
    }

    private static final List<Integer> ZOOM_LEVELS = Collections.unmodifiableList(Arrays.asList(2, 3, 4, 5, 6, 8, 10));

    private static Choice zoomLevel() {
        List<String> values = new ArrayList<>();
        for (int level : ZOOM_LEVELS) {
            values.add(level + "x");
        }
        List<String> names = Collections.unmodifiableList(values);
        return new Choice("Zoom Level", "How far the zoom key (C, see Controls) zooms in while you hold it.", true, false) {
            @Override
            public List<String> values() {
                return names;
            }

            @Override
            public int selected() {
                int index = ZOOM_LEVELS.indexOf(IonSettings.zoomLevel());
                return index < 0 ? ZOOM_LEVELS.indexOf(4) : index;
            }

            @Override
            public void select(int index) {
                IonSettings.setZoomLevel(ZOOM_LEVELS.get(index));
            }
        };
    }

    private static Choice mention() {
        List<String> keys = Arrays.asList(IonSettings.MENTION_OFF, IonSettings.MENTION_HIGHLIGHT, IonSettings.MENTION_SOUND);
        List<String> values = Collections.unmodifiableList(Arrays.asList(OFF, "Highlight", "Highlight + Sound"));
        return new Choice("Name Mention", "When a chat message names you: your name in yellow, and a sound if you like.",
                true, false) {
            @Override
            public List<String> values() {
                return values;
            }

            @Override
            public int selected() {
                int index = keys.indexOf(IonSettings.chatMention());
                return index < 0 ? 0 : index;
            }

            @Override
            public void select(int index) {
                IonSettings.setChatMention(keys.get(index));
            }
        };
    }

    private static Choice panorama() {
        List<String> keys = new ArrayList<>();
        List<String> names = new ArrayList<>();
        keys.add(IonSettings.RANDOM_PANORAMA);
        names.add("Random");
        for (String set : IonPanoramas.SETS) {
            keys.add(set);
            names.add(IonPanoramas.displayName(set));
        }
        keys.add(IonSettings.VANILLA_PANORAMA);
        names.add("Minecraft");
        List<String> values = Collections.unmodifiableList(names);
        return new Choice("Panorama", "The main menu background. Random shows a different ION lobby shot each launch; "
                + "Minecraft brings back the vanilla panorama.", true, false) {
            @Override
            public List<String> values() {
                return values;
            }

            @Override
            public int selected() {
                int index = keys.indexOf(IonSettings.panorama());
                return index < 0 ? 0 : index;
            }

            @Override
            public void select(int index) {
                IonSettings.setPanorama(keys.get(index));
            }
        };
    }

    private static Choice coins() {
        return toggle("ION Coins", "Shows your ION coin balance in the main menu's top-right corner.", true, false,
                IonSettings::showCoins, IonSettings::setShowCoins);
    }

    private static Choice feedbackNotices() {
        // One option for both switches, so the section stays one slot wide (see the layout's merge).
        List<String> values = Collections.unmodifiableList(Arrays.asList("Marks + Chat", "Marks Only", "Chat Only", OFF));
        return new Choice("Feedback", "Beta feedback from other players. Marks: comments drawn where they were made "
                + "(tags over blocks and mobs, marks on menu slots, a pen after chat lines). Chat: a line when someone "
                + "leaves feedback, or yours gets a reply. Press F7 (see Controls) to leave your own.", true, false) {
            @Override
            public List<String> values() {
                return values;
            }

            @Override
            public int selected() {
                boolean marks = IonSettings.feedbackMarkers();
                boolean chat = IonSettings.feedbackNotices();
                return marks && chat ? 0 : marks ? 1 : chat ? 2 : 3;
            }

            @Override
            public void select(int index) {
                IonSettings.setFeedbackMarkers(index == 0 || index == 1);
                IonSettings.setFeedbackNotices(index == 0 || index == 2);
            }
        };
    }

    private static Choice pin() {
        return toggle("Pinned Server", "Keeps " + IonBrand.SERVER_NAME + " at the top of your multiplayer server list.",
                true, false, IonSettings::pinServer, IonSettings::setPinServer);
    }

    private static Choice cape(IonCapeSource source) {
        boolean elsewhere = IonCapes.shownByGame(source);
        String tooltip;
        switch (source) {
            case OPTIFINE:
                tooltip = elsewhere ? "OptiFine is installed and shows its capes itself."
                        : "Shows the OptiFine capes of the players around you, and your own. Asks optifine.net about each "
                        + "player by name.";
                break;
            case LABYMOD:
                tooltip = "Shows the LabyMod cloaks of the players around you, and your own. Asks labymod.net about each "
                        + "player by UUID.";
                break;
            default:
                tooltip = "Shows capes from minecraftcapes.net on the players around you, and your own. Asks it about "
                        + "each player by UUID. Animated capes stand still.";
                break;
        }
        if (!elsewhere) {
            tooltip += " A player with several capes wears the OptiFine one first, then LabyMod, then MinecraftCapes.";
        }
        return toggle(source.displayName, tooltip, !elsewhere, false, () -> {
            switch (source) {
                case OPTIFINE:
                    return IonSettings.optifineCapes();
                case LABYMOD:
                    return IonSettings.labyModCapes();
                default:
                    return IonSettings.minecraftCapes();
            }
        }, value -> {
            switch (source) {
                case OPTIFINE:
                    IonSettings.setOptifineCapes(value);
                    break;
                case LABYMOD:
                    IonSettings.setLabyModCapes(value);
                    break;
                default:
                    IonSettings.setMinecraftCapes(value);
                    break;
            }
        });
    }

    private static Choice modernTextures() {
        return toggle("Modern Textures", "Swaps the block and item textures for today's Minecraft ones. It is the "
                + "\"ION Modern Textures\" resource pack, so you can also turn it on or off in Resource Packs.",
                true, false, IonSettings::modernTextures, IonSettings::setModernTextures);
    }

    private static Choice modernBlocks() {
        return toggle("Modern Blocks", "Shows blocks newer than 1.8 as they really look, on servers that support it. "
                + "OFF shows the 1.8 blocks other 1.8 players see in their place.",
                true, false, IonSettings::modernBlocks, IonSettings::setModernBlocks);
    }

    private static Choice steamKeyboard() {
        List<String> keys = Arrays.asList(IonSteamKeyboard.AUTO, IonSteamKeyboard.ON, IonSteamKeyboard.OFF);
        List<String> values = Collections.unmodifiableList(Arrays.asList("Auto", ON, OFF));
        return new Choice("Steam Keyboard", "Opens Steam's on-screen keyboard when you click a text field, open the chat "
                + "or edit a sign or book. Auto: only in the Steam Deck's Game Mode and Big Picture. ON needs Steam running.",
                true, false) {
            @Override
            public List<String> values() {
                return values;
            }

            @Override
            public int selected() {
                int index = keys.indexOf(IonSettings.steamKeyboard());
                return index < 0 ? 0 : index;
            }

            @Override
            public void select(int index) {
                IonSettings.setSteamKeyboard(keys.get(index));
            }
        };
    }

    private static final List<Integer> CHAT_LIFTS = Collections.unmodifiableList(Arrays.asList(40, 45, 50, 55, 60, 65, 70, 75));

    private static Choice chatLift() {
        List<String> values = new ArrayList<>();
        for (int percent : CHAT_LIFTS) {
            values.add(percent + "%");
        }
        List<String> names = Collections.unmodifiableList(values);
        return new Choice("Chat Lift", "How far the chat moves up while Steam's keyboard covers the bottom of the screen "
                + "in Game Mode, as a share of the screen's height. Raise it if the keyboard still hides the chat input.",
                true, false) {
            @Override
            public List<String> values() {
                return names;
            }

            @Override
            public int selected() {
                int index = CHAT_LIFTS.indexOf(IonSettings.chatLift());
                return index < 0 ? CHAT_LIFTS.indexOf(60) : index;
            }

            @Override
            public void select(int index) {
                IonSettings.setChatLift(CHAT_LIFTS.get(index));
            }
        };
    }

    private static Choice desktopScale(double scale) {
        boolean scaled = scale > 1.0;
        String tooltip = "Multiplies the GUI scale by your desktop's scale, so menus keep their size on a scaled display. "
                + (scaled ? String.format(Locale.ROOT, "Your desktop is scaled %.2fx.", scale).replace(".00x", "x")
                : "Only applies when the game runs on LWJGL 3 on a scaled Linux Wayland desktop.");
        return toggle("Desktop Scale", tooltip, scaled, true, IonSettings::matchDesktopScale, IonSettings::setMatchDesktopScale);
    }

    private interface Getter {
        boolean get();
    }

    private interface Setter {
        void set(boolean value);
    }

    private static Choice toggle(String label, String tooltip, boolean enabled, boolean resizesScreen, Getter get, Setter set) {
        return new Choice(label, tooltip, enabled, resizesScreen) {
            @Override
            public List<String> values() {
                return ON_OFF;
            }

            @Override
            public int selected() {
                return get.get() ? 0 : 1;
            }

            @Override
            public void select(int index) {
                set.set(index == 0);
            }
        };
    }

    // ---- layout -----------------------------------------------------------------------------

    /** Where a section heading goes. */
    public static final class Heading {
        public final String text;
        public final int x;
        public final int y;

        Heading(String text, int x, int y) {
            this.text = text;
            this.x = x;
            this.y = y;
        }
    }

    /** Where an item's button goes. */
    public static final class Slot {
        public final Item item;
        public final int x;
        public final int y;
        public final int width;

        Slot(Item item, int x, int y, int width) {
            this.item = item;
            this.x = x;
            this.y = y;
            this.width = width;
        }
    }

    /**
     * The placed headings and buttons of one screen size, where they are before any scrolling: a
     * screen draws them {@code scroll} pixels higher, clipped to the band.
     */
    public static final class Layout {
        public final List<Heading> headings = new ArrayList<>();
        public final List<Slot> slots = new ArrayList<>();
        /** The band between header and footer, which is all that scrolls. */
        public final int bandTop;
        public final int bandBottom;
        /** How far the band scrolls; 0 when everything fits and there is no scrollbar. */
        public final int maxScroll;
        /** The scrollbar's left edge, right of the buttons. It fills the band's height. */
        public final int scrollbarX;

        public Layout(int bandTop, int bandBottom, int maxScroll, int scrollbarX) {
            this.bandTop = bandTop;
            this.bandBottom = bandBottom;
            this.maxScroll = maxScroll;
            this.scrollbarX = scrollbarX;
        }

        public int clamp(int scroll) {
            return Math.max(0, Math.min(maxScroll, scroll));
        }

        /** The thumb's height: the share of the options that the band shows. */
        public int thumbHeight() {
            int band = bandBottom - bandTop;
            int height = band * band / (band + maxScroll);
            return Math.max(Math.min(THUMB_MIN_HEIGHT, band), Math.min(height, band));
        }

        /** The thumb's top edge when scrolled by {@code scroll}. */
        public int thumbY(int scroll) {
            int travel = bandBottom - bandTop - thumbHeight();
            return maxScroll == 0 ? bandTop : bandTop + clamp(scroll) * travel / maxScroll;
        }

        /** The scroll that puts the thumb's top edge at {@code thumbY}, for dragging it. */
        public int scrollAt(int thumbY) {
            int travel = bandBottom - bandTop - thumbHeight();
            if (travel <= 0) {
                return 0;
            }
            // Rounded up, the inverse of thumbY's rounding down, so the ends are reached exactly.
            return clamp(((thumbY - bandTop) * maxScroll + travel - 1) / travel);
        }
    }

    /**
     * Places the sections in two columns, centred in the band between header and footer. A section's
     * buttons fill left to right, top to bottom. A screen too short for that gets the sections
     * {@link #folded}, then the buttons without headings, and when that is still too tall the band
     * scrolls ({@link Layout#maxScroll}).
     */
    public static Layout layout(List<Section> sections, int screenWidth, int screenHeight) {
        int bandTop = HEADER_HEIGHT;
        int bandHeight = screenHeight - HEADER_HEIGHT - FOOTER_HEIGHT;
        if (contentHeight(sections) > bandHeight) {
            sections = folded(sections);
        }
        int left = screenWidth / 2 - BUTTON_WIDTH - COLUMN_GAP / 2;
        int scrollbarX = left + 2 * BUTTON_WIDTH + COLUMN_GAP + SCROLLBAR_GAP;
        int contentHeight = contentHeight(sections);
        if (contentHeight > bandHeight) {
            Layout flat = flat(sections, left, bandTop, bandHeight, scrollbarX);
            if (flat != null) {
                return flat;
            }
        }
        int y = bandTop + Math.max(SECTION_GAP, (bandHeight - contentHeight) / 2);

        // Too tall even without headings: the headings stay and the band scrolls. Scrolled to its end,
        // the last row keeps the gap to the footer that the first has to the header.
        int maxScroll = contentHeight > bandHeight ? y + contentHeight + SECTION_GAP - (bandTop + bandHeight) : 0;
        Layout layout = new Layout(bandTop, bandTop + bandHeight, maxScroll, scrollbarX);
        for (Section section : sections) {
            layout.headings.add(new Heading(section.title, left, y));
            y += HEADING_HEIGHT;
            for (int i = 0; i < section.items.size(); i++) {
                int column = i % 2;
                int row = i / 2;
                layout.slots.add(new Slot(section.items.get(i), left + column * (BUTTON_WIDTH + COLUMN_GAP),
                        y + row * ROW_HEIGHT, BUTTON_WIDTH));
            }
            y += rows(section) * ROW_HEIGHT + SECTION_GAP;
        }
        return layout;
    }

    /**
     * For a screen too short even for the folded sections: every button in one grid, without the
     * headings. Null when not even that fits.
     */
    private static Layout flat(List<Section> sections, int left, int bandTop, int bandHeight, int scrollbarX) {
        List<Item> items = new ArrayList<>();
        for (Section section : sections) {
            items.addAll(section.items);
        }
        int height = (items.size() + 1) / 2 * ROW_HEIGHT - (ROW_HEIGHT - BUTTON_HEIGHT);
        if (height > bandHeight) {
            return null;
        }
        int y = bandTop + Math.max(SECTION_GAP, (bandHeight - height) / 2);
        Layout layout = new Layout(bandTop, bandTop + bandHeight, 0, scrollbarX);
        for (int i = 0; i < items.size(); i++) {
            layout.slots.add(new Slot(items.get(i), left + i % 2 * (BUTTON_WIDTH + COLUMN_GAP), y + i / 2 * ROW_HEIGHT, BUTTON_WIDTH));
        }
        return layout;
    }

    private static int contentHeight(List<Section> sections) {
        int height = 0;
        for (Section section : sections) {
            height += HEADING_HEIGHT + rows(section) * ROW_HEIGHT;
        }
        return height + SECTION_GAP * (sections.size() - 1) - (ROW_HEIGHT - BUTTON_HEIGHT);
    }

    /**
     * For a short screen (a small window, or a large GUI scale): each one-option section moves into
     * the free right-hand slot of an earlier section with an odd number of options, under both
     * headings ("Menus · Beta Feedback"), saving its heading and row.
     */
    private static List<Section> folded(List<Section> sections) {
        List<Section> out = new ArrayList<>();
        for (Section section : sections) {
            Section host = null;
            if (section.items.size() == 1) {
                for (Section earlier : out) {
                    if (earlier.items.size() % 2 == 1) {
                        host = earlier;
                        break;
                    }
                }
            }
            if (host == null) {
                out.add(section);
                continue;
            }
            List<Item> items = new ArrayList<>(host.items);
            items.add(section.items.get(0));
            out.set(out.indexOf(host), new Section(host.title + " · " + section.title, items.toArray(new Item[0])));
        }
        return out;
    }

    private static int rows(Section section) {
        return (section.items.size() + 1) / 2;
    }

    /** The Done button's top edge, centred in the footer. */
    public static int doneY(int screenHeight) {
        return screenHeight - FOOTER_HEIGHT + (FOOTER_HEIGHT - BUTTON_HEIGHT) / 2;
    }

    /** Colour of column {@code x} of the header line, sweeping the logo gradient across the screen. */
    public static int separatorColor(int x, int screenWidth) {
        return IonBrand.gradientAt(screenWidth <= 1 ? 0f : x / (float) (screenWidth - 1));
    }
}
