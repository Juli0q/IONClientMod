package de.ionnetwork.client.macros;

import de.ionnetwork.client.IonBrand;
import de.ionnetwork.client.IonSettingsMenu;
import de.ionnetwork.client.gui.IonBrandText;
import de.ionnetwork.client.gui.IonSettingsScreen;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One macro: its name, servers, key, what the key does and the messages. Every change goes into the
 * macro at once, so leaving the screen in any way keeps it.
 */
public class MacroScreen extends GuiScreen {

    private static final int DONE_ID = 0;
    private static final int DELETE_ID = 1;
    private static final int KEY_ID = 2;
    private static final int MODE_ID = 3;
    private static final int ADD_ID = 4;
    private static final int WAIT_ID = 100;
    private static final int REMOVE_ID = 200;
    /** The name's and the servers' field; the messages' are as high. */
    private static final int FIELD_WIDTH = IonSettingsMenu.BUTTON_WIDTH - 2 * MacroMenu.FIELD_INSET;
    private static final int FIELD_HEIGHT = IonSettingsMenu.BUTTON_HEIGHT - 2 * MacroMenu.FIELD_INSET;

    private final GuiScreen parent;
    private final IonMacro macro;
    private IonSettingsMenu.Layout layout;
    /** The name, the servers, then the messages. */
    private final List<GuiTextField> fields = new ArrayList<>();
    /** Where the band's fields and buttons are before scrolling. */
    private final Map<Object, Integer> tops = new HashMap<>();
    private int scroll;
    private boolean draggingThumb;
    /** Where on the thumb the mouse holds it, from its top edge. */
    private int thumbGrab;
    /** Whether the next key pressed becomes the macro's. */
    private boolean binding;
    private boolean deleting;

    public MacroScreen(GuiScreen parent, IonMacro macro) {
        this.parent = parent;
        this.macro = macro;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        int focused = -1;
        for (int i = 0; i < fields.size(); i++) {
            focused = fields.get(i).isFocused() ? i : focused;
        }
        build(focused);
    }

    private void build(int focused) {
        layout = MacroMenu.editor(macro, width, height);
        draggingThumb = false;
        fields.clear();
        tops.clear();
        buttonList.clear();
        int left = MacroMenu.left(width);
        int right = left + MacroMenu.RIGHT_COLUMN;
        int half = IonSettingsMenu.BUTTON_WIDTH;
        field(left, MacroMenu.FIELDS_Y, half, IonMacro.MAX_NAME_LENGTH, macro.name);
        field(right, MacroMenu.FIELDS_Y, half, 256, macro.servers);
        button(KEY_ID, left, MacroMenu.BUTTONS_Y, half, keyMessage());
        button(MODE_ID, right, MacroMenu.BUTTONS_Y, half, MacroMenu.mode(macro).message());
        int lines = MacroMenu.lines(macro);
        for (int i = 0; i < lines; i++) {
            IonMacro.Message message = macro.messages.get(i);
            int y = MacroMenu.lineY(i);
            int x = left;
            if (i > 0) {
                button(WAIT_ID + i, x, y, MacroMenu.WAIT_WIDTH, MacroMenu.wait(message).message());
                x += MacroMenu.WAIT_WIDTH + MacroMenu.GAP;
            }
            field(x, y, MacroMenu.lineWidth(macro, i), IonMacro.MAX_MESSAGE_LENGTH, message.text);
            if (lines > 1) {
                button(REMOVE_ID + i, left + MacroMenu.WIDTH - MacroMenu.REMOVE_WIDTH, y, MacroMenu.REMOVE_WIDTH, MacroMenu.REMOVE_MESSAGE);
            }
        }
        if (MacroMenu.canAdd(macro)) {
            button(ADD_ID, left, MacroMenu.lineY(lines), half, MacroMenu.ADD_MESSAGE);
        }
        int footer = IonSettingsMenu.doneY(height);
        buttonList.add(new GuiButton(DELETE_ID, left, footer, half, IonSettingsMenu.BUTTON_HEIGHT,
                deleting ? MacroMenu.DELETE_CONFIRM : MacroMenu.DELETE));
        buttonList.add(new GuiButton(DONE_ID, right, footer, half, IonSettingsMenu.BUTTON_HEIGHT, I18n.format("gui.done")));
        if (focused >= 0 && focused < fields.size()) {
            fields.get(focused).setFocused(true);
        }
        scrollTo(scroll);
    }

    private void field(int x, int y, int fieldWidth, int maxLength, String text) {
        int inset = MacroMenu.FIELD_INSET;
        GuiTextField field = new GuiTextField(fields.size(), fontRendererObj, x + inset, y + inset, fieldWidth - 2 * inset,
                FIELD_HEIGHT);
        field.setMaxStringLength(maxLength);
        field.setText(text);
        field.setCursorPositionZero();
        fields.add(field);
        tops.put(field, y + inset);
    }

