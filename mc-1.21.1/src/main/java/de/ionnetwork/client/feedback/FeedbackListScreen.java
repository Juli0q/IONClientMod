package de.ionnetwork.client.feedback;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Everyone's in-game feedback, newest first: who, when, what about, its state. A row opens it
 * with its replies, a reply field and Done / Reopen. "New feedback" closes the menus and starts a
 * comment about what is under the crosshair. Same layout and words as the 1.8.9 list.
 */
public class FeedbackListScreen extends Screen {

    private static final int ROW_HEIGHT = 22;

    /** Set by "New feedback"; {@link FeedbackClient} opens the composer once the menus are closed. */
    public static volatile boolean newRequested;

    private final Screen parent;
    private JsonObject open;
    private EditBox reply;
    private int scroll;
    private String status = "";

    /** The comment to open once the list has it (F7 on a marked thing), or 0. */
    private long pendingOpen;

    public FeedbackListScreen(Screen parent) {
        super(Component.literal("Beta feedback"));
        this.parent = parent;
    }

    /** Opens straight on comment {@code id}. */
    public FeedbackListScreen(Screen parent, long id) {
        this(parent);
        this.pendingOpen = id;
    }

    private int listWidth() {
        return Math.min(420, width - 20);
    }

    @Override
    protected void init() {
        int w = listWidth();
        int left = (width - w) / 2;
        if (open == null) {
            Feedback.refreshList();
            reply = null;
            addRenderableWidget(Button.builder(Component.literal("Back"), b -> back()).bounds(left, height - 26, 100, 20).build());
            Button start = addRenderableWidget(Button.builder(Component.literal("New feedback"), b -> {
                newRequested = true;
                minecraft.setScreen(null);
            }).bounds(left + w - 120, height - 26, 120, 20).build());
            start.active = minecraft.level != null;
        } else {
            reply = new EditBox(font, left, height - 52, w, 20, Component.literal("Reply"));
            reply.setMaxLength(1000);
            addRenderableWidget(reply);
            setInitialFocus(reply);
            addRenderableWidget(Button.builder(Component.literal("Back"), b -> back()).bounds(left, height - 26, 80, 20).build());
            String label = "open".equals(Feedback.str(open, "status")) ? "Mark done" : "Reopen";
            addRenderableWidget(Button.builder(Component.literal(label), b -> toggleDone()).bounds(left + 84, height - 26, 100, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Reply"), b -> sendReply()).bounds(left + w - 100, height - 26, 100, 20).build());
        }
    }

    private void back() {
        if (open != null) {
            open = null;
            rebuildWidgets();
        } else {
            minecraft.setScreen(parent);
        }
    }

    private void sendReply() {
        if (reply == null || reply.getValue().trim().isEmpty()) {
            return;
        }
        long id = open.get("id").getAsLong();
        status = "Sending...";
        Feedback.reply(id, reply.getValue().trim(), error -> minecraft.execute(() -> afterAction(id, error)));
    }

    private void toggleDone() {
        long id = open.get("id").getAsLong();
        String next = "open".equals(Feedback.str(open, "status")) ? "done" : "open";
        Feedback.setStatus(id, next, error -> minecraft.execute(() -> afterAction(id, error)));
    }

    private void afterAction(long id, String error) {
        status = error == null ? "" : "§c" + error;
        for (JsonObject row : Feedback.recent()) {
            if (row.get("id").getAsLong() == id) {
                open = row;
            }
        }
        if (error == null && open != null && minecraft.screen == this) {
            rebuildWidgets();
        }
    }

    /** Opens the row at {@code index} of the list (the dev autotest uses it too). */
    public void openRow(int index) {
        List<JsonObject> rows = Feedback.recent();
        if (index >= 0 && index < rows.size()) {
            open = rows.get(index);
            rebuildWidgets();
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            back();
            return true;
        }
        if (reply != null && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)) {
            sendReply();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && open == null) {
            scroll = Math.max(0, scroll + (scrollY > 0 ? -1 : 1));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button) || reply != null) {
            return true;
        }
        int w = listWidth();
        int left = (width - w) / 2;
        if (mouseX < left || mouseX > left + w || mouseY < 34 || mouseY >= height - 32) {
            return false;
        }
        openRow((int) (mouseY - 34) / ROW_HEIGHT + scroll);
        return true;
    }

