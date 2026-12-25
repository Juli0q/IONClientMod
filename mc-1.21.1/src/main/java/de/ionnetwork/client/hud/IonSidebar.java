package de.ionnetwork.client.hud;

import de.ionnetwork.client.IonSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The sidebar, drawn by this mod instead of the game once the player has moved it, resized it, mirrored it or
 * switched its numbers off. It is vanilla's sidebar to the pixel ({@link SidebarLayout}), only
 * somewhere else, larger or smaller, the other way round, or without the scores (and then as narrow as its names).
 * Left alone, the game draws its own.
 */
public final class IonSidebar {

    /** Vanilla's order: the highest score at the top, equal scores by name. */
    private static final Comparator<PlayerScoreEntry> ORDER = Comparator.comparing(PlayerScoreEntry::value).reversed()
            .thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER);

    private static HudDrag.Box drawn;

    private IonSidebar() {
    }

    /** Whether this mod draws the sidebar: it is customised, or the layout editor needs to know where it is. */
    public static boolean custom() {
        return HudLayout.placed(HudWidget.SIDEBAR) || HudLayout.scale(HudWidget.SIDEBAR) != 1.0F || IonSettings.sidebarMirrored()
                || IonSettings.hideScoreNumbers() || Minecraft.getInstance().screen instanceof HudEditorScreen;
    }

    /** The objective's lines as vanilla picks them: not hidden, the top fifteen, in the format the server set. */
    public static void draw(GuiGraphics graphics, Objective objective) {
        Scoreboard scoreboard = objective.getScoreboard();
        NumberFormat format = objective.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT);
        List<Component> names = new ArrayList<>();
        List<Component> values = new ArrayList<>();
        scoreboard.listPlayerScores(objective).stream().filter(entry -> !entry.isHidden()).sorted(ORDER).limit(15L).forEach(entry -> {
            PlayerTeam team = scoreboard.getPlayersTeam(entry.owner());
            names.add(PlayerTeam.formatNameForTeam(team, entry.ownerName()));
            values.add(entry.formatValue(format));
        });
        drawn = draw(graphics, objective.getDisplayName(), names, values);
    }

    /** Where the sidebar was drawn since the last call, or null: the layout editor's handle on it. */
    static HudDrag.Box takeDrawn() {
        HudDrag.Box box = drawn;
        drawn = null;
        return box;
    }

    /** A stand-in for the editor while the server shows no sidebar. */
    static HudDrag.Box drawSample(GuiGraphics graphics) {
        List<Component> names = new ArrayList<>();
        List<Component> values = new ArrayList<>();
        String[] sample = {"Kills", "Deaths", "Coins"};
        for (int i = 0; i < sample.length; i++) {
            names.add(Component.literal(sample[i]));
            values.add(StyledFormat.SIDEBAR_DEFAULT.format(sample.length - i));
        }
        return draw(graphics, Component.literal("Sidebar"), names, values);
    }

    private static HudDrag.Box draw(GuiGraphics graphics, Component title, List<Component> names, List<Component> values) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        boolean numbers = !IonSettings.hideScoreNumbers();
        boolean mirrored = IonSettings.sidebarMirrored();
        int[] nameWidths = new int[names.size()];
        int[] scoreWidths = new int[names.size()];
        for (int i = 0; i < nameWidths.length; i++) {
            nameWidths[i] = font.width(names.get(i));
            scoreWidths[i] = numbers ? font.width(values.get(i)) : 0;
        }
        int titleWidth = font.width(title);
        SidebarLayout layout = new SidebarLayout(titleWidth, nameWidths, scoreWidths, font.width(": "));
        int screenWidth = graphics.guiWidth();
        int screenHeight = graphics.guiHeight();
        HudDrag.Box box = new HudLayout.Placer(screenWidth, screenHeight).box(HudWidget.SIDEBAR, layout.width, layout.height,
                layout.homeX(screenWidth), layout.homeY(screenHeight));
        IonHud.begin(graphics, box);
        int x = 0;
        int y = 0;
        graphics.drawManaged(() -> {
            graphics.fill(x, y, x + layout.width, layout.titleBottom(y), mc.options.getBackgroundColor(0.4F));
            graphics.fill(x, layout.titleBottom(y), x + layout.width, y + layout.height, mc.options.getBackgroundColor(0.3F));
            graphics.drawString(font, title, layout.titleX(x, titleWidth), layout.titleY(y), -1, false);
            for (int i = 0; i < nameWidths.length; i++) {
                int lineY = layout.lineY(y, i);
                graphics.drawString(font, names.get(i), layout.nameX(x, nameWidths[i], mirrored), lineY, -1, false);
                if (scoreWidths[i] > 0) {
                    graphics.drawString(font, values.get(i), layout.scoreX(x, scoreWidths[i], mirrored), lineY, -1, false);
                }
            }
        });
        graphics.pose().popPose();
        return box;
    }
}