    private void button(int id, int x, int y, int buttonWidth, String label) {
        GuiButton button = new GuiButton(id, x, y, buttonWidth, IonSettingsMenu.BUTTON_HEIGHT, label);
        buttonList.add(button);
        tops.put(button, y);
    }

    private String keyMessage() {
        return "Key: " + (binding ? "> Press a Key <" : MacroGame.keyName(macro));
    }

    private void scrollTo(int target) {
        scroll = layout.clamp(target);
        for (GuiTextField field : fields) {
            field.yPosition = tops.get(field) - scroll;
        }
        for (GuiButton button : buttonList) {
            Integer top = tops.get(button);
            if (top != null) {
                button.yPosition = top - scroll;
            }
        }
    }

    private boolean inBand(int mouseY) {
        return mouseY >= layout.bandTop && mouseY < layout.bandBottom;
    }

    /** Moves the cursor to a field, and the field into sight. */
    private void focus(int index) {
        for (int i = 0; i < fields.size(); i++) {
            fields.get(i).setFocused(i == index);
        }
        int top = tops.get(fields.get(index));
        int bottom = top + IonSettingsMenu.BUTTON_HEIGHT;
        if (top - scroll < layout.bandTop + IonSettingsMenu.SECTION_GAP) {
            scrollTo(top - layout.bandTop - IonSettingsMenu.SECTION_GAP);
        } else if (bottom - scroll > layout.bandBottom - IonSettingsMenu.SECTION_GAP) {
            scrollTo(bottom - layout.bandBottom + IonSettingsMenu.SECTION_GAP);
        }
    }

    /** Takes what was typed into the macro. */
    private void store() {
        macro.name = fields.get(0).getText();
        macro.servers = fields.get(1).getText();
        for (int i = 2; i < fields.size(); i++) {
            macro.messages.get(i - 2).text = fields.get(i).getText();
        }
    }

    // ---- binding the key --------------------------------------------------------------------

    private void bind(int code) {
        macro.bind(String.valueOf(code), isCtrlKeyDown(), isShiftKeyDown(), isAltKeyDown());
        setBinding(false);
    }

    private void setBinding(boolean value) {
        binding = value;
        for (GuiButton button : buttonList) {
            if (button.id == KEY_ID) {
                button.displayString = keyMessage();
            }
        }
    }

    private static boolean modifier(int code) {
        switch (code) {
            case Keyboard.KEY_LCONTROL:
            case Keyboard.KEY_RCONTROL:
            case Keyboard.KEY_LSHIFT:
            case Keyboard.KEY_RSHIFT:
            case Keyboard.KEY_LMENU:
            case Keyboard.KEY_RMENU:
            case Keyboard.KEY_LMETA:
            case Keyboard.KEY_RMETA:
                return true;
            default:
                return false;
        }
    }

    @Override
    public void handleKeyboardInput() {
        if (!binding) {
            super.handleKeyboardInput();
            return;
        }
        // Raw, so that the game's own keys (F11, F2) can be seen here first.
        int code = MacroGame.eventKey();
        if (!Keyboard.getEventKeyState() || Keyboard.isRepeatEvent() || modifier(code)) {
            return;
        }
        if (code == Keyboard.KEY_ESCAPE) {
            macro.unbind();
            setBinding(false);
        } else {
            bind(code);
        }
    }

