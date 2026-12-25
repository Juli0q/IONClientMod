package de.ionnetwork.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.IonSettingsMenu;
import de.ionnetwork.client.hud.HudEditorScreen;
import de.ionnetwork.client.macros.MacroListScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * ION Client's settings, opened from the "ION Client..." button in Options (or the loader's mod
 * list), and each of the pages its "Game" buttons open. Laid out by {@link IonSettingsMenu}; saved
 * when the screen closes, like vanilla's options.
 *
 * <p>When the options do not fit between header and footer they scroll, by mouse wheel, by moving
 * the keyboard focus or with the scrollbar. The buttons are plain widgets that are moved and clipped
 * to the band, so the screen draws them itself and keeps clicks outside the band away from them.
 */
public class IonSettingsScreen extends Screen {

    // AbstractSelectionList keeps these private; the band is drawn like one of its lists.
    private static final ResourceLocation LIST_BACKGROUND = ResourceLocation.withDefaultNamespace("textures/gui/menu_list_background.png");
    private static final ResourceLocation INWORLD_LIST_BACKGROUND = ResourceLocation.withDefaultNamespace("textures/gui/inworld_menu_list_background.png");

    private final Screen parent;
    /** The page shown, or null for the main screen. */
    private final String page;
    private IonSettingsMenu.Layout layout;
    /** The option buttons, in the order of the layout's slots. */
    private final List<AbstractWidget> options = new ArrayList<>();
    private Button done;
    /** How far the options are scrolled up; survives the screen being laid out again. */
    private int scroll;
    private boolean draggingThumb;
    /** Where on the thumb the mouse holds it, from its top edge. */
    private int thumbGrab;

    public IonSettingsScreen(Screen parent) {
        this(parent, null);
    }

    public IonSettingsScreen(Screen parent, String page) {
        super(IonBrandText.of(IonSettingsMenu.TITLE_REST + (page == null ? "" : " \u00b7 " + IonSettingsMenu.pageTitle(page))));
        this.parent = parent;
        this.page = page;
    }