    @Override
    public void tick() {
        if (open == null && pendingOpen > 0) {
            for (JsonObject row : Feedback.recent()) {
                if (row.get("id").getAsLong() == pendingOpen) {
                    pendingOpen = 0;
                    open = row;
                    rebuildWidgets();
                    break;
                }
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int w = listWidth();
        int left = (width - w) / 2;
        graphics.drawCenteredString(font, "§lBeta feedback", width / 2, 10, 0xFFFFFF);
        if (open == null) {
            drawList(graphics, left, w, mouseX, mouseY);
        } else {
            drawOpen(graphics, left, w);
        }
        graphics.drawCenteredString(font, status, width / 2, 22, 0xFFFFFF);
    }

    private void drawList(GuiGraphics graphics, int left, int w, int mouseX, int mouseY) {
        List<JsonObject> rows = Feedback.recent();
        if (rows.isEmpty()) {
            String error = Feedback.listError();
            graphics.drawCenteredString(font, error != null ? "§c" + error : "§7No feedback yet, or still loading.", width / 2, 50, 0xFFFFFF);
            return;
        }
        int y = 34;
        long now = System.currentTimeMillis();
        for (int i = scroll; i < rows.size() && y + ROW_HEIGHT < height - 32; i++, y += ROW_HEIGHT) {
            JsonObject row = rows.get(i);
            if (mouseX >= left && mouseX <= left + w && mouseY >= y && mouseY < y + ROW_HEIGHT) {
                graphics.fill(left - 2, y - 1, left + w + 2, y + ROW_HEIGHT - 2, 0x30FFFFFF);
            }
            String state = Feedback.str(row, "status");
            String color = "open".equals(state) ? "§e" : "done".equals(state) ? "§a" : "§7";
            String head = color + "#" + row.get("id").getAsLong() + " " + state + "§7  " + Feedback.str(row, "authorName") + " · " + age(row, now)
                    + " · " + about(row);
            graphics.drawString(font, font.plainSubstrByWidth(head, w), left, y, 0xFFFFFF);
            graphics.drawString(font, font.plainSubstrByWidth(FeedbackText.plain(Feedback.str(row, "body")), w), left, y + 10, 0xDDDDDD);
        }
    }

    private void drawOpen(GuiGraphics graphics, int left, int w) {
        long now = System.currentTimeMillis();
        int y = 34;
        String state = Feedback.str(open, "status");
        graphics.drawString(font, "#" + open.get("id").getAsLong() + " · " + Feedback.str(open, "authorName") + " · " + age(open, now) + " · " + state,
                left, y, 0xAAAAAA);
        y += 12;
        List<FormattedCharSequence> lines = new ArrayList<>(wrap(Feedback.str(open, "body"), w));
        lines.add(line("§7About: " + about(open)));
        JsonElement translations = open.get("translations");
        if (translations != null && translations.isJsonObject()) {
            lines.add(line("§7Was: §f" + Feedback.str(open, "original")));
            lines.add(line("§7EN: §f" + Feedback.str(translations.getAsJsonObject(), "en")));
            lines.add(line("§7DE: §f" + Feedback.str(translations.getAsJsonObject(), "de")));
        }
        String resolution = Feedback.str(open, "resolution");
        if (!resolution.isEmpty()) {
            lines.add(line("§a" + resolution));
        }
        JsonArray replies = open.getAsJsonArray("replies");
        if (replies != null) {
            for (JsonElement r : replies) {
                JsonObject one = r.getAsJsonObject();
                lines.add(FormattedCharSequence.EMPTY);
                lines.add(line((one.has("dev") ? "§b" : "§f") + Feedback.str(one, "name") + "§7:"));
                lines.addAll(wrap(Feedback.str(one, "body"), w));
            }
        }
        int max = (height - 60 - y) / 10;
        int start = Math.max(0, lines.size() - max);
        for (int i = start; i < lines.size(); i++, y += 10) {
            graphics.drawString(font, lines.get(i), left, y, 0xFFFFFF);
        }
    }

    private static FormattedCharSequence line(String text) {
        return Component.literal(text).getVisualOrderText();
    }

    private List<FormattedCharSequence> wrap(String text, int w) {
        return font.split(Component.literal(text), w);
    }

    private static String about(JsonObject row) {
        JsonArray targets = row.getAsJsonArray("targets");
        if (targets == null || targets.size() == 0) {
            return "the view";
        }
        JsonObject first = targets.get(0).getAsJsonObject().getAsJsonObject("anchor");
        String label = first == null ? "" : Feedback.str(first, "label");
        return FeedbackText.clip(label, 50) + (targets.size() > 1 ? " +" + (targets.size() - 1) : "");
    }

    private static String age(JsonObject row, long now) {
        try {
            return FeedbackText.age(now - Instant.parse(Feedback.str(row, "createdAt")).toEpochMilli());
        } catch (RuntimeException e) {
            return "";
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
