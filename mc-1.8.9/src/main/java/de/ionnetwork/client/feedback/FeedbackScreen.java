package de.ionnetwork.client.feedback;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;

import java.util.List;

/**
 * Writing a feedback comment: what it is about (each pick with ✕), the text, the screenshot
 * switch, "Pick more" back in the screen it came from, and for a chat line "Edit wording": how
 * the line should read in English and in German (the game does not change; a developer applies
 * it to the language files).
 */
public class FeedbackScreen extends GuiScreen {

    private static final int SEND = 1;
    private static final int CANCEL = 2;
    private static final int SHOT = 3;
    private static final int PICK = 4;
    private static final int WORDING = 5;
    private static final int LIST = 6;
    private static final int HELD = 7;
    private static final int REMOVE = 100;
    private static final int HUD = 200;

    /** "Pick more" in the world: the Forge handler goes back to aiming once the screen is closed. */
    public static volatile boolean aimRequested;

    private final GuiScreen parent;
    private final Feedback.Draft draft;
    private GuiTextField text;
    private GuiTextField english;
    private GuiTextField german;
    private boolean withShot = true;
    private boolean wording;
    private boolean sending;
    private String status = "";

    /** {@code parent}: the screen the picks came from (back to it after), null in the world. */
    public FeedbackScreen(GuiScreen parent, Feedback.Draft draft) {
        this.parent = parent;
        this.draft = draft;
    }

    /** Opens with the wording fields out (the dev autotest). */
    public FeedbackScreen withWording() {
        wording = true;
        return this;
    }

    private int fieldWidth() {
        return Math.min(360, width - 40);
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();
        int w = fieldWidth();
        int left = (width - w) / 2;
        int y = 40;
        List<FeedbackTarget> targets = draft.targets;
        for (int i = 0; i < Math.min(targets.size(), 6); i++) {
            buttonList.add(new GuiButton(REMOVE + i, left + w - 14, y + i * 11 - 1, 14, 10, "x"));
        }
        y += Math.max(1, Math.min(targets.size(), 6)) * 11 + 2;
        // What cannot be clicked: the held item in the world, and the HUD texts showing at F7.
        int bx = left;
        boolean row = false;
        if (parent == null && FeedbackGame.held() != null) {
            buttonList.add(new GuiButton(HELD, bx, y, 80, 14, "+ Held item"));
            bx += 84;
            row = true;
        }
        for (int i = 0; i < draft.hud.size(); i++) {
            FeedbackTarget hud = draft.hud.get(i);
            if (draft.picked(hud)) {
                continue;
            }
            String label = "+ " + hud.label.replaceFirst(" \".*$", "");
            int bw = fontRendererObj.getStringWidth(label) + 12;
            if (bx + bw > left + w) {
                bx = left;
                y += 16;
            }
            buttonList.add(new GuiButton(HUD + i, bx, y, bw, 14, label));
            bx += bw + 4;
            row = true;
        }
        if (row) {
            y += 16;
        }
        y += 6;
        String keep = text == null ? draft.text : text.getText();
        text = new GuiTextField(0, fontRendererObj, left, y, w, 20);
        text.setMaxStringLength(1000);
        text.setText(keep);
        text.setFocused(true);
        y += 26;
        FeedbackTarget line = draft.chatLine();
        if (wording && line != null) {
            String en = english == null ? line.plainText : english.getText();
            String de = german == null ? line.plainText : german.getText();
            english = new GuiTextField(1, fontRendererObj, left + 24, y, w - 24, 18);
            english.setMaxStringLength(1000);
            english.setText(en == null ? "" : en);
            german = new GuiTextField(2, fontRendererObj, left + 24, y + 22, w - 24, 18);
            german.setMaxStringLength(1000);
            german.setText(de == null ? "" : de);
            y += 48;
        }
        int third = (w - 8) / 3;
        buttonList.add(new GuiButton(SHOT, left, y, third, 20, shotLabel()));
        buttonList.add(new GuiButton(PICK, left + third + 4, y, third, 20, "Pick more"));

        GuiButton edit = new GuiButton(WORDING, left + 2 * (third + 4), y, w - 2 * (third + 4), 20, wording ? "No wording edit" : "Edit wording");
        edit.enabled = line != null;
        buttonList.add(edit);
        y += 28;
        int half = (w - 4) / 2;
        buttonList.add(new GuiButton(CANCEL, left, y, half, 20, "Cancel"));
        buttonList.add(new GuiButton(SEND, left + half + 4, y, w - half - 4, 20, "Send"));
        buttonList.add(new GuiButton(LIST, width - 104, 6, 98, 20, "All feedback..."));
        updateSend();
    }

    private String shotLabel() {
        return "Screenshot: " + (withShot ? "ON" : "OFF");
    }

