package de.ionnetwork.client.feedback;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Everyone's in-game feedback, newest first: who, when, what about, its state. A row opens it
 * with its replies, a reply field and Done / Reopen. "New feedback" closes the menus and starts a
 * comment about what is under the crosshair.
 */
public class FeedbackListScreen extends GuiScreen {

    private static final int BACK = 1;
    private static final int NEW = 2;
    private static final int REPLY = 3;
    private static final int DONE = 4;
    private static final int ROW_HEIGHT = 22;

    /** Set by "New feedback"; the Forge handler opens the composer once the menus are closed. */
    public static volatile boolean newRequested;

    private final GuiScreen parent;
    private JsonObject open;
    private GuiTextField reply;
    private int scroll;
    private String status = "";

    /** The comment to open once the list has it (F7 on a marked thing), or 0. */
    private long pendingOpen;

    public FeedbackListScreen(GuiScreen parent) {
        this.parent = parent;
    }

    /** Opens straight on comment {@code id}. */
    public FeedbackListScreen(GuiScreen parent, long id) {
        this.parent = parent;
        this.pendingOpen = id;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();
        int w = Math.min(420, width - 20);
        int left = (width - w) / 2;
        if (open == null) {
            Feedback.refreshList();
            buttonList.add(new GuiButton(BACK, left, height - 26, 100, 20, "Back"));
            GuiButton start = new GuiButton(NEW, left + w - 120, height - 26, 120, 20, "New feedback");
            start.enabled = mc.theWorld != null;
            buttonList.add(start);
            reply = null;
        } else {
            reply = new GuiTextField(0, fontRendererObj, left, height - 52, w, 20);
            reply.setMaxStringLength(1000);
            reply.setFocused(true);
            buttonList.add(new GuiButton(BACK, left, height - 26, 80, 20, "Back"));
            buttonList.add(new GuiButton(DONE, left + 84, height - 26, 100, 20, "open".equals(Feedback.str(open, "status")) ? "Mark done" : "Reopen"));
            buttonList.add(new GuiButton(REPLY, left + w - 100, height - 26, 100, 20, "Reply"));
        }
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        switch (button.id) {
            case BACK:
                if (open != null) {
                    open = null;
                    initGui();
                } else {
                    mc.displayGuiScreen(parent);
                }
                break;
            case NEW:
                newRequested = true;
                mc.displayGuiScreen(null);
                break;
            case REPLY:
                if (reply != null && !reply.getText().trim().isEmpty()) {
                    long id = open.get("id").getAsLong();
                    status = "Sending...";
                    Feedback.reply(id, reply.getText().trim(), error -> Minecraft.getMinecraft().addScheduledTask(() -> afterAction(id, error)));
                }
                break;
            case DONE:
                long id = open.get("id").getAsLong();
                String next = "open".equals(Feedback.str(open, "status")) ? "done" : "open";
                Feedback.setStatus(id, next, error -> Minecraft.getMinecraft().addScheduledTask(() -> afterAction(id, error)));
                break;
            default:
                break;
        }
    }

    private void afterAction(long id, String error) {
        status = error == null ? "" : "§c" + error;
        for (JsonObject row : Feedback.recent()) {
            if (row.get("id").getAsLong() == id) {
                open = row;
            }
        }
        if (error == null && open != null) {
            initGui();
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            actionPerformed(new GuiButton(BACK, 0, 0, ""));
            return;
        }
        if (reply != null) {
            if (keyCode == Keyboard.KEY_RETURN) {
                actionPerformed(new GuiButton(REPLY, 0, 0, ""));
                return;
            }
            reply.textboxKeyTyped(typedChar, keyCode);
        }
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && open == null) {
            scroll = Math.max(0, scroll + (wheel > 0 ? -1 : 1));
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (reply != null) {
            reply.mouseClicked(mouseX, mouseY, mouseButton);
            return;
        }
        int w = Math.min(420, width - 20);
        int left = (width - w) / 2;
        if (mouseX < left || mouseX > left + w || mouseY < 34) {
            return;
        }
        int index = (mouseY - 34) / ROW_HEIGHT + scroll;
        List<JsonObject> rows = Feedback.recent();
        if (index >= 0 && index < rows.size() && mouseY < height - 32) {
            open = rows.get(index);
            initGui();
        }
    }

