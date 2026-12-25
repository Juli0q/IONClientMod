package de.ionnetwork.client.hud;

import de.ionnetwork.client.IonBrand;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.IonSettingsMenu;
import de.ionnetwork.client.gui.IonSettingsScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The HUD editor: the player's widgets and the server's sidebar, drawn where they are. Widgets are
 * added from a list ({@link HudPickerScreen}), dragged into place, and clicked to open a panel with
 * their settings. Opened from the ION Client settings or the "Edit HUD Layout" key.
 */
public class HudEditorScreen extends Screen {

    private static final int OUTLINE = 0x60FFFFFF;
    /** The panel goes above the widgets, whose items and their counts are drawn up to about 200 deep. */
    private static final float ABOVE_ITEMS = 300.0F;

    private final Screen parent;
    private final HudDrag drag = new HudDrag();
    private List<HudDrag.Box> boxes = Collections.emptyList();
    /** Not renderables: render() draws them itself, above the widgets. */
    private final List<AbstractWidget> buttons = new ArrayList<>();
    /** The widget whose panel is open, or null. */
    private HudWidget selected;
    /** The open panel; null while closed, and until the next frame has drawn {@link #selected}. */
    private HudPanel panel;

    public HudEditorScreen(Screen parent) {
        super(Component.literal("HUD Layout"));
        this.parent = parent;
    }

    /** Opens the panel of {@code widget} beside it, or closes the open one for null. */
    public void select(HudWidget widget) {
        selected = widget;
        panel = null;
        addButtons();
    }

    @Override
    protected void init() {
        drag.release();
        select(selected);
    }

    private void addButtons() {
        clearWidgets();
        setFocused(null);
        buttons.clear();
        if (selected == null) {
            add(Button.builder(Component.literal("+ Add Widget"), button -> minecraft.setScreen(new HudPickerScreen(this)))
                    .bounds(width / 2 - 100, height / 2 - 16, 200, 20).build());
            add(Button.builder(Component.literal("Reset Positions"), button -> HudLayout.resetPositions())
                    .bounds(width / 2 - 100, height / 2 + 8, 98, 20).build());
            add(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                    .bounds(width / 2 + 2, height / 2 + 8, 98, 20).build());
        } else if (panel != null) {
            List<IonSettingsMenu.Choice> choices = IonSettingsMenu.widget(selected);
            for (int i = 0; i < choices.size(); i++) {
                add(IonSettingsScreen.cycleButton(choices.get(i), panel.buttonX(), panel.buttonY(i), panel.buttonWidth()));
            }
            Button reset = Button.builder(Component.literal("Reset Position"), button -> {
                HudLayout.resetPosition(selected);
                button.active = false;
            }).bounds(panel.buttonX(), panel.buttonY(choices.size()), panel.buttonWidth(), 20).build();
            reset.active = HudLayout.placed(selected);
            add(reset);
            if (!selected.builtIn()) {
                add(Button.builder(Component.literal("Remove"), button -> remove())
                        .bounds(panel.buttonX(), panel.buttonY(choices.size() + 1), panel.buttonWidth(), 20).build());
            }
        }
    }

    private void add(AbstractWidget button) {
        buttons.add(addWidget(button));
    }

    private void remove() {
        HudLayout.setOn(selected, false);
        select(null);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button != 0 || panel != null && panel.contains((int) mouseX, (int) mouseY)) {
            return false;
        }
        if (selected != null) {
            select(null);
        }
        return drag.press(boxes, (int) mouseX, (int) mouseY);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (drag.held() != null) {
            drag.move(boxes, (int) mouseX, (int) mouseY, width, height, hasShiftDown());
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        HudWidget clicked = drag.release();
        if (clicked != null) {
            select(clicked);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    /** Escape closes the open panel first, then the editor. */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && selected != null) {
            select(null);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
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
        if (selected != null && panel == null) {
            openPanel();
        }
        boolean overPanel = panel != null && panel.contains(mouseX, mouseY);
        HudDrag.Box hovered = drag.held() != null || overPanel ? null : HudDrag.at(boxes, mouseX, mouseY);
        HudDrag.Box lit = null;
        for (HudDrag.Box box : boxes) {
            if (box.widget == drag.held() || box.widget == selected || box == hovered) {
                lit = box;
            }
            outline(graphics, box, OUTLINE);
        }
        if (lit != null) {
            // Over its neighbours' outlines, which it can share a side with.
            outline(graphics, lit, IonBrand.AQUA);
        }
        if (drag.dragging()) {
            // Nothing in the way of where the widget goes.
            return;
        }

        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, ABOVE_ITEMS);
        if (panel != null) {
            graphics.fill(panel.x, panel.y, panel.x + panel.width, panel.y + panel.height, HudPanel.FILL);
            graphics.renderOutline(panel.x, panel.y, panel.width, panel.height, OUTLINE);
            graphics.drawCenteredString(font, selected.label, panel.x + panel.width / 2, panel.titleY(), 0xFFFFFF);
        } else if (selected == null) {
            graphics.drawCenteredString(font, "Drag a widget to move it, click it to change it.", width / 2, height / 2 - 42, 0xFFFFFF);
            graphics.drawCenteredString(font, "Hold Shift to place it freely.", width / 2, height / 2 - 30, 0xAAAAAA);
        }
        boolean overButton = false;
        for (AbstractWidget button : buttons) {
            button.render(graphics, mouseX, mouseY, partialTick);
            overButton |= button.isMouseOver(mouseX, mouseY);
        }
        graphics.pose().popPose();
        if (hovered != null && hovered.widget != selected && !overButton) {
            graphics.renderTooltip(font, Component.literal(hovered.widget.label), mouseX, mouseY);
        }
    }

    /** Right around the box, so what the outlines show together is how close the widgets are. */
    private static void outline(GuiGraphics graphics, HudDrag.Box box, int color) {
        graphics.renderOutline(box.x - 1, box.y - 1, box.width + 2, box.height + 2, color);
    }

    private void openPanel() {
        for (HudDrag.Box box : boxes) {
            if (box.widget == selected) {
                panel = new HudPanel(box, IonSettingsMenu.widget(selected).size() + (selected.builtIn() ? 1 : 2), width, height);
                addButtons();
                return;
            }
        }
        select(null);
    }
}
