package de.ionnetwork.client.hud;

import de.ionnetwork.client.IonBrand;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonSettings;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

/**
 * The HUD layout editor: the widgets that are switched on and the server's sidebar, drawn where
 * they are, to be dragged to where the player wants them. Opened from the HUD settings page or the "Edit HUD Layout" key.
 */
public class HudEditorScreen extends GuiScreen {

    private static final int RESET_ID = 1;
    private static final int DONE_ID = 2;
    private static final int OUTLINE = 0x60FFFFFF;

    private final GuiScreen parent;
    private final HudDrag drag = new HudDrag();
    private List<HudDrag.Box> boxes = Collections.emptyList();

    public HudEditorScreen(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        buttonList.add(new GuiButton(RESET_ID, width / 2 - 100, height / 2 - 4, 98, 20, "Reset"));
        buttonList.add(new GuiButton(DONE_ID, width / 2 + 2, height / 2 - 4, 98, 20, I18n.format("gui.done")));
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == RESET_ID) {
            HudLayout.resetPositions();
        } else if (button.id == DONE_ID) {
            mc.displayGuiScreen(parent);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (mouseButton == 0) {
            drag.press(boxes, mouseX, mouseY);
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        drag.move(mouseX, mouseY, width, height);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        super.mouseReleased(mouseX, mouseY, state);
        drag.release();
    }

    @Override
    public void onGuiClosed() {
        try {
            IonSettings.save();
        } catch (IOException e) {
            IonClient.LOGGER.warn("Could not save the ION Client settings", e);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        if (mc.theWorld == null) {
            drawDefaultBackground();
        }
        boxes = IonHud.draw(width, height, true);
        HudDrag.Box hovered = drag.held() != null ? null : HudDrag.at(boxes, mouseX, mouseY);
        for (HudDrag.Box box : boxes) {
            boolean lit = box.widget == drag.held() || box == hovered;
            outline(box.x - 2, box.y - 2, box.x + box.width + 2, box.y + box.height + 2, lit ? IonBrand.AQUA : OUTLINE);
        }
        drawCenteredString(fontRendererObj, "Drag a widget or the sidebar to move it.", width / 2, height / 2 - 18, 0xFFFFFF);
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (hovered != null) {
            drawHoveringText(Collections.singletonList(hovered.widget.label), mouseX, mouseY);
        }
    }

    private static void outline(int left, int top, int right, int bottom, int color) {
        drawRect(left, top, right, top + 1, color);
        drawRect(left, bottom - 1, right, bottom, color);
        drawRect(left, top + 1, left + 1, bottom - 1, color);
        drawRect(right - 1, top + 1, right, bottom - 1, color);
    }
}
