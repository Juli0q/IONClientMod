package de.ionnetwork.client.screenshots;

import de.ionnetwork.client.IonSettingsMenu;
import de.ionnetwork.client.compat.ClipboardBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.File;
import java.util.List;

/**
 * One screenshot, as large as the window allows. A strip at the bottom names it (the file and its
 * place in the list, and under that the date, the pixels and the size) and holds the buttons: Copy puts the picture on the
 * clipboard (so does Ctrl+C), Open File hands it to the desktop's image viewer. The arrow keys,
 * the mouse wheel and the two arrow buttons move through the list; a click on the picture hides
 * the strip, and another one brings it back.
 */
public class ScreenshotViewScreen extends GuiScreen {

    private static final int DONE = 1;
    private static final int COPY = 2;
    private static final int OPEN = 3;
    private static final int PREVIOUS = 4;
    private static final int NEXT = 5;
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

    ScreenshotViewScreen(ScreenshotsScreen list, ShotTextures textures, List<Screenshots.Shot> shots, int index) {
        this.list = list;
        this.textures = textures;
        this.shots = shots;
        this.index = index;
    }

    @Override
    public void initGui() {
        ClipboardBridge.prepareImage();
        buttonList.clear();
        int buttonWidth = Math.max(40, Math.min(98, (width - 16 - 2 * ARROW_WIDTH - 4 * GAP) / 3));
        int x = (width - (2 * ARROW_WIDTH + 3 * buttonWidth + 4 * GAP)) / 2;
        int y = height - 26;
        buttonList.add(new GuiButton(PREVIOUS, x, y, ARROW_WIDTH, IonSettingsMenu.BUTTON_HEIGHT, "<"));
        x += ARROW_WIDTH + GAP;
        buttonList.add(new GuiButton(COPY, x, y, buttonWidth, IonSettingsMenu.BUTTON_HEIGHT, "Copy"));
        x += buttonWidth + GAP;
        buttonList.add(new GuiButton(OPEN, x, y, buttonWidth, IonSettingsMenu.BUTTON_HEIGHT, "Open File"));
        x += buttonWidth + GAP;
        buttonList.add(new GuiButton(DONE, x, y, buttonWidth, IonSettingsMenu.BUTTON_HEIGHT, I18n.format("gui.done")));
        x += buttonWidth + GAP;
        buttonList.add(new GuiButton(NEXT, x, y, ARROW_WIDTH, IonSettingsMenu.BUTTON_HEIGHT, ">"));
        updateButtons();
    }

    private void updateButtons() {
        for (GuiButton button : buttonList) {
            button.visible = panel;
            if (button.id == PREVIOUS) {
                button.enabled = index > 0;
            } else if (button.id == NEXT) {
                button.enabled = index < shots.size() - 1;
            } else if (button.id == COPY) {
                button.enabled = !copying;
            }
        }
    }

    @Override
    public void onGuiClosed() {
        if (returning) {
            textures.releaseFull();
        } else {
            // Left some other way than back to the list (the server closed the connection, say).
            textures.close();
        }
    }

    private void back() {
        returning = true;
        list.reveal(index);
        mc.displayGuiScreen(list);
    }

    private void show(int next) {
        next = Math.max(0, Math.min(shots.size() - 1, next));
        if (next != index) {
            index = next;
            if (!copying) {
                status = "";
            }
            updateButtons();
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (!panel) {
            return;
        }
        switch (button.id) {
            case DONE:
                back();
                break;
            case COPY:
                copy();
                break;
            case OPEN:
                ScreenshotsGame.open(shots.get(index).file);
                break;
            case PREVIOUS:
                show(index - 1);
                break;
            case NEXT:
                show(index + 1);
                break;
            default:
                break;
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
        boolean wayland = ScreenshotsGame.waylandWindow();
        Thread thread = new Thread(() -> {
            String error = ScreenshotClipboard.copy(file, wayland, ScreenshotsGame::copyThroughWindow);
            Minecraft.getMinecraft().addScheduledTask(() -> {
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
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            back();
        } else if (keyCode == Keyboard.KEY_LEFT) {
            show(index - 1);
        } else if (keyCode == Keyboard.KEY_RIGHT) {
            show(index + 1);
        } else if (keyCode == Keyboard.KEY_HOME) {
            show(0);
        } else if (keyCode == Keyboard.KEY_END) {
            show(shots.size() - 1);
        } else if (isKeyComboCtrlC(keyCode)) {
            copy();
        }
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            show(index + (wheel > 0 ? -1 : 1));
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        // A click on the picture (not on the strip) shows or hides the strip.
        if (mouseButton == 0 && (!panel || mouseY < height - PANEL_HEIGHT)) {
            panel = !panel;
            updateButtons();
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawRect(0, 0, width, height, 0xFF000000);
        textures.update();
        Screenshots.Shot shot = shots.get(index);
        ShotTextures.Tex full = textures.full(shot, mc.displayWidth, mc.displayHeight);
        // Until the picture is read, its thumbnail stands in.
        ShotTextures.Tex shown = full != null ? full : textures.thumbIfLoaded(shot);
        if (shown != null) {
            double scale = Math.min(width / (double) shown.width, height / (double) shown.height);
            double drawWidth = shown.width * scale;
            double drawHeight = shown.height * scale;
            ShotTextures.draw(shown, (width - drawWidth) / 2.0, (height - drawHeight) / 2.0, drawWidth, drawHeight);
        }
        if (full == null && textures.fullBroken()) {
            drawCenteredString(fontRendererObj, "§cThis picture cannot be read.", width / 2, height / 2 - 4, 0xFFFFFF);
        } else if (shown == null) {
            drawCenteredString(fontRendererObj, "Loading...", width / 2, height / 2 - 4, IonSettingsMenu.HEADING_COLOR);
        }
        if (!panel) {
            return;
        }
        int top = height - PANEL_HEIGHT;
        drawRect(0, top, width, height, 0xD0000000);
        if (!status.isEmpty() && System.currentTimeMillis() < statusUntil) {
            drawCenteredString(fontRendererObj, fontRendererObj.trimStringToWidth(status, width - 16), width / 2, top + 11, 0xFFFFFF);
        } else {
            String place = (index + 1) + " / " + shots.size();
            int placeWidth = fontRendererObj.getStringWidth(place);
            fontRendererObj.drawStringWithShadow(place, width - 8 - placeWidth, top + 6, IonSettingsMenu.HEADING_COLOR);
            fontRendererObj.drawStringWithShadow(fontRendererObj.trimStringToWidth(shot.name, width - 24 - placeWidth), 8, top + 6, 0xFFFFFF);
            fontRendererObj.drawStringWithShadow(fontRendererObj.trimStringToWidth(Screenshots.viewLine(shot), width - 16), 8, top + 17,
                    IonSettingsMenu.HEADING_COLOR);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
