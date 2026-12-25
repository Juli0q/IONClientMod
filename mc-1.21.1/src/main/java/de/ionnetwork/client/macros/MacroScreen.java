package de.ionnetwork.client.macros;

import com.mojang.blaze3d.platform.InputConstants;
import de.ionnetwork.client.IonBrand;
import de.ionnetwork.client.IonSettingsMenu;
import de.ionnetwork.client.gui.IonBrandText;
import de.ionnetwork.client.gui.IonSettingsScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * One macro: its name, servers, key, what the key does and the messages. Every change goes into the
 * macro at once, so leaving the screen in any way keeps it.
 */
public class MacroScreen extends Screen {

    private final Screen parent;
    private final IonMacro macro;
    private IonSettingsMenu.Layout layout;
    /** What scrolls with the band, and where each is before scrolling. */
    private final List<AbstractWidget> widgets = new ArrayList<>();
    private final List<Integer> tops = new ArrayList<>();
    private EditBox lastLine;
    private Button keyButton;
    private Button delete;
    private Button done;
    private int scroll;
    private boolean draggingThumb;
    /** Where on the thumb the mouse holds it, from its top edge. */
    private int thumbGrab;
    /** Whether the next key pressed becomes the macro's. */
    private boolean binding;
    private boolean deleting;

    public MacroScreen(Screen parent, IonMacro macro) {
        super(IonBrandText.of(MacroMenu.EDITOR_TITLE_REST));
        this.parent = parent;
        this.macro = macro;
    }