    private void updateSend() {
        for (GuiButton b : buttonList) {
            if (b.id == SEND) {
                boolean hasText = text != null && !text.getText().trim().isEmpty();
                b.enabled = !sending && (hasText || wording);
            }
        }
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (sending) {
            return;
        }
        if (button.id >= HUD) {
            int index = button.id - HUD;
            if (index < draft.hud.size()) {
                draft.text = text.getText();
                draft.toggle(draft.hud.get(index));
                initGui();
            }
            return;
        }
        if (button.id >= REMOVE) {
            int index = button.id - REMOVE;
            if (index < draft.targets.size()) {
                draft.targets.remove(index);
                initGui();
            }
            return;
        }
        switch (button.id) {
            case SEND:
                send();
                break;
            case CANCEL:
                Feedback.discard();
                mc.displayGuiScreen(parent);
                break;
            case SHOT:
                withShot = !withShot;
                button.displayString = shotLabel();
                break;
            case PICK:
                draft.text = text.getText();
                if (parent == null) {
                    aimRequested = true; // the crosshair picks in the world
                } else {
                    Feedback.startPicking();
                }
                mc.displayGuiScreen(parent);
                break;
            case HELD:
                FeedbackTarget held = FeedbackGame.held();
                if (held != null) {
                    draft.toggle(held);
                    initGui();
                }
                break;
            case WORDING:
                wording = !wording;
                initGui();
                break;
            case LIST:
                mc.displayGuiScreen(new FeedbackListScreen(this));
                break;
            default:
                break;
        }
    }

    private void send() {
        sending = true;
        status = "Sending...";
        updateSend();
        String[] words = wording && english != null ? new String[]{english.getText(), german.getText()} : null;
        Feedback.send(draft, text.getText(), withShot, words, error -> Minecraft.getMinecraft().addScheduledTask(() -> {
            sending = false;
            if (error == null) {
                Feedback.stopPicking();
                if (mc.currentScreen == this) {
                    mc.displayGuiScreen(parent);
                }
            } else {
                status = "§c" + error;
                updateSend();
            }
        }));
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            Feedback.discard();
            mc.displayGuiScreen(parent);
            return;
        }
        if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            if (!sending && (wording || !text.getText().trim().isEmpty())) {
                send();
            }
            return;
        }
        if (keyCode == Keyboard.KEY_TAB && english != null) {
            GuiTextField[] order = {text, english, german};
            for (int i = 0; i < order.length; i++) {
                if (order[i].isFocused()) {
                    order[i].setFocused(false);
                    order[(i + 1) % order.length].setFocused(true);
                    return;
                }
            }
        }
        text.textboxKeyTyped(typedChar, keyCode);
        if (english != null) {
            english.textboxKeyTyped(typedChar, keyCode);
            german.textboxKeyTyped(typedChar, keyCode);
        }
        updateSend();
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        text.mouseClicked(mouseX, mouseY, mouseButton);
        if (english != null) {
            english.mouseClicked(mouseX, mouseY, mouseButton);
            german.mouseClicked(mouseX, mouseY, mouseButton);
        }
    }

    @Override
    public void updateScreen() {
        text.updateCursorCounter();
        if (english != null) {
            english.updateCursorCounter();
            german.updateCursorCounter();
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int w = fieldWidth();
        int left = (width - w) / 2;
        drawCenteredString(fontRendererObj, "§lBeta feedback", width / 2, 12, 0xFFFFFF);
        drawCenteredString(fontRendererObj, "§7Tell us what to change. Your name, what you picked and a screenshot go with it.", width / 2, 24, 0xFFFFFF);
        int y = 40;
        if (draft.targets.isEmpty()) {
            fontRendererObj.drawString("§8About: the whole view", left, y, 0xFFFFFF);
        }
        for (int i = 0; i < Math.min(draft.targets.size(), 6); i++) {
            String label = (i + 1) + ". " + draft.targets.get(i).label;
            fontRendererObj.drawString(fontRendererObj.trimStringToWidth(label, w - 20), left, y + i * 11, 0xF5C542);
        }
        if (draft.targets.size() > 6) {
            fontRendererObj.drawString("§7+" + (draft.targets.size() - 6) + " more", left + w - 60, y + 66, 0xFFFFFF);
        }
        text.drawTextBox();
        if (text.getText().isEmpty() && !text.isFocused()) {
            fontRendererObj.drawString("§8What should change?", text.xPosition + 4, text.yPosition + 6, 0xFFFFFF);
        }
        if (english != null && wording) {
            fontRendererObj.drawString("EN", left, english.yPosition + 5, 0xAAAAAA);
            fontRendererObj.drawString("DE", left, german.yPosition + 5, 0xAAAAAA);
            english.drawTextBox();
            german.drawTextBox();
        }
        String shot = !withShot ? "" : draft.screenshot != null ? "§7Screenshot ready" : draft.screenshotFailed ? "§cNo screenshot" : "§7Screenshot...";
        fontRendererObj.drawString(shot, left, height - 14, 0xFFFFFF);
        drawCenteredString(fontRendererObj, status, width / 2, height - 28, 0xFFFFFF);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
