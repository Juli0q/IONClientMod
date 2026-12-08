package de.ionnetwork.client.feedback;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Writing a feedback comment: what it is about (each pick with ✕), the text, the screenshot
 * switch, "Pick more" back in the screen it came from, and for a chat line "Edit wording": how
 * the line should read in English and in German (the game does not change; a developer applies
 * it to the language files). Same layout and words as the 1.8.9 composer.
 */
public class FeedbackScreen extends Screen {

    /** "Pick more" in the world: {@link FeedbackClient} goes back to aiming once the screen is closed. */
    public static volatile boolean aimRequested;

    private final Screen parent;
    private final Feedback.Draft draft;
    private EditBox text;
    private EditBox english;
    private EditBox german;
    private String englishText;
    private String germanText;
    private Button send;
    private boolean withShot = true;
    private boolean wording;
    private boolean sending;
    private String status = "";

    /** {@code parent}: the screen the picks came from (back to it after), null in the world. */
    public FeedbackScreen(Screen parent, Feedback.Draft draft) {
        super(Component.literal("Beta feedback"));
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
    protected void init() {
        FeedbackClient.endAiming();
        int w = fieldWidth();
        int left = (width - w) / 2;
        int y = 40;
        List<FeedbackTarget> targets = draft.targets;
        for (int i = 0; i < Math.min(targets.size(), 6); i++) {
            int index = i;
            addRenderableWidget(Button.builder(Component.literal("x"), b -> remove(index))
                    .bounds(left + w - 14, y + i * 11 - 1, 14, 10).build());
        }
        y += Math.max(1, Math.min(targets.size(), 6)) * 11 + 2;
        // What cannot be clicked: the held item in the world, and the HUD texts showing at F7 (one wrapping row).
        int bx = left;
        boolean row = false;
        if (parent == null && FeedbackGame.held() != null) {
            addRenderableWidget(Button.builder(Component.literal("+ Held item"), b -> {
                FeedbackTarget item = FeedbackGame.held();
                if (item != null) {
                    draft.toggle(item);
                    rebuildWidgets();
                }
            }).bounds(bx, y, 80, 14).build());
            bx += 84;
            row = true;
        }
        for (FeedbackTarget hud : draft.hud) {
            if (draft.picked(hud)) {
                continue;
            }
            String label = "+ " + hud.label.replaceFirst(" \".*$", "");
            int bw = font.width(label) + 12;
            if (bx + bw > left + w) {
                bx = left;
                y += 16;
            }
            addRenderableWidget(Button.builder(Component.literal(label), b -> {
                draft.toggle(hud);
                rebuildWidgets();
            }).bounds(bx, y, bw, 14).build());
            bx += bw + 4;
            row = true;
        }
        if (row) {
            y += 16;
        }
        y += 6;
        text = new EditBox(font, left, y, w, 20, Component.literal("What should change?"));
        text.setMaxLength(1000);
        text.setValue(draft.text);
        text.setHint(Component.literal("What should change?").withStyle(ChatFormatting.DARK_GRAY));
        text.setResponder(value -> {
            draft.text = value;
            updateSend();
        });
        addRenderableWidget(text);
        setInitialFocus(text);
        y += 26;
        FeedbackTarget line = draft.wordingLine();
        english = null;
        german = null;
        if (wording && line != null) {
            if (englishText == null) {
                englishText = line.plainText == null ? "" : line.plainText;
                germanText = englishText;
            }
            english = new EditBox(font, left + 24, y, w - 24, 18, Component.literal("English"));
            english.setMaxLength(1000);
            english.setValue(englishText);
            english.setResponder(value -> englishText = value);
            german = new EditBox(font, left + 24, y + 22, w - 24, 18, Component.literal("German"));
            german.setMaxLength(1000);
            german.setValue(germanText);
            german.setResponder(value -> germanText = value);
            addRenderableWidget(english);
            addRenderableWidget(german);
            y += 48;
        }
        int third = (w - 8) / 3;
        addRenderableWidget(Button.builder(shotLabel(), b -> {
            withShot = !withShot;
            b.setMessage(shotLabel());
        }).bounds(left, y, third, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Pick more"), b -> {
            if (parent == null) {
                aimRequested = true; // the crosshair picks in the world
            } else {
                Feedback.startPicking();
            }
            minecraft.setScreen(parent);
        }).bounds(left + third + 4, y, third, 20).build());
        Button edit = addRenderableWidget(Button.builder(Component.literal(wording ? "No wording edit" : "Edit wording"), b -> {
            wording = !wording;
            rebuildWidgets();
        }).bounds(left + 2 * (third + 4), y, w - 2 * (third + 4), 20).build());
        edit.active = line != null;
        y += 28;
        int half = (w - 4) / 2;
        addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> cancel()).bounds(left, y, half, 20).build());
        send = addRenderableWidget(Button.builder(Component.literal("Send"), b -> send()).bounds(left + half + 4, y, w - half - 4, 20).build());
        addRenderableWidget(Button.builder(Component.literal("All feedback..."), b -> minecraft.setScreen(new FeedbackListScreen(this)))
                .bounds(width - 104, 6, 98, 20).build());
        updateSend();
    }

    private Component shotLabel() {
        return Component.literal("Screenshot: " + (withShot ? "ON" : "OFF"));
    }

    private boolean canSend() {
        return !sending && (wording || !text.getValue().trim().isEmpty());
    }

    private void updateSend() {
        if (send != null && text != null) {
            send.active = canSend();
        }
    }

    private void remove(int index) {
        if (!sending && index < draft.targets.size()) {
            draft.targets.remove(index);
            rebuildWidgets();
        }
    }

    private void cancel() {
        Feedback.discard();
        minecraft.setScreen(parent);
    }

    private void send() {
        if (!canSend()) {
            return;
        }
        sending = true;
        status = "Sending...";
        updateSend();
        String[] words = wording && english != null ? new String[]{english.getValue(), german.getValue()} : null;
        Feedback.send(draft, text.getValue(), withShot, words, error -> minecraft.execute(() -> {
            sending = false;
            if (error == null) {
                Feedback.stopPicking();
                if (minecraft.screen == this) {
                    minecraft.setScreen(parent);
                }
            } else {
                status = "§c" + error;
                updateSend();
            }
        }));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            cancel();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            send();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_TAB && english != null) {
            EditBox[] order = {text, english, german};
            for (int i = 0; i < order.length; i++) {
                if (getFocused() == order[i]) {
                    setFocused(order[(i + 1) % order.length]);
                    return true;
                }
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int w = fieldWidth();
        int left = (width - w) / 2;
        graphics.drawCenteredString(font, "§lBeta feedback", width / 2, 12, 0xFFFFFF);
        graphics.drawCenteredString(font, "§7Tell us what to change. Your name, what you picked and a screenshot go with it.", width / 2, 24, 0xFFFFFF);
        int y = 40;
        if (draft.targets.isEmpty()) {
            graphics.drawString(font, "§8About: the whole view", left, y, 0xFFFFFF);
        }
        for (int i = 0; i < Math.min(draft.targets.size(), 6); i++) {
            String label = (i + 1) + ". " + draft.targets.get(i).label;
            graphics.drawString(font, font.plainSubstrByWidth(label, w - 20), left, y + i * 11, 0xF5C542);
        }
        if (draft.targets.size() > 6) {
            graphics.drawString(font, "§7+" + (draft.targets.size() - 6) + " more", left + w - 60, y + 66, 0xFFFFFF);
        }
        if (english != null) {
            graphics.drawString(font, "EN", left, english.getY() + 5, 0xAAAAAA);
            graphics.drawString(font, "DE", left, german.getY() + 5, 0xAAAAAA);
        }
        String shot = !withShot ? "" : draft.screenshot != null ? "§7Screenshot ready" : draft.screenshotFailed ? "§cNo screenshot" : "§7Screenshot...";
        graphics.drawString(font, shot, left, height - 14, 0xFFFFFF);
        graphics.drawCenteredString(font, status, width / 2, height - 28, 0xFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
