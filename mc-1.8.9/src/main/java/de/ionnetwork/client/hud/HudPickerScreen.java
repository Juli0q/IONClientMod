package de.ionnetwork.client.hud;

import de.ionnetwork.client.IonBrand;
import de.ionnetwork.client.IonSettingsMenu;
import de.ionnetwork.client.gui.IonSettingsScreen;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/**
 * The searchable list behind the HUD editor's "+ Add Widget". A click on a widget, or Enter for the
 * first one found, adds it and goes back to the editor with its settings open.
 */
public class HudPickerScreen extends GuiScreen {

    private static final int CANCEL_ID = 1;

    private final HudEditorScreen editor;
    private GuiTextField search;
    private HudPicker picker;
    private int scroll;
    private boolean draggingThumb;
    /** Where on the thumb the mouse holds it, from its top edge. */
    private int thumbGrab;

    public HudPickerScreen(HudEditorScreen editor) {
        this.editor = editor;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        String query = search == null ? "" : search.getText();
        search = new GuiTextField(0, fontRendererObj, (width - HudPicker.SEARCH_WIDTH) / 2, HudPicker.SEARCH_Y,
                HudPicker.SEARCH_WIDTH, HudPicker.SEARCH_HEIGHT);
        search.setText(query);
        search.setFocused(true);
        search.setCanLoseFocus(false);
        buttonList.clear();
        buttonList.add(new GuiButton(CANCEL_ID, width / 2 - IonSettingsMenu.DONE_WIDTH / 2, IonSettingsMenu.doneY(height),
                IonSettingsMenu.DONE_WIDTH, IonSettingsMenu.BUTTON_HEIGHT, I18n.format("gui.cancel")));
        draggingThumb = false;
        find();
    }

    private void find() {
        picker = new HudPicker(search.getText(), true, width, height);
        scrollTo(scroll);
    }

    private void scrollTo(int target) {
        scroll = picker.layout.clamp(target);
    }

    private void add(HudWidget widget) {
        HudLayout.setOn(widget, true);
        editor.select(widget);
        mc.displayGuiScreen(editor);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public void updateScreen() {
        search.updateCursorCounter();
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        mc.displayGuiScreen(editor);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(editor);
        } else if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            if (!picker.widgets.isEmpty()) {
                add(picker.widgets.get(0));
            }
        } else if (keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN) {
            scrollTo(scroll + (keyCode == Keyboard.KEY_UP ? -1 : 1) * IonSettingsMenu.SCROLL_STEP);
        } else if (search.textboxKeyTyped(typedChar, keyCode)) {
            find();
        }
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            scrollTo(scroll - Integer.signum(wheel) * IonSettingsMenu.SCROLL_STEP);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        search.mouseClicked(mouseX, mouseY, mouseButton);
        if (mouseButton != 0) {
            return;
        }
        IonSettingsMenu.Layout layout = picker.layout;
        if (layout.maxScroll > 0 && mouseY >= layout.bandTop && mouseY < layout.bandBottom && mouseX >= layout.scrollbarX
                && mouseX < layout.scrollbarX + IonSettingsMenu.SCROLLBAR_WIDTH) {
            int thumbY = layout.thumbY(scroll);
            boolean onThumb = mouseY >= thumbY && mouseY < thumbY + layout.thumbHeight();
            thumbGrab = onThumb ? mouseY - thumbY : layout.thumbHeight() / 2;
            draggingThumb = true;
            scrollTo(layout.scrollAt(mouseY - thumbGrab));
            return;
        }
        HudWidget widget = picker.at(mouseX, mouseY, scroll);
        if (widget != null) {
            mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 1.0F));
            add(widget);
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (draggingThumb) {
            scrollTo(picker.layout.scrollAt(mouseY - thumbGrab));
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        draggingThumb = false;
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        IonSettingsScreen.drawBand(picker.layout, width);
        drawCenteredString(fontRendererObj, HudPicker.TITLE, width / 2, HudPicker.TITLE_Y, 0xFFFFFF);
        search.drawTextBox();
        if (search.getText().isEmpty()) {
            fontRendererObj.drawStringWithShadow(HudPicker.SEARCH_HINT, search.xPosition + 10,
                    HudPicker.SEARCH_Y + (HudPicker.SEARCH_HEIGHT - 8) / 2, IonBrand.TEXT_DIM);
        }

        IonSettingsScreen.startClip(mc, picker.layout, height);
        HudWidget hovered = picker.at(mouseX, mouseY, scroll);
        int right = picker.left + picker.rowWidth;
        for (int i = 0; i < picker.widgets.size(); i++) {
            HudWidget widget = picker.widgets.get(i);
            int y = picker.rowY(i, scroll);
            if (widget == hovered) {
                drawRect(picker.left, y, right, y + HudPicker.ROW_HEIGHT, HudPicker.ROW_HOVER_FILL);
            }
            fontRendererObj.drawStringWithShadow(widget.label, picker.left + 6, y + 4, IonBrand.WHITE);
            fontRendererObj.drawStringWithShadow(widget.description, picker.left + 6, y + 14, IonBrand.TEXT_MUTED);
            fontRendererObj.drawStringWithShadow("+", right - 12, y + 9, widget == hovered ? IonBrand.WHITE : IonBrand.TEXT_MUTED);
        }
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        if (picker.widgets.isEmpty()) {
            drawCenteredString(fontRendererObj, HudPicker.emptyText(search.getText()), width / 2,
                    (picker.layout.bandTop + picker.layout.bandBottom) / 2 - 4, IonBrand.TEXT_MUTED);
        }
        IonSettingsScreen.drawScrollbar(picker.layout, scroll);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