    // ---- input ------------------------------------------------------------------------------

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parent);
            return;
        }
        for (int i = 0; i < fields.size(); i++) {
            if (fields.get(i).isFocused()) {
                if (keyCode == Keyboard.KEY_TAB) {
                    focus(Math.floorMod(i + (isShiftKeyDown() ? -1 : 1), fields.size()));
                } else if (fields.get(i).textboxKeyTyped(typedChar, keyCode)) {
                    store();
                }
                return;
            }
        }
        if (keyCode == Keyboard.KEY_TAB) {
            focus(0);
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
        if (binding) {
            // The left and right button stay the game's own: a macro there would fire with every hit.
            if (mouseButton >= 2) {
                bind(mouseButton - 100);
            } else {
                setBinding(false);
            }
            return;
        }
        if (mouseButton != 0) {
            return;
        }
        if (layout.maxScroll > 0 && inBand(mouseY) && mouseX >= layout.scrollbarX
                && mouseX < layout.scrollbarX + IonSettingsMenu.SCROLLBAR_WIDTH) {
            int thumbY = layout.thumbY(scroll);
            boolean onThumb = mouseY >= thumbY && mouseY < thumbY + layout.thumbHeight();
            thumbGrab = onThumb ? mouseY - thumbY : layout.thumbHeight() / 2;
            draggingThumb = true;
            scrollTo(layout.scrollAt(mouseY - thumbGrab));
            return;
        }
        for (GuiTextField field : fields) {
            if (inBand(mouseY)) {
                field.mouseClicked(mouseX, mouseY, mouseButton);
            } else {
                field.setFocused(false);
            }
        }
        for (GuiButton button : buttonList) {
            if ((inBand(mouseY) || !tops.containsKey(button)) && button.mousePressed(mc, mouseX, mouseY)) {
                button.playPressSound(mc.getSoundHandler());
                actionPerformed(button);
                return;
            }
        }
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
    protected void actionPerformed(GuiButton button) {
        if (button.id == DELETE_ID) {
            if (deleting) {
                IonMacros.all().remove(macro);
                mc.displayGuiScreen(parent);
            } else {
                deleting = true;
                button.displayString = MacroMenu.DELETE_CONFIRM;
            }
        } else if (button.id == DONE_ID) {
            mc.displayGuiScreen(parent);
        } else if (button.id == KEY_ID) {
            setBinding(true);
        } else if (button.id == MODE_ID) {
            MacroMenu.mode(macro).cycle(isShiftKeyDown());
            build(-1);
        } else if (button.id == ADD_ID) {
            macro.messages.add(new IonMacro.Message("", 0));
            build(-1);
            focus(fields.size() - 1);
            scrollTo(layout.maxScroll);
        } else if (button.id >= REMOVE_ID) {
            macro.messages.remove(button.id - REMOVE_ID);
            build(-1);
        } else if (button.id >= WAIT_ID) {
            IonSettingsMenu.Choice wait = MacroMenu.wait(macro.messages.get(button.id - WAIT_ID));
            wait.cycle(isShiftKeyDown());
            button.displayString = wait.message();
        }
    }

    @Override
    public void updateScreen() {
        for (GuiTextField field : fields) {
            field.updateCursorCounter();
        }
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        MacroListScreen.save();
    }

    // ---- drawing ----------------------------------------------------------------------------

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        IonSettingsScreen.drawBand(layout, width);
        String title = MacroMenu.EDITOR_TITLE_REST;
        IonBrandText.draw(fontRendererObj, title, (width - IonBrandText.width(fontRendererObj, title)) / 2,
                (IonSettingsMenu.HEADER_HEIGHT - fontRendererObj.FONT_HEIGHT) / 2, 0xFFFFFF);

        IonSettingsScreen.startClip(mc, layout, height);
        int left = MacroMenu.left(width);
        label(MacroMenu.NAME, left, MacroMenu.LABELS_Y);
        label(MacroMenu.SERVERS, left + MacroMenu.RIGHT_COLUMN, MacroMenu.LABELS_Y);
        label(MacroMenu.messagesLabel(macro), left, MacroMenu.MESSAGES_LABEL_Y);
        for (int i = 0; i < fields.size(); i++) {
            GuiTextField field = fields.get(i);
            field.drawTextBox();
            String hint = i == 0 ? "" : i == 1 ? MacroMenu.SERVERS_HINT : MacroMenu.MESSAGE_HINT;
            if (field.getText().isEmpty() && !field.isFocused()) {
                fontRendererObj.drawStringWithShadow(hint, field.xPosition + 4, field.yPosition + (FIELD_HEIGHT - 8) / 2, IonBrand.TEXT_DIM);
            }
        }
        // A button only lights up under the mouse where it can be seen.
        int hoverY = inBand(mouseY) ? mouseY : Integer.MIN_VALUE;
        for (GuiButton button : buttonList) {
            if (tops.containsKey(button)) {
                button.drawButton(mc, mouseX, hoverY);
            }
        }
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        IonSettingsScreen.drawScrollbar(layout, scroll);
        for (GuiButton button : buttonList) {
            if (!tops.containsKey(button)) {
                button.drawButton(mc, mouseX, mouseY);
            }
        }

        String tooltip = tooltip(mouseX, hoverY);
        if (tooltip != null && !binding) {
            drawHoveringText(fontRendererObj.listFormattedStringToWidth(tooltip, IonSettingsMenu.TOOLTIP_WIDTH), mouseX, mouseY);
        }
    }

    private void label(String text, int x, int y) {
        fontRendererObj.drawStringWithShadow(text, x, y - scroll, IonSettingsMenu.HEADING_COLOR);
    }

    private String tooltip(int mouseX, int mouseY) {
        GuiTextField servers = fields.get(1);
        if (!servers.isFocused() && mouseX >= servers.xPosition && mouseX < servers.xPosition + FIELD_WIDTH
                && mouseY >= servers.yPosition && mouseY < servers.yPosition + FIELD_HEIGHT) {
            return MacroMenu.SERVERS_TOOLTIP;
        }
        for (GuiButton button : buttonList) {
            if (tops.containsKey(button) && button.isMouseOver()) {
                return button.id == KEY_ID ? MacroMenu.KEY_TOOLTIP : button.id == MODE_ID ? MacroMenu.mode(macro).tooltip()
                        : button.id >= WAIT_ID && button.id < REMOVE_ID ? MacroMenu.wait(macro.messages.get(button.id - WAIT_ID)).tooltip()
                        : null;
            }
        }
        return null;
    }
}