    @Override
    public void updateScreen() {
        if (reply != null) {
            reply.updateCursorCounter();
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int w = Math.min(420, width - 20);
        int left = (width - w) / 2;
        drawCenteredString(fontRendererObj, "§lBeta feedback", width / 2, 10, 0xFFFFFF);
        if (open == null && pendingOpen > 0) {
            for (JsonObject row : Feedback.recent()) {
                if (row.get("id").getAsLong() == pendingOpen) {
                    pendingOpen = 0;
                    open = row;
                    initGui();
                    break;
                }
            }
        }
        if (open == null) {
            drawList(left, w, mouseX, mouseY);
        } else {
            drawOpen(left, w);
            reply.drawTextBox();
        }
        drawCenteredString(fontRendererObj, status, width / 2, 22, 0xFFFFFF);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawList(int left, int w, int mouseX, int mouseY) {
        List<JsonObject> rows = Feedback.recent();
        if (rows.isEmpty()) {
            String error = Feedback.listError();
            drawCenteredString(fontRendererObj, error != null ? "§c" + error : "§7No feedback yet, or still loading.", width / 2, 50, 0xFFFFFF);
            return;
        }
        int y = 34;
        long now = System.currentTimeMillis();
        for (int i = scroll; i < rows.size() && y + ROW_HEIGHT < height - 32; i++, y += ROW_HEIGHT) {
            JsonObject row = rows.get(i);
            if (mouseX >= left && mouseX <= left + w && mouseY >= y && mouseY < y + ROW_HEIGHT) {
                drawRect(left - 2, y - 1, left + w + 2, y + ROW_HEIGHT - 2, 0x30FFFFFF);
            }
            String state = Feedback.str(row, "status");
            String color = "open".equals(state) ? "§e" : "done".equals(state) ? "§a" : "§7";
            String head = color + "#" + row.get("id").getAsLong() + " " + state + "§7  " + Feedback.str(row, "authorName") + " · " + age(row, now)
                    + " · " + about(row);
            fontRendererObj.drawString(fontRendererObj.trimStringToWidth(head, w), left, y, 0xFFFFFF);
            fontRendererObj.drawString(fontRendererObj.trimStringToWidth(FeedbackText.plain(Feedback.str(row, "body")), w), left, y + 10, 0xDDDDDD);
        }
    }

    private void drawOpen(int left, int w) {
        long now = System.currentTimeMillis();
        int y = 34;
        String state = Feedback.str(open, "status");
        fontRendererObj.drawString("#" + open.get("id").getAsLong() + " · " + Feedback.str(open, "authorName") + " · " + age(open, now) + " · " + state, left, y, 0xAAAAAA);
        y += 12;
        List<String> lines = new ArrayList<>(fontRendererObj.listFormattedStringToWidth(Feedback.str(open, "body"), w));
        lines.add("§7About: " + about(open));
        JsonElement translations = open.get("translations");
        if (translations != null && translations.isJsonObject()) {
            lines.add("§7Was: §f" + Feedback.str(open, "original"));
            lines.add("§7EN: §f" + Feedback.str(translations.getAsJsonObject(), "en"));
            lines.add("§7DE: §f" + Feedback.str(translations.getAsJsonObject(), "de"));
        }
        String resolution = Feedback.str(open, "resolution");
        if (!resolution.isEmpty()) {
            lines.add("§a" + resolution);
        }
        JsonArray replies = open.getAsJsonArray("replies");
        if (replies != null) {
            for (JsonElement r : replies) {
                JsonObject reply = r.getAsJsonObject();
                lines.add("");
                lines.add((reply.has("dev") ? "§b" : "§f") + Feedback.str(reply, "name") + "§7:");
                lines.addAll(fontRendererObj.listFormattedStringToWidth(Feedback.str(reply, "body"), w));
            }
        }
        int max = (height - 60 - y) / 10;
        int start = Math.max(0, lines.size() - max);
        for (int i = start; i < lines.size(); i++, y += 10) {
            fontRendererObj.drawString(lines.get(i), left, y, 0xFFFFFF);
        }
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
    public boolean doesGuiPauseGame() {
        return false;
    }
}
