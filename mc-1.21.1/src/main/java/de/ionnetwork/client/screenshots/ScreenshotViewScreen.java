package de.ionnetwork.client.screenshots;

import de.ionnetwork.client.IonSettingsMenu;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.util.List;

/**
 * One screenshot, as large as the window allows. A strip at the bottom names it (the file and its
 * place in the list, and under that the date, the pixels and the size) and holds the buttons: Copy puts the picture on the
 * clipboard (so does Ctrl+C), Open File hands it to the desktop's image viewer. The arrow keys,
 * the mouse wheel and the two arrow buttons move through the list; a click on the picture hides
 * the strip, and another one brings it back. Same layout and words as the 1.8.9 screen.
 */
public class ScreenshotViewScreen extends Screen {

    private static final int PANEL_HEIGHT = 55;
    private static final int ARROW_WIDTH = 20;
    private static final int GAP = 4;

    private final ScreenshotsScreen list;
    private final ShotTextures textures;
    private final List<Screenshots.Shot> shots;
    private int index;
    /** Whether the strip and its buttons are shown. */
    private boolean panel = true;
    private boolean returning;
    private boolean copying;
    private String status = "";
    private long statusUntil;
    private Button previous;
    private Button next;
    private Button copy;
    /** Wheel movement not yet turned into a whole step (touchpads scroll in small fractions). */
    private double scrollRest;

    ScreenshotViewScreen(ScreenshotsScreen list, ShotTextures textures, List<Screenshots.Shot> shots, int index) {
        super(Component.literal(Screenshots.TITLE));
        this.list = list;
        this.textures = textures;
        this.shots = shots;
        this.index = index;
    }

