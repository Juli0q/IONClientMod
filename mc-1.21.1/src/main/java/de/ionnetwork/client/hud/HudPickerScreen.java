package de.ionnetwork.client.hud;

import de.ionnetwork.client.IonBrand;
import de.ionnetwork.client.IonSettingsMenu;
import de.ionnetwork.client.gui.IonSettingsScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

/**
 * The searchable list behind the HUD editor's "+ Add Widget". A click on a widget, or Enter for the
 * first one found, adds it and goes back to the editor with its settings open.
 */
public class HudPickerScreen extends Screen {

    private final HudEditorScreen editor;
    private EditBox search;
    private HudPicker picker;
    private int scroll;
    private boolean draggingThumb;
    /** Where on the thumb the mouse holds it, from its top edge. */
    private int thumbGrab;

    public HudPickerScreen(HudEditorScreen editor) {
        super(Component.literal(HudPicker.TITLE));
        this.editor = editor;
    }

    @Override
    protected void init() {
        String query = search == null ? "" : search.getValue();
        search = addRenderableWidget(new EditBox(font, (width - HudPicker.SEARCH_WIDTH) / 2, HudPicker.SEARCH_Y,
                HudPicker.SEARCH_WIDTH, HudPicker.SEARCH_HEIGHT, Component.literal(HudPicker.SEARCH_HINT)));
        search.setValue(query);
        search.setResponder(text -> find());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose())
                .bounds(width / 2 - IonSettingsMenu.DONE_WIDTH / 2, IonSettingsMenu.doneY(height), IonSettingsMenu.DONE_WIDTH,
                        IonSettingsMenu.BUTTON_HEIGHT)
                .build());
        draggingThumb = false;
        find();
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    private void find() {
        picker = new HudPicker(search.getValue(), false, width, height);
        scrollTo(scroll);
    }

    private void scrollTo(int target) {
        scroll = picker.layout.clamp(target);
    }

    private void add(HudWidget widget) {
        HudLayout.setOn(widget, true);
        editor.select(widget);
        minecraft.setScreen(editor);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(editor);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) && getFocused() == search) {
            if (!picker.widgets.isEmpty()) {
                add(picker.widgets.get(0));
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scrollTo(scroll - (int) Math.round(scrollY * IonSettingsMenu.SCROLL_STEP));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        IonSettingsMenu.Layout layout = picker.layout;
        if (button == 0 && layout.maxScroll > 0 && mouseY >= layout.bandTop && mouseY < layout.bandBottom
                && mouseX >= layout.scrollbarX && mouseX < layout.scrollbarX + IonSettingsMenu.SCROLLBAR_WIDTH) {
            int thumbY = layout.thumbY(scroll);
            boolean onThumb = mouseY >= thumbY && mouseY < thumbY + layout.thumbHeight();
            thumbGrab = onThumb ? (int) mouseY - thumbY : layout.thumbHeight() / 2;
            draggingThumb = true;
            scrollTo(layout.scrollAt((int) mouseY - thumbGrab));
            return true;
        }
        HudWidget widget = button == 0 ? picker.at((int) mouseX, (int) mouseY, scroll) : null;
        if (widget != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            add(widget);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingThumb) {
            scrollTo(picker.layout.scrollAt((int) mouseY - thumbGrab));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingThumb = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        IonSettingsScreen.drawBand(graphics, picker.layout, width, minecraft.level != null);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, HudPicker.TITLE_Y, 0xFFFFFF);
        if (search.getValue().isEmpty()) {
            // Not EditBox's own hint: that one hides while the field has the focus, which it has from the start.
            graphics.drawString(font, HudPicker.SEARCH_HINT, search.getX() + 10, HudPicker.SEARCH_Y + (HudPicker.SEARCH_HEIGHT - 8) / 2,
                    IonBrand.TEXT_DIM, true);
        }

        graphics.enableScissor(0, picker.layout.bandTop, width, picker.layout.bandBottom);
        HudWidget hovered = picker.at(mouseX, mouseY, scroll);
        int right = picker.left + picker.rowWidth;
        for (int i = 0; i < picker.widgets.size(); i++) {
            HudWidget widget = picker.widgets.get(i);
            int y = picker.rowY(i, scroll);
            if (widget == hovered) {
                graphics.fill(picker.left, y, right, y + HudPicker.ROW_HEIGHT, HudPicker.ROW_HOVER_FILL);
            }
            graphics.drawString(font, widget.label, picker.left + 6, y + 4, IonBrand.WHITE, true);
            graphics.drawString(font, widget.description, picker.left + 6, y + 14, IonBrand.TEXT_MUTED, true);
            graphics.drawString(font, "+", right - 12, y + 9, widget == hovered ? IonBrand.WHITE : IonBrand.TEXT_MUTED, true);
        }
        graphics.disableScissor();
        if (picker.widgets.isEmpty()) {
            graphics.drawCenteredString(font, HudPicker.emptyText(search.getValue()), width / 2,
                    (picker.layout.bandTop + picker.layout.bandBottom) / 2 - 4, IonBrand.TEXT_MUTED);
        }
        IonSettingsScreen.drawScrollbar(graphics, picker.layout, scroll);
    }
}
