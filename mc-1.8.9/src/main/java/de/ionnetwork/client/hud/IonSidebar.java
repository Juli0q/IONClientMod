package de.ionnetwork.client.hud;

import de.ionnetwork.client.IonSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.EnumChatFormatting;

import java.util.ArrayList;
import java.util.List;

/**
 * The sidebar, drawn by this mod instead of the game once the player has moved it, resized it, mirrored it or
 * switched its numbers off. It is vanilla's sidebar to the pixel ({@link SidebarLayout}), only
 * somewhere else, larger or smaller, the other way round, or without the scores (and then as narrow as its names).
 * Left alone, the game draws its own.
 */
public final class IonSidebar {

    private static final int TITLE_FILL = 0x60000000;
    private static final int BODY_FILL = 0x50000000;
    /** Vanilla's sidebar text colour: white, at an alpha the font renderer reads as opaque. */
    private static final int TEXT = 0x20FFFFFF;

    private static HudDrag.Box drawn;

    private IonSidebar() {
    }

    /** Whether this mod draws the sidebar: it is customised, or the layout editor needs to know where it is. */
    public static boolean custom() {
        return HudLayout.placed(HudWidget.SIDEBAR) || HudLayout.scale(HudWidget.SIDEBAR) != 1.0F || IonSettings.sidebarMirrored()
                || IonSettings.hideScoreNumbers() || Minecraft.getMinecraft().currentScreen instanceof HudEditorScreen;
    }

    /** The objective's lines as vanilla picks them: named, not hidden with "#", the top fifteen. */
    public static void draw(ScoreObjective objective, int screenWidth, int screenHeight) {
        Scoreboard scoreboard = objective.getScoreboard();
        List<Score> scores = new ArrayList<>();
        for (Score score : scoreboard.getSortedScores(objective)) {
            if (score.getPlayerName() != null && !score.getPlayerName().startsWith("#")) {
                scores.add(score);
            }
        }
        // Sorted lowest first; the sidebar shows the highest at the top.
        int from = Math.max(0, scores.size() - 15);
        List<String> names = new ArrayList<>();
        List<String> values = new ArrayList<>();
        for (int i = scores.size() - 1; i >= from; i--) {
            Score score = scores.get(i);
            ScorePlayerTeam team = scoreboard.getPlayersTeam(score.getPlayerName());
            names.add(ScorePlayerTeam.formatPlayerName(team, score.getPlayerName()));
            values.add(EnumChatFormatting.RED + "" + score.getScorePoints());
        }
        drawn = draw(objective.getDisplayName(), names, values, screenWidth, screenHeight);
    }

    /** Where the sidebar was drawn since the last call, or null: the layout editor's handle on it. */
    static HudDrag.Box takeDrawn() {
        HudDrag.Box box = drawn;
        drawn = null;
        return box;
    }

    /** A stand-in for the editor while the server shows no sidebar. */
    static HudDrag.Box drawSample(int screenWidth, int screenHeight) {
        List<String> names = new ArrayList<>();
        List<String> values = new ArrayList<>();
        String[] sample = {"Kills", "Deaths", "Coins"};
        for (int i = 0; i < sample.length; i++) {
            names.add(sample[i]);
            values.add(EnumChatFormatting.RED + "" + (sample.length - i));
        }
        return draw("Sidebar", names, values, screenWidth, screenHeight);
    }

    private static HudDrag.Box draw(String title, List<String> names, List<String> values, int screenWidth, int screenHeight) {
        FontRenderer font = Minecraft.getMinecraft().fontRendererObj;
        boolean numbers = !IonSettings.hideScoreNumbers();
        boolean mirrored = IonSettings.sidebarMirrored();
        int[] nameWidths = new int[names.size()];
        int[] scoreWidths = new int[names.size()];
        for (int i = 0; i < nameWidths.length; i++) {
            nameWidths[i] = font.getStringWidth(names.get(i));
            scoreWidths[i] = numbers ? font.getStringWidth(values.get(i)) : 0;
        }
        int titleWidth = font.getStringWidth(title);
        SidebarLayout layout = new SidebarLayout(titleWidth, nameWidths, scoreWidths, font.getStringWidth(": "));
        HudDrag.Box box = new HudLayout.Placer(screenWidth, screenHeight).box(HudWidget.SIDEBAR, layout.width, layout.height,
                layout.homeX(screenWidth), layout.homeY(screenHeight));
        IonHud.begin(box);
        int x = 0;
        int y = 0;
        Gui.drawRect(x, y, x + layout.width, layout.titleBottom(y), TITLE_FILL);
        Gui.drawRect(x, layout.titleBottom(y), x + layout.width, y + layout.height, BODY_FILL);
        font.drawString(title, layout.titleX(x, titleWidth), layout.titleY(y), TEXT);
        for (int i = 0; i < nameWidths.length; i++) {
            int lineY = layout.lineY(y, i);
            font.drawString(names.get(i), layout.nameX(x, nameWidths[i], mirrored), lineY, TEXT);
            if (numbers) {
                font.drawString(values.get(i), layout.scoreX(x, scoreWidths[i], mirrored), lineY, TEXT);
            }
        }
        GlStateManager.popMatrix();
        return box;
    }
}