    @Override
    protected void init() {
        int buttonWidth = Math.max(40, Math.min(98, (width - 16 - 2 * ARROW_WIDTH - 4 * GAP) / 3));
        int x = (width - (2 * ARROW_WIDTH + 3 * buttonWidth + 4 * GAP)) / 2;
        int y = height - 26;
        previous = addRenderableWidget(Button.builder(Component.literal("<"), button -> show(index - 1))
                .bounds(x, y, ARROW_WIDTH, IonSettingsMenu.BUTTON_HEIGHT).build());
        x += ARROW_WIDTH + GAP;
        copy = addRenderableWidget(Button.builder(Component.literal("Copy"), button -> copy())
                .bounds(x, y, buttonWidth, IonSettingsMenu.BUTTON_HEIGHT).build());
        x += buttonWidth + GAP;
        addRenderableWidget(Button.builder(Component.literal("Open File"), button -> Util.getPlatform().openFile(shots.get(index).file))
                .bounds(x, y, buttonWidth, IonSettingsMenu.BUTTON_HEIGHT).build());
        x += buttonWidth + GAP;
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(x, y, buttonWidth, IonSettingsMenu.BUTTON_HEIGHT).build());
        x += buttonWidth + GAP;
        next = addRenderableWidget(Button.builder(Component.literal(">"), button -> show(index + 1))
                .bounds(x, y, ARROW_WIDTH, IonSettingsMenu.BUTTON_HEIGHT).build());
        updateButtons();
    }

    private void updateButtons() {
        if (previous == null) {
            return;
        }
        children().forEach(child -> {
            if (child instanceof Button button) {
                button.visible = panel;
            }
        });
        previous.active = index > 0;
        next.active = index < shots.size() - 1;
        copy.active = !copying;
    }

    /** Back to the list. */
    @Override
    public void onClose() {
        returning = true;
        list.reveal(index);
        minecraft.setScreen(list);
    }

    @Override
    public void removed() {
        if (returning) {
            textures.releaseFull();
        } else {
            // Left some other way than back to the list (the server closed the connection, say).
            textures.close();
        }
    }

    private void show(int target) {
        target = Math.max(0, Math.min(shots.size() - 1, target));
        if (target != index) {
            index = target;
            if (!copying) {
                status = "";
            }
            updateButtons();
        }
    }

    /** Copies the picture off the game thread (a tool or a helper JVM may have to start) and says how it went. */
    public void copy() {
        if (copying) {
            return;
        }
        copying = true;
        say("Copying...", 60_000);
        updateButtons();
        File file = shots.get(index).file;
        boolean wayland = ScreenshotsClient.waylandWindow();
        Thread thread = new Thread(() -> {
            String error = ScreenshotClipboard.copy(file, wayland);
            minecraft.execute(() -> {
                copying = false;
                if (error == null) {
                    say("§aCopied to the clipboard", 3_000);
                } else {
                    say("§cCould not copy: " + error, 8_000);
                }
                updateButtons();
            });
        }, "ION Client clipboard");
        thread.setDaemon(true);
        thread.start();
    }

    /** What the last copy came to, for the dev autotest: null while it runs. */
    public String copyResult() {
        return copying ? null : status;
    }

    private void say(String text, long millis) {
        status = text;
        statusUntil = System.currentTimeMillis() + millis;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_LEFT) {
            show(index - 1);
        } else if (keyCode == GLFW.GLFW_KEY_RIGHT) {
            show(index + 1);
        } else if (keyCode == GLFW.GLFW_KEY_HOME) {
            show(0);
        } else if (keyCode == GLFW.GLFW_KEY_END) {
            show(shots.size() - 1);
        } else if (Screen.isCopy(keyCode)) {
            copy();
        } else {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scrollRest -= scrollY;
        int whole = (int) scrollRest;
        scrollRest -= whole;
        if (whole != 0) {
            show(index + (whole > 0 ? 1 : -1));
        }
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        // A click on the picture (not on the strip) shows or hides the strip.
        if (button == 0 && (!panel || mouseY < height - PANEL_HEIGHT)) {
            panel = !panel;
            updateButtons();
            return true;
        }
        return false;
    }

    /** The picture and the strip; the buttons are drawn over them by {@link Screen#render}. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xFF000000);
        textures.update();
        Screenshots.Shot shot = shots.get(index);
        ShotTextures.Tex full = textures.full(shot, minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight());
        // Until the picture is read, its thumbnail stands in.
        ShotTextures.Tex shown = full != null ? full : textures.thumbIfLoaded(shot);
        if (shown != null) {
            double scale = Math.min(width / (double) shown.width, height / (double) shown.height);
            double drawWidth = shown.width * scale;
            double drawHeight = shown.height * scale;
            ShotTextures.draw(graphics, shown, (width - drawWidth) / 2.0, (height - drawHeight) / 2.0, drawWidth, drawHeight);
        }
        if (full == null && textures.fullBroken()) {
            graphics.drawCenteredString(font, "§cThis picture cannot be read.", width / 2, height / 2 - 4, 0xFFFFFF);
        } else if (shown == null) {
            graphics.drawCenteredString(font, "Loading...", width / 2, height / 2 - 4, IonSettingsMenu.HEADING_COLOR);
        }
        if (!panel) {
            return;
        }
        int top = height - PANEL_HEIGHT;
        graphics.fill(0, top, width, height, 0xD0000000);
        if (!status.isEmpty() && System.currentTimeMillis() < statusUntil) {
            graphics.drawCenteredString(font, font.plainSubstrByWidth(status, width - 16), width / 2, top + 11, 0xFFFFFF);
        } else {
            String place = (index + 1) + " / " + shots.size();
            int placeWidth = font.width(place);
            graphics.drawString(font, place, width - 8 - placeWidth, top + 6, IonSettingsMenu.HEADING_COLOR, true);
            graphics.drawString(font, font.plainSubstrByWidth(shot.name, width - 24 - placeWidth), 8, top + 6, 0xFFFFFF, true);
            graphics.drawString(font, font.plainSubstrByWidth(Screenshots.viewLine(shot), width - 16), 8, top + 17, IonSettingsMenu.HEADING_COLOR, true);
        }
    }
}