    @Override
    protected void init() {
        layout = MacroMenu.editor(macro, width, height);
        draggingThumb = false;
        widgets.clear();
        tops.clear();
        int left = MacroMenu.left(width);
        int right = left + MacroMenu.RIGHT_COLUMN;
        int half = IonSettingsMenu.BUTTON_WIDTH;
        field(MacroMenu.NAME, "", left, MacroMenu.FIELDS_Y, half, IonMacro.MAX_NAME_LENGTH, macro.name, text -> macro.name = text);
        field(MacroMenu.SERVERS, MacroMenu.SERVERS_HINT, right, MacroMenu.FIELDS_Y, half, 256, macro.servers,
                text -> macro.servers = text).setTooltip(Tooltip.create(Component.literal(MacroMenu.SERVERS_TOOLTIP)));
        keyButton = place(Button.builder(keyMessage(), button -> setBinding(true))
                .tooltip(Tooltip.create(Component.literal(MacroMenu.KEY_TOOLTIP)))
                .bounds(left, 0, half, IonSettingsMenu.BUTTON_HEIGHT).build(), MacroMenu.BUTTONS_Y);
        IonSettingsMenu.Choice mode = MacroMenu.mode(macro);
        place(CycleButton.<Integer>builder(index -> Component.literal(mode.values().get(index)))
                .withValues(0, 1)
                .withInitialValue(mode.selected())
                .withTooltip(index -> Tooltip.create(Component.literal(mode.tooltip())))
                .create(right, 0, half, IonSettingsMenu.BUTTON_HEIGHT, Component.literal(mode.label), (button, index) -> {
                    mode.select(index);
                    rebuildLater();
                }), MacroMenu.BUTTONS_Y);

        int lines = MacroMenu.lines(macro);
        for (int i = 0; i < lines; i++) {
            IonMacro.Message message = macro.messages.get(i);
            int x = left;
            if (i > 0) {
                place(IonSettingsScreen.cycleButton(MacroMenu.wait(message), x, 0, MacroMenu.WAIT_WIDTH), MacroMenu.lineY(i));
                x += MacroMenu.WAIT_WIDTH + MacroMenu.GAP;
            }
            lastLine = field(MacroMenu.MESSAGE_HINT, MacroMenu.MESSAGE_HINT, x, MacroMenu.lineY(i), MacroMenu.lineWidth(macro, i),
                    IonMacro.MAX_MESSAGE_LENGTH, message.text, text -> message.text = text);
            if (lines > 1) {
                place(Button.builder(Component.literal(MacroMenu.REMOVE_MESSAGE), button -> {
                    macro.messages.remove(message);
                    rebuildLater();
                }).bounds(left + MacroMenu.WIDTH - MacroMenu.REMOVE_WIDTH, 0, MacroMenu.REMOVE_WIDTH, IonSettingsMenu.BUTTON_HEIGHT)
                        .build(), MacroMenu.lineY(i));
            }
        }
        if (MacroMenu.canAdd(macro)) {
            place(Button.builder(Component.literal(MacroMenu.ADD_MESSAGE), button -> {
                macro.messages.add(new IonMacro.Message("", 0));
                minecraft.tell(() -> {
                    rebuildWidgets();
                    setFocused(lastLine);
                    scrollTo(layout.maxScroll);
                });
            }).bounds(left, 0, half, IonSettingsMenu.BUTTON_HEIGHT).build(), MacroMenu.lineY(lines));
        }

        int footer = IonSettingsMenu.doneY(height);
        delete = addRenderableWidget(Button.builder(Component.literal(deleting ? MacroMenu.DELETE_CONFIRM : MacroMenu.DELETE), button -> {
            if (deleting) {
                IonMacros.all().remove(macro);
                onClose();
            } else {
                deleting = true;
                button.setMessage(Component.literal(MacroMenu.DELETE_CONFIRM));
            }
        }).bounds(left, footer, half, IonSettingsMenu.BUTTON_HEIGHT).build());
        done = addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(right, footer, half, IonSettingsMenu.BUTTON_HEIGHT).build());
        scrollTo(scroll);
    }

    /** Not from inside a button's own click, which goes on to focus the button. */
    private void rebuildLater() {
        minecraft.tell(this::rebuildWidgets);
    }

    /** Not a renderable: render() draws what is in the band itself, clipped to it. */
    private <T extends AbstractWidget> T place(T widget, int y) {
        widgets.add(widget);
        tops.add(y);
        return addWidget(widget);
    }

    private EditBox field(String label, String hint, int x, int y, int fieldWidth, int maxLength, String text, Consumer<String> store) {
        EditBox field = new EditBox(font, x, 0, fieldWidth, IonSettingsMenu.BUTTON_HEIGHT, Component.literal(label));
        field.setMaxLength(maxLength);
        field.setValue(text);
        field.moveCursorToStart(false);
        field.setHint(Component.literal(hint).withColor(IonBrand.TEXT_DIM & 0xFFFFFF));
        field.setResponder(store);
        return place(field, y);
    }

    private Component keyMessage() {
        return Component.literal("Key: " + (binding ? "> Press a Key <" : MacroGame.keyName(macro)));
    }

    private void scrollTo(int target) {
        scroll = layout.clamp(target);
        for (int i = 0; i < widgets.size(); i++) {
            widgets.get(i).setY(tops.get(i) - scroll);
        }
    }

    private boolean inBand(double mouseY) {
        return mouseY >= layout.bandTop && mouseY < layout.bandBottom;
    }

    // ---- binding the key --------------------------------------------------------------------

    private void setBinding(boolean value) {
        binding = value;
        keyButton.setMessage(keyMessage());
    }

    private void bind(InputConstants.Key key) {
        macro.bind(key.getName(), hasControlDown(), hasShiftDown(), hasAltDown());
        setBinding(false);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!binding) {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        // GLFW numbers the modifier keys in one block, from the left shift to the right super key.
        if (keyCode >= GLFW.GLFW_KEY_LEFT_SHIFT && keyCode <= GLFW.GLFW_KEY_RIGHT_SUPER) {
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            macro.unbind();
            setBinding(false);
        } else {
            bind(InputConstants.getKey(keyCode, scanCode));
        }
        return true;
    }

    // ---- input ------------------------------------------------------------------------------

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scrollTo(scroll - (int) Math.round(scrollY * IonSettingsMenu.SCROLL_STEP));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (binding) {
            // The left and right button stay the game's own: a macro there would fire with every hit.
            if (button >= 2) {
                bind(InputConstants.Type.MOUSE.getOrCreate(button));
            } else {
                setBinding(false);
            }
            return true;
        }
        if (button == 0 && layout.maxScroll > 0 && inBand(mouseY) && mouseX >= layout.scrollbarX
                && mouseX < layout.scrollbarX + IonSettingsMenu.SCROLLBAR_WIDTH) {
            int thumbY = layout.thumbY(scroll);
            boolean onThumb = mouseY >= thumbY && mouseY < thumbY + layout.thumbHeight();
            thumbGrab = onThumb ? (int) mouseY - thumbY : layout.thumbHeight() / 2;
            draggingThumb = true;
            scrollTo(layout.scrollAt((int) mouseY - thumbGrab));
            return true;
        }
        if (!inBand(mouseY)) {
            // What is scrolled half out of the band still reaches under the header or over the footer.
            for (Button footer : new Button[]{delete, done}) {
                if (footer.mouseClicked(mouseX, mouseY, button)) {
                    setFocused(footer);
                    return true;
                }
            }
            setFocused(null);
            return false;
        }
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        setFocused(null);
        return false;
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

    /** Tab and the arrow keys can reach a widget that is scrolled out of sight: bring it back in. */
    @Override
    public void setFocused(GuiEventListener focused) {
        super.setFocused(focused);
        int index = widgets.indexOf(focused);
        if (index < 0 || layout.maxScroll == 0) {
            return;
        }
        int top = tops.get(index);
        int bottom = top + IonSettingsMenu.BUTTON_HEIGHT;
        if (top - scroll < layout.bandTop + IonSettingsMenu.SECTION_GAP) {
            scrollTo(top - layout.bandTop - IonSettingsMenu.SECTION_GAP);
        } else if (bottom - scroll > layout.bandBottom - IonSettingsMenu.SECTION_GAP) {
            scrollTo(bottom - layout.bandBottom + IonSettingsMenu.SECTION_GAP);
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        MacroListScreen.save();
    }

    // ---- drawing ----------------------------------------------------------------------------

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
        label(graphics, MacroMenu.NAME, left, MacroMenu.LABELS_Y);
        label(graphics, MacroMenu.SERVERS, left + MacroMenu.RIGHT_COLUMN, MacroMenu.LABELS_Y);
        label(graphics, MacroMenu.messagesLabel(macro), left, MacroMenu.MESSAGES_LABEL_Y);
        for (AbstractWidget widget : widgets) {
            widget.render(graphics, mouseX, mouseY, partialTick);
        }
        graphics.disableScissor();
        IonSettingsScreen.drawScrollbar(graphics, layout, scroll);
    }

    private void label(GuiGraphics graphics, String text, int x, int y) {
        graphics.drawString(font, text, x, y - scroll, IonSettingsMenu.HEADING_COLOR, true);
    }
}
