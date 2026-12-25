package de.ionnetwork.client.macros;

import de.ionnetwork.client.IonBrand;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.IonSettingsMenu;
import de.ionnetwork.client.gui.IonBrandText;
import de.ionnetwork.client.gui.IonSettingsScreen;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.List;

/**
 * The player's macros, one row each: what it is called, what it sends, its key and whether it is on.
 * A click opens the editor, a click on ON or OFF switches it.
 */
public class MacroListScreen extends GuiScreen {

    private static final int NEW_ID = 0;
    private static final int DONE_ID = 1;

    private final GuiScreen parent;
    private final List<IonMacro> macros = IonMacros.all();
    private IonSettingsMenu.Layout layout;
    private int scroll;
    private boolean draggingThumb;
    /** Where on the thumb the mouse holds it, from its top edge. */
    private int thumbGrab;

    public MacroListScreen(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        macros.removeIf(IonMacro::blank);
        layout = MacroMenu.list(macros.size(), width, height);
        scrollTo(scroll);
        draggingThumb = false;
        int left = MacroMenu.left(width);
        int y = IonSettingsMenu.doneY(height);
        buttonList.clear();
        buttonList.add(new GuiButton(NEW_ID, left, y, IonSettingsMenu.BUTTON_WIDTH, IonSettingsMenu.BUTTON_HEIGHT, MacroMenu.NEW));
        buttonList.add(new GuiButton(DONE_ID, left + MacroMenu.RIGHT_COLUMN, y, IonSettingsMenu.BUTTON_WIDTH,
                IonSettingsMenu.BUTTON_HEIGHT, I18n.format("gui.done")));
    }

    private void scrollTo(int target) {
        scroll = layout.clamp(target);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == NEW_ID) {
            IonMacro macro = new IonMacro();
            macros.add(macro);
            scroll = Integer.MAX_VALUE; // back in the list, the new one is in sight
            mc.displayGuiScreen(new MacroScreen(this, macro));
        } else {
            mc.displayGuiScreen(parent);
        }
    }

    @Override
    public void onGuiClosed() {
        save();
    }

    static void save() {
        try {
            IonSettings.save();
        } catch (IOException e) {
            IonClient.LOGGER.warn("Could not save the macros", e);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parent);
        } else if (keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN) {
            scrollTo(scroll + (keyCode == Keyboard.KEY_UP ? -1 : 1) * IonSettingsMenu.SCROLL_STEP);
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
        if (mouseButton == 0 && layout.maxScroll > 0 && mouseY >= layout.bandTop && mouseY < layout.bandBottom
                && mouseX >= layout.scrollbarX && mouseX < layout.scrollbarX + IonSettingsMenu.SCROLLBAR_WIDTH) {
            int thumbY = layout.thumbY(scroll);
            boolean onThumb = mouseY >= thumbY && mouseY < thumbY + layout.thumbHeight();
            thumbGrab = onThumb ? mouseY - thumbY : layout.thumbHeight() / 2;
            draggingThumb = true;
            scrollTo(layout.scrollAt(mouseY - thumbGrab));
            return;
        }
        int row = mouseButton == 0 ? MacroMenu.rowAt(layout, macros.size(), mouseX, mouseY, scroll, width) : -1;
        if (row >= 0) {
            mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 1.0F));
            IonMacro macro = macros.get(row);
            if (MacroMenu.onSwitch(mouseX, width)) {
                macro.enabled = !macro.enabled;
            } else {
                mc.displayGuiScreen(new MacroScreen(this, macro));
            }
            return;
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (draggingThumb) {
            scrollTo(layout.scrollAt(mouseY - thumbGrab));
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
        IonSettingsScreen.drawBand(layout, width);
        IonBrandText.draw(fontRendererObj, MacroMenu.TITLE_REST, (width - IonBrandText.width(fontRendererObj, MacroMenu.TITLE_REST)) / 2,
                (IonSettingsMenu.HEADER_HEIGHT - fontRendererObj.FONT_HEIGHT) / 2, 0xFFFFFF);

        IonSettingsScreen.startClip(mc, layout, height);
        int left = MacroMenu.left(width);
        int right = left + MacroMenu.WIDTH;
        int hovered = MacroMenu.rowAt(layout, macros.size(), mouseX, mouseY, scroll, width);
        for (int i = 0; i < macros.size(); i++) {
            IonMacro macro = macros.get(i);
            int y = MacroMenu.rowY(i) - scroll;
            boolean onSwitch = i == hovered && MacroMenu.onSwitch(mouseX, width);
            if (i == hovered) {
                drawRect(onSwitch ? right - MacroMenu.SWITCH_WIDTH : left, y, onSwitch ? right : right - MacroMenu.SWITCH_WIDTH,
                        y + MacroMenu.ROW_HEIGHT, 0x30FFFFFF);
            }
            String key = fontRendererObj.trimStringToWidth(MacroGame.keyName(macro), MacroMenu.KEY_WIDTH);
            int keyX = right - MacroMenu.SWITCH_WIDTH - 6 - fontRendererObj.getStringWidth(key);
            fontRendererObj.drawStringWithShadow(key, keyX, y + 9, IonBrand.TEXT_MUTED);
            int room = keyX - left - 16;
            fontRendererObj.drawStringWithShadow(fit(macro.title(), room), left + 6, y + (macro.named() ? 4 : 9),
                    macro.enabled ? IonBrand.WHITE : IonBrand.TEXT_DIM);
            if (macro.named()) {
                fontRendererObj.drawStringWithShadow(fit(macro.preview(), room), left + 6, y + 14,
                        macro.enabled ? IonBrand.TEXT_MUTED : IonBrand.TEXT_DIM);
            }
            String state = macro.enabled ? "ON" : "OFF";
            fontRendererObj.drawStringWithShadow(state, right - (MacroMenu.SWITCH_WIDTH + fontRendererObj.getStringWidth(state)) / 2, y + 9,
                    macro.enabled ? IonBrand.WHITE : IonBrand.TEXT_DIM);
        }
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        if (macros.isEmpty()) {
            int middle = (layout.bandTop + layout.bandBottom) / 2;
            drawCenteredString(fontRendererObj, MacroMenu.EMPTY, width / 2, middle - 10, IonBrand.WHITE);
            drawCenteredString(fontRendererObj, MacroMenu.EMPTY_HINT, width / 2, middle + 2, IonBrand.TEXT_MUTED);
        }
        IonSettingsScreen.drawScrollbar(layout, scroll);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private String fit(String text, int room) {
        return fontRendererObj.getStringWidth(text) <= room ? text
                : fontRendererObj.trimStringToWidth(text, room - fontRendererObj.getStringWidth("...")) + "...";
    }
}