    @Override
    protected void init() {
        layout = IonSettingsMenu.layout(page == null ? IonSettingsMenu.sections(0, false) : IonSettingsMenu.page(page, false, true),
                width, height);
        options.clear();
        draggingThumb = false;
        for (IonSettingsMenu.Slot slot : layout.slots) {
            AbstractWidget option;
            if (slot.item instanceof IonSettingsMenu.Choice) {
                option = cycleButton((IonSettingsMenu.Choice) slot.item, slot.x, slot.y, slot.width);
            } else if (slot.item instanceof IonSettingsMenu.Link) {
                IonSettingsMenu.Link link = (IonSettingsMenu.Link) slot.item;
                option = Button.builder(Component.literal(link.label), ConfirmLinkScreen.confirmLink(this, link.url, true))
                        .tooltip(Tooltip.create(Component.literal(link.tooltip())))
                        .bounds(slot.x, slot.y, slot.width, IonSettingsMenu.BUTTON_HEIGHT)
                        .build();
            } else if (slot.item instanceof IonSettingsMenu.Page) {
                String id = ((IonSettingsMenu.Page) slot.item).id;
                option = opener(slot, () -> new IonSettingsScreen(this, id));
            } else if (slot.item instanceof IonSettingsMenu.Action
                    && IonSettingsMenu.ACTION_HUD_EDITOR.equals(((IonSettingsMenu.Action) slot.item).id)) {
                option = opener(slot, () -> new HudEditorScreen(this));
            } else if (slot.item instanceof IonSettingsMenu.Action
                    && IonSettingsMenu.ACTION_MACROS.equals(((IonSettingsMenu.Action) slot.item).id)) {
                option = opener(slot, () -> new MacroListScreen(this));
            } else {
                throw new IllegalStateException("No button for the setting " + slot.item.label);
            }
            // Not a renderable: render() draws the options itself, clipped to the band.
            options.add(addWidget(option));
        }
        done = addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(width / 2 - IonSettingsMenu.DONE_WIDTH / 2, IonSettingsMenu.doneY(height), IonSettingsMenu.DONE_WIDTH,
                        IonSettingsMenu.BUTTON_HEIGHT)
                .build());
        scrollTo(scroll);
    }

    /** Scrolls the options to {@code target} pixels, or as near as they go. */
    public void scrollTo(int target) {
        scroll = layout.clamp(target);
        for (int i = 0; i < options.size(); i++) {
            options.get(i).setY(layout.slots.get(i).y - scroll);
        }
    }

    private boolean inBand(double mouseY) {
        return mouseY >= layout.bandTop && mouseY < layout.bandBottom;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scrollTo(scroll - (int) Math.round(scrollY * IonSettingsMenu.SCROLL_STEP));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && layout.maxScroll > 0 && inBand(mouseY) && mouseX >= layout.scrollbarX
                && mouseX < layout.scrollbarX + IonSettingsMenu.SCROLLBAR_WIDTH) {
            int thumbY = layout.thumbY(scroll);
            boolean onThumb = mouseY >= thumbY && mouseY < thumbY + layout.thumbHeight();
            // A click beside the thumb brings its middle there.
            thumbGrab = onThumb ? (int) mouseY - thumbY : layout.thumbHeight() / 2;
            draggingThumb = true;
            scrollTo(layout.scrollAt((int) mouseY - thumbGrab));
            return true;
        }
        if (!inBand(mouseY)) {
            // An option scrolled half out of the band still reaches under the header or over Done.
            if (done.mouseClicked(mouseX, mouseY, button)) {
                setFocused(done);
                return true;
            }
            return false;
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

    /** Tab and the arrow keys can reach an option that is scrolled out of sight: bring it back in. */
    @Override
    public void setFocused(GuiEventListener focused) {
        super.setFocused(focused);
        int index = options.indexOf(focused);
        if (index < 0 || layout.maxScroll == 0) {
            return;
        }
        int top = layout.slots.get(index).y;
        int bottom = top + IonSettingsMenu.BUTTON_HEIGHT;
        if (top - scroll < layout.bandTop + IonSettingsMenu.SECTION_GAP) {
            scrollTo(top - layout.bandTop - IonSettingsMenu.SECTION_GAP);
        } else if (bottom - scroll > layout.bandBottom - IonSettingsMenu.SECTION_GAP) {
            scrollTo(bottom - layout.bandBottom + IonSettingsMenu.SECTION_GAP);
        }
    }

    /** A button that opens another screen, which comes back to this one. */
    private Button opener(IonSettingsMenu.Slot slot, java.util.function.Supplier<Screen> screen) {
        return Button.builder(Component.literal(slot.item.label), button -> minecraft.setScreen(screen.get()))
                .tooltip(Tooltip.create(Component.literal(slot.item.tooltip())))
                .bounds(slot.x, slot.y, slot.width, IonSettingsMenu.BUTTON_HEIGHT)
                .build();
    }

    public static CycleButton<Integer> cycleButton(IonSettingsMenu.Choice choice, int x, int y, int width) {
        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < choice.values().size(); i++) {
            indices.add(i);
        }
        Tooltip tooltip = Tooltip.create(Component.literal(choice.tooltip()));
        CycleButton<Integer> button = CycleButton.<Integer>builder(index -> Component.literal(choice.values().get(index)))
                .withValues(indices)
                .withInitialValue(choice.selected())
                .withTooltip(index -> tooltip)
                .create(x, y, width, IonSettingsMenu.BUTTON_HEIGHT, Component.literal(choice.label),
                        (cycle, index) -> choice.select(index));
        button.active = choice.enabled();
        return button;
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

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        drawBand(graphics, layout, width, minecraft.level != null);
    }

    /** The darker band between header and footer, as behind vanilla's lists, with the gradient line above it. */
    public static void drawBand(GuiGraphics graphics, IonSettingsMenu.Layout layout, int width, boolean inWorld) {
        int bandTop = layout.bandTop;
        int bandBottom = layout.bandBottom;
        Screen.renderMenuBackgroundTexture(graphics, inWorld ? INWORLD_LIST_BACKGROUND : LIST_BACKGROUND, 0, bandTop, 0.0F, 0.0F,
                width, bandBottom - bandTop);
        RenderSystem.enableBlend();
        graphics.blit(inWorld ? Screen.INWORLD_FOOTER_SEPARATOR : Screen.FOOTER_SEPARATOR, 0, bandBottom, 0.0F, 0.0F, width, 2, 32, 2);
        RenderSystem.disableBlend();
        // In place of vanilla's grey header separator: the logo gradient, swept across the screen.
        for (int x = 0; x < width; x++) {
            graphics.fill(x, bandTop - IonSettingsMenu.SEPARATOR_HEIGHT, x + 1, bandTop, IonSettingsMenu.separatorColor(x, width));
        }
    }

    /** The scrollbar beside the band's contents; nothing when they all fit. */
    public static void drawScrollbar(GuiGraphics graphics, IonSettingsMenu.Layout layout, int scroll) {
        if (layout.maxScroll == 0) {
            return;
        }
        int barLeft = layout.scrollbarX;
        int barRight = barLeft + IonSettingsMenu.SCROLLBAR_WIDTH;
        int thumbTop = layout.thumbY(scroll);
        int thumbBottom = thumbTop + layout.thumbHeight();
        graphics.fill(barLeft, layout.bandTop, barRight, layout.bandBottom, IonSettingsMenu.SCROLLBAR_TRACK);
        graphics.fill(barLeft, thumbTop, barRight, thumbBottom, IonSettingsMenu.SCROLLBAR_THUMB);
        graphics.fill(barLeft, thumbTop, barRight - 1, thumbBottom - 1, IonSettingsMenu.SCROLLBAR_THUMB_LIGHT);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, (IonSettingsMenu.HEADER_HEIGHT - font.lineHeight) / 2, 0xFFFFFF);

        // The band's contents, clipped to it; a widget only counts as hovered inside the clip.
        graphics.enableScissor(0, layout.bandTop, width, layout.bandBottom);
        for (IonSettingsMenu.Heading heading : layout.headings) {
            graphics.drawString(font, heading.text, heading.x, heading.y - scroll, IonSettingsMenu.HEADING_COLOR, true);
        }
        for (AbstractWidget option : options) {
            option.render(graphics, mouseX, mouseY, partialTick);
        }
        graphics.disableScissor();

        drawScrollbar(graphics, layout, scroll);
    }
}
