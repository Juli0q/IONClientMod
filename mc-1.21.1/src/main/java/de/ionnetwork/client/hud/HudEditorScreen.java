package de.ionnetwork.client.hud;

import de.ionnetwork.client.IonBrand;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonSettings;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

/**
 * The HUD layout editor: the widgets that are switched on and the server's sidebar, drawn where
 * they are, to be dragged to where the player wants them. Opened from the HUD settings page or
 * the "Edit HUD Layout" key.
 */
public class HudEditorScreen extends Screen {

    private static final int OUTLINE = 0x60FFFFFF;

    private final Screen parent;
    private final HudDrag drag = new HudDrag();
    private List<HudDrag.Box> boxes = Collections.emptyList();

    public HudEditorScreen(Screen parent) {
        super(Component.literal("HUD Layout"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.literal("Reset"), button -> HudLayout.resetPositions())
                .bounds(width / 2 - 100, height / 2 - 4, 98, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(width / 2 + 2, height / 2 - 4, 98, 20).build());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        return button == 0 && drag.press(boxes, (int) mouseX, (int) mouseY);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (drag.held() != null) {
            drag.move((int) mouseX, (int) mouseY, width, height);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        drag.release();
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        try {
            IonSettings.save();
        } catch (IOException e) {
            IonClient.LOGGER.warn("Could not save the ION Client settings", e);
        }
    }

    /** In a world the game stays in view, unblurred: the widgets are placed against it. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (minecraft.level == null) {
            super.renderBackground(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        boxes = IonHud.draw(graphics, true);
        HudDrag.Box hovered = drag.held() != null ? null : HudDrag.at(boxes, mouseX, mouseY);
        for (HudDrag.Box box : boxes) {
            boolean lit = box.widget == drag.held() || box == hovered;
            graphics.renderOutline(box.x - 2, box.y - 2, box.width + 4, box.height + 4, lit ? IonBrand.AQUA : OUTLINE);
        }
        graphics.drawCenteredString(font, "Drag a widget or the sidebar to move it.", width / 2, height / 2 - 18, 0xFFFFFF);
        if (hovered != null) {
            graphics.renderTooltip(font, Component.literal(hovered.widget.label), mouseX, mouseY);
        }
    }
}
