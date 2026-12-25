package de.ionnetwork.client.macros;

import de.ionnetwork.client.IonBrand;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.IonSettingsMenu;
import de.ionnetwork.client.gui.IonBrandText;
import de.ionnetwork.client.gui.IonSettingsScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.io.IOException;
import java.util.List;

/**
 * The player's macros, one row each: what it is called, what it sends, its key and whether it is on.
 * A click opens the editor, a click on ON or OFF switches it.
 */
public class MacroListScreen extends Screen {

    private final Screen parent;
    private final List<IonMacro> macros = IonMacros.all();
    private IonSettingsMenu.Layout layout;
    private int scroll;
    private boolean draggingThumb;
    /** Where on the thumb the mouse holds it, from its top edge. */
    private int thumbGrab;

    public MacroListScreen(Screen parent) {
        super(IonBrandText.of(MacroMenu.TITLE_REST));
        this.parent = parent;
    }

    @Override
    protected void init() {
        macros.removeIf(IonMacro::blank);
        layout = MacroMenu.list(macros.size(), width, height);
        scrollTo(scroll);
        draggingThumb = false;
        int left = MacroMenu.left(width);
        int y = IonSettingsMenu.doneY(height);
        addRenderableWidget(Button.builder(Component.literal(MacroMenu.NEW), button -> {
            IonMacro macro = new IonMacro();
            macros.add(macro);
            scroll = Integer.MAX_VALUE; // back in the list, the new one is in sight
            minecraft.setScreen(new MacroScreen(this, macro));
        }).bounds(left, y, IonSettingsMenu.BUTTON_WIDTH, IonSettingsMenu.BUTTON_HEIGHT).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(left + MacroMenu.RIGHT_COLUMN, y, IonSettingsMenu.BUTTON_WIDTH, IonSettingsMenu.BUTTON_HEIGHT).build());
    }

    private void scrollTo(int target) {
        scroll = layout.clamp(target);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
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
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scrollTo(scroll - (int) Math.round(scrollY * IonSettingsMenu.SCROLL_STEP));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && layout.maxScroll > 0 && mouseY >= layout.bandTop && mouseY < layout.bandBottom
                && mouseX >= layout.scrollbarX && mouseX < layout.scrollbarX + IonSettingsMenu.SCROLLBAR_WIDTH) {
            int thumbY = layout.thumbY(scroll);
            boolean onThumb = mouseY >= thumbY && mouseY < thumbY + layout.thumbHeight();
            thumbGrab = onThumb ? (int) mouseY - thumbY : layout.thumbHeight() / 2;
            draggingThumb = true;
            scrollTo(layout.scrollAt((int) mouseY - thumbGrab));
            return true;
        }
        int row = button == 0 ? MacroMenu.rowAt(layout, macros.size(), (int) mouseX, (int) mouseY, scroll, width) : -1;
        if (row >= 0) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            IonMacro macro = macros.get(row);
            if (MacroMenu.onSwitch((int) mouseX, width)) {
                macro.enabled = !macro.enabled;
            } else {
                minecraft.setScreen(new MacroScreen(this, macro));
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingThumb) {
            scrollTo(layout.scrollAt((int) mouseY - thumbGrab));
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
        IonSettingsScreen.drawBand(graphics, layout, width, minecraft.level != null);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, (IonSettingsMenu.HEADER_HEIGHT - font.lineHeight) / 2, 0xFFFFFF);

        graphics.enableScissor(0, layout.bandTop, width, layout.bandBottom);
        int left = MacroMenu.left(width);
        int right = left + MacroMenu.WIDTH;
        int hovered = MacroMenu.rowAt(layout, macros.size(), mouseX, mouseY, scroll, width);
        for (int i = 0; i < macros.size(); i++) {
            IonMacro macro = macros.get(i);
            int y = MacroMenu.rowY(i) - scroll;
            boolean onSwitch = i == hovered && MacroMenu.onSwitch(mouseX, width);
            if (i == hovered) {
                graphics.fill(onSwitch ? right - MacroMenu.SWITCH_WIDTH : left, y, onSwitch ? right : right - MacroMenu.SWITCH_WIDTH,
                        y + MacroMenu.ROW_HEIGHT, 0x30FFFFFF);
            }
            String key = font.plainSubstrByWidth(MacroGame.keyName(macro), MacroMenu.KEY_WIDTH);
            int keyX = right - MacroMenu.SWITCH_WIDTH - 6 - font.width(key);
            graphics.drawString(font, key, keyX, y + 9, IonBrand.TEXT_MUTED, true);
            int room = keyX - left - 16;
            graphics.drawString(font, fit(macro.title(), room), left + 6, y + (macro.named() ? 4 : 9),
                    macro.enabled ? IonBrand.WHITE : IonBrand.TEXT_DIM, true);
            if (macro.named()) {
                graphics.drawString(font, fit(macro.preview(), room), left + 6, y + 14,
                        macro.enabled ? IonBrand.TEXT_MUTED : IonBrand.TEXT_DIM, true);
            }
            String state = macro.enabled ? "ON" : "OFF";
            graphics.drawString(font, state, right - (MacroMenu.SWITCH_WIDTH + font.width(state)) / 2, y + 9,
                    macro.enabled ? IonBrand.WHITE : IonBrand.TEXT_DIM, true);
        }
        graphics.disableScissor();
        if (macros.isEmpty()) {
            int middle = (layout.bandTop + layout.bandBottom) / 2;
            graphics.drawCenteredString(font, MacroMenu.EMPTY, width / 2, middle - 10, IonBrand.WHITE);
            graphics.drawCenteredString(font, MacroMenu.EMPTY_HINT, width / 2, middle + 2, IonBrand.TEXT_MUTED);
        }
        IonSettingsScreen.drawScrollbar(graphics, layout, scroll);
    }

    private String fit(String text, int room) {
        return font.width(text) <= room ? text : font.plainSubstrByWidth(text, room - font.width("...")) + "...";
    }
}
