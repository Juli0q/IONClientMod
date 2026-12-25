package de.ionnetwork.client.hud;

import de.ionnetwork.client.IonBrand;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.IonSettingsMenu;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

/**
 * The HUD editor: the player's widgets and the server's sidebar, drawn where they are. Widgets are
 * added from a list ({@link HudPickerScreen}), dragged into place, and clicked to open a panel with
 * their settings. Opened from the ION Client settings or the "Edit HUD Layout" key.
 */
public class HudEditorScreen extends GuiScreen {

    private static final int ADD_ID = 1;
    private static final int RESET_ID = 2;
    private static final int DONE_ID = 3;
    private static final int REMOVE_ID = 4;
    private static final int RESET_ONE_ID = 5;
    /** The first of the open panel's settings; the others count up from it. */
    private static final int CHOICE_ID = 10;
    private static final int OUTLINE = 0x60FFFFFF;
    /** The panel goes above the widgets, whose items are drawn up to about 150 deep. */
    private static final float ABOVE_ITEMS = 300.0F;

    private final GuiScreen parent;
    private final HudDrag drag = new HudDrag();
    private List<HudDrag.Box> boxes = Collections.emptyList();
    /** The widget whose panel is open, or null. */
    private HudWidget selected;
    /** The open panel; null while closed, and until the next frame has drawn {@link #selected}. */
    private HudPanel panel;
    private List<IonSettingsMenu.Choice> choices = Collections.emptyList();

    public HudEditorScreen(GuiScreen parent) {
        this.parent = parent;
    }

    /** Opens the panel of {@code widget} beside it, or closes the open one for null. */
    public void select(HudWidget widget) {
        selected = widget;
        panel = null;
        choices = widget == null ? Collections.<IonSettingsMenu.Choice>emptyList() : IonSettingsMenu.widget(widget);
        addButtons();
    }

    @Override
    public void initGui() {
        drag.release();
        select(selected);
    }

    private void addButtons() {
        buttonList.clear();
        if (selected == null) {
            buttonList.add(new GuiButton(ADD_ID, width / 2 - 100, height / 2 - 16, 200, 20, "+ Add Widget"));
            buttonList.add(new GuiButton(RESET_ID, width / 2 - 100, height / 2 + 8, 98, 20, "Reset Positions"));
            buttonList.add(new GuiButton(DONE_ID, width / 2 + 2, height / 2 + 8, 98, 20, I18n.format("gui.done")));
        } else if (panel != null) {
            for (int i = 0; i < choices.size(); i++) {
                buttonList.add(new GuiButton(CHOICE_ID + i, panel.buttonX(), panel.buttonY(i), panel.buttonWidth(), 20,
                        choices.get(i).message()));
            }
            GuiButton reset = new GuiButton(RESET_ONE_ID, panel.buttonX(), panel.buttonY(choices.size()), panel.buttonWidth(), 20,
                    "Reset Position");
            reset.enabled = HudLayout.placed(selected);
            buttonList.add(reset);
            if (!selected.builtIn()) {
                buttonList.add(new GuiButton(REMOVE_ID, panel.buttonX(), panel.buttonY(choices.size() + 1), panel.buttonWidth(), 20, "Remove"));
            }
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        switch (button.id) {
            case ADD_ID:
                mc.displayGuiScreen(new HudPickerScreen(this));
                break;
            case RESET_ID:
                HudLayout.resetPositions();
                break;
            case DONE_ID:
                mc.displayGuiScreen(parent);
                break;
            case RESET_ONE_ID:
                HudLayout.resetPosition(selected);
                button.enabled = false;
                break;
            case REMOVE_ID:
                HudLayout.setOn(selected, false);
                select(null);
                break;
            default:
                IonSettingsMenu.Choice choice = choices.get(button.id - CHOICE_ID);
                choice.cycle(isShiftKeyDown());
                button.displayString = choice.message();
                break;
        }
    }

    /** Clicks one button at most: {@link GuiScreen} would go on through the buttons a click has just replaced. */
    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0) {
            return;
        }
        for (GuiButton button : buttonList) {
            if (button.mousePressed(mc, mouseX, mouseY)) {
                button.playPressSound(mc.getSoundHandler());
                actionPerformed(button);
                return;
            }
        }
        if (panel != null && panel.contains(mouseX, mouseY)) {
            return;
        }
        if (selected != null) {
            select(null);
        }
        drag.press(boxes, mouseX, mouseY);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        drag.move(boxes, mouseX, mouseY, width, height, isShiftKeyDown());
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        HudWidget clicked = drag.release();
        if (clicked != null) {
            select(clicked);
        }
    }

    /** Escape closes the open panel first, then the editor. */
    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            if (selected != null) {
                select(null);
            } else {
                mc.displayGuiScreen(parent);
            }
        }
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
            outline(box, OUTLINE);
        }
        if (lit != null) {
            // Over its neighbours' outlines, which it can share a side with.
            outline(lit, IonBrand.AQUA);
        }
        if (drag.dragging()) {
            // Nothing in the way of where the widget goes.
            return;
        }

        GlStateManager.pushMatrix();
        GlStateManager.translate(0.0F, 0.0F, ABOVE_ITEMS);
        if (panel != null) {
            drawRect(panel.x, panel.y, panel.x + panel.width, panel.y + panel.height, HudPanel.FILL);
            outline(panel.x, panel.y, panel.x + panel.width, panel.y + panel.height, OUTLINE);
            drawCenteredString(fontRendererObj, selected.label, panel.x + panel.width / 2, panel.titleY(), 0xFFFFFF);
        } else if (selected == null) {
            drawCenteredString(fontRendererObj, "Drag a widget to move it, click it to change it.", width / 2, height / 2 - 42, 0xFFFFFF);
            drawCenteredString(fontRendererObj, "Hold Shift to place it freely.", width / 2, height / 2 - 30, 0xAAAAAA);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        GlStateManager.popMatrix();

        for (GuiButton button : buttonList) {
            if (button.id >= CHOICE_ID && button.isMouseOver()) {
                drawHoveringText(fontRendererObj.listFormattedStringToWidth(choices.get(button.id - CHOICE_ID).tooltip(),
                        IonSettingsMenu.TOOLTIP_WIDTH), mouseX, mouseY);
                return;
            }
            if (button.isMouseOver()) {
                return;
            }
        }
        if (hovered != null && hovered.widget != selected) {
            drawHoveringText(Collections.singletonList(hovered.widget.label), mouseX, mouseY);
        }
    }

    private void openPanel() {
        for (HudDrag.Box box : boxes) {
            if (box.widget == selected) {
                panel = new HudPanel(box, choices.size() + (selected.builtIn() ? 1 : 2), width, height);
                addButtons();
                return;
            }
        }
        select(null);
    }

    /** Right around the box, so what the outlines show together is how close the widgets are. */
    private static void outline(HudDrag.Box box, int color) {
        outline(box.x - 1, box.y - 1, box.x + box.width + 1, box.y + box.height + 1, color);
    }

    private static void outline(int left, int top, int right, int bottom, int color) {
        drawRect(left, top, right, top + 1, color);
        drawRect(left, bottom - 1, right, bottom, color);
        drawRect(left, top + 1, left + 1, bottom - 1, color);
        drawRect(right - 1, top + 1, right, bottom - 1, color);
    }
}
