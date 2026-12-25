package de.ionnetwork.client.gui;

import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonBlocks;
import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.IonSettingsMenu;
import de.ionnetwork.client.game.IonGame;
import de.ionnetwork.client.hud.HudEditorScreen;
import de.ionnetwork.client.macros.MacroListScreen;
import de.ionnetwork.client.textures.ModernTextures;
import de.ionnetwork.client.textures.ModernTexturesSelection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiConfirmOpenLink;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * ION Client's settings, opened from the "ION Client..." button in Options (or Forge's mod list),
 * and each of the pages its "Game" buttons open. Laid out by {@link IonSettingsMenu}; saved when
 * the screen closes, like vanilla's options.
 *
 * <p>When the options do not fit between header and footer they scroll, by mouse wheel, the arrow
 * keys or the scrollbar. The buttons stay plain {@link GuiButton}s that are moved and clipped to
 * the band, so the screen draws and clicks them itself instead of leaving that to {@link GuiScreen}.
 */
public class IonSettingsScreen extends GuiScreen {

    private static final int DONE_ID = 200;

    private final GuiScreen parent;
    /** The page shown, or null for the main screen. */
    private final String page;
    private final List<IonSettingsMenu.Item> items = new ArrayList<>();
    private IonSettingsMenu.Layout layout;
    /** The link waiting on vanilla's "open this link?" prompt. */
    private String pendingLink;
    /** How far the options are scrolled up; survives the screen being laid out again. */
    private int scroll;
    private boolean draggingThumb;
    /** Where on the thumb the mouse holds it, from its top edge. */
    private int thumbGrab;

    public IonSettingsScreen(GuiScreen parent) {
        this(parent, null);
    }

    public IonSettingsScreen(GuiScreen parent, String page) {
        this.parent = parent;
        this.page = page;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        items.clear();
        layout = IonSettingsMenu.layout(page == null ? IonSettingsMenu.sections(IonDisplayScale.get(), ModernTextures.enabled())
                : IonSettingsMenu.page(page, true, IonGame.zoomAvailable()), width, height);
        scroll = layout.clamp(scroll);
        draggingThumb = false;
        for (IonSettingsMenu.Slot slot : layout.slots) {
            GuiButton button;
            if (slot.item instanceof IonSettingsMenu.Choice) {
                IonSettingsMenu.Choice choice = (IonSettingsMenu.Choice) slot.item;
                button = new GuiButton(items.size(), slot.x, slot.y - scroll, slot.width, IonSettingsMenu.BUTTON_HEIGHT, choice.message());
                button.enabled = choice.enabled();
            } else {
                button = new GuiButton(items.size(), slot.x, slot.y - scroll, slot.width, IonSettingsMenu.BUTTON_HEIGHT, slot.item.label);
            }
            items.add(slot.item);
            buttonList.add(button);
        }
        buttonList.add(new GuiButton(DONE_ID, width / 2 - IonSettingsMenu.DONE_WIDTH / 2, IonSettingsMenu.doneY(height),
                IonSettingsMenu.DONE_WIDTH, IonSettingsMenu.BUTTON_HEIGHT, I18n.format("gui.done")));
    }

    /** Scrolls the options to {@code target} pixels, or as near as they go. */
    public void scrollTo(int target) {
        scroll = layout.clamp(target);
        for (int i = 0; i < layout.slots.size(); i++) {
            buttonList.get(i).yPosition = layout.slots.get(i).y - scroll;
        }
    }

    private boolean inBand(int mouseY) {
        return mouseY >= layout.bandTop && mouseY < layout.bandBottom;
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            scrollTo(scroll - Integer.signum(wheel) * IonSettingsMenu.SCROLL_STEP);
        }
    }

    /**
     * {@link GuiScreen} would click every button under the mouse, also the part of one that is
     * scrolled out of the band and lies under the header or over Done.
     */
    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0) {
            return;
        }
        if (layout.maxScroll > 0 && inBand(mouseY) && mouseX >= layout.scrollbarX
                && mouseX < layout.scrollbarX + IonSettingsMenu.SCROLLBAR_WIDTH) {
            int thumbY = layout.thumbY(scroll);
            boolean onThumb = mouseY >= thumbY && mouseY < thumbY + layout.thumbHeight();
            // A click beside the thumb brings its middle there.
            thumbGrab = onThumb ? mouseY - thumbY : layout.thumbHeight() / 2;
            draggingThumb = true;
            scrollTo(layout.scrollAt(mouseY - thumbGrab));
            return;
        }
        for (GuiButton button : buttonList) {
            if ((button.id == DONE_ID || inBand(mouseY)) && button.mousePressed(mc, mouseX, mouseY)) {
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
        if (!button.enabled) {
            return;
        }
        if (button.id == DONE_ID) {
            close();
            return;
        }
        IonSettingsMenu.Item item = items.get(button.id);
        if (item instanceof IonSettingsMenu.Choice) {
            IonSettingsMenu.Choice choice = (IonSettingsMenu.Choice) item;
            choice.cycle(isShiftKeyDown());
            button.displayString = choice.message();
            if (choice.resizesScreen) {
                // The GUI scale changed: lay the screen out again at its new scaled size.
                ScaledResolution resolution = new ScaledResolution(mc);
                setWorldAndResolution(mc, resolution.getScaledWidth(), resolution.getScaledHeight());
            }
        } else if (item instanceof IonSettingsMenu.Link) {
            pendingLink = ((IonSettingsMenu.Link) item).url;
            mc.displayGuiScreen(new GuiConfirmOpenLink(this, pendingLink, button.id, false));
        } else if (item instanceof IonSettingsMenu.Page) {
            mc.displayGuiScreen(new IonSettingsScreen(this, ((IonSettingsMenu.Page) item).id));
        } else if (item instanceof IonSettingsMenu.Action
                && IonSettingsMenu.ACTION_HUD_EDITOR.equals(((IonSettingsMenu.Action) item).id)) {
            mc.displayGuiScreen(new HudEditorScreen(this));
        } else if (item instanceof IonSettingsMenu.Action
                && IonSettingsMenu.ACTION_MACROS.equals(((IonSettingsMenu.Action) item).id)) {
            mc.displayGuiScreen(new MacroListScreen(this));
        }
    }

    @Override
    public void confirmClicked(boolean result, int id) {
        if (result && pendingLink != null) {
            openLink(pendingLink);
        }
        pendingLink = null;
        mc.displayGuiScreen(this);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            close();
            return;
        }
        if (keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN) {
            scrollTo(scroll + (keyCode == Keyboard.KEY_UP ? -1 : 1) * IonSettingsMenu.SCROLL_STEP);
            return;
        }
        if (keyCode == Keyboard.KEY_PRIOR || keyCode == Keyboard.KEY_NEXT) {
            scrollTo(scroll + (keyCode == Keyboard.KEY_PRIOR ? -1 : 1) * (layout.bandBottom - layout.bandTop));
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    /** Leaves the screen; a changed Modern Textures choice reloads the resources now, as Resource Packs' Done does. */
    private void close() {
        if (page == null) {
            ModernTexturesSelection.apply(mc);
        }
        mc.displayGuiScreen(parent);
    }

    @Override
    public void onGuiClosed() {
        IonBlocks.settingsChanged();
        try {
            IonSettings.save();
        } catch (IOException e) {
            IonClient.LOGGER.warn("Could not save the ION Client settings", e);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawBand(layout, width);

        String title = IonSettingsMenu.TITLE_REST + (page == null ? "" : " \u00b7 " + IonSettingsMenu.pageTitle(page));
        int titleWidth = IonBrandText.width(fontRendererObj, title);
        IonBrandText.draw(fontRendererObj, title, (width - titleWidth) / 2,
                (IonSettingsMenu.HEADER_HEIGHT - fontRendererObj.FONT_HEIGHT) / 2, 0xFFFFFF);

        startClip(mc, layout, height);
        for (IonSettingsMenu.Heading heading : layout.headings) {
            fontRendererObj.drawStringWithShadow(heading.text, heading.x, heading.y - scroll, IonSettingsMenu.HEADING_COLOR);
        }
        // A button only lights up under the mouse where it can be seen.
        int hoverY = inBand(mouseY) ? mouseY : Integer.MIN_VALUE;
        GuiButton done = null;
        for (GuiButton button : buttonList) {
            if (button.id == DONE_ID) {
                done = button;
            } else {
                button.drawButton(mc, mouseX, hoverY);
            }
        }
        GL11.glDisable(GL11.GL_SCISSOR_TEST);

        drawScrollbar(layout, scroll);
        if (done != null) {
            done.drawButton(mc, mouseX, mouseY);
        }

        for (GuiButton button : buttonList) {
            if (button.id != DONE_ID && button.isMouseOver()) {
                drawHoveringText(fontRendererObj.listFormattedStringToWidth(items.get(button.id).tooltip(), IonSettingsMenu.TOOLTIP_WIDTH),
                        mouseX, mouseY);
            }
        }
    }

    /** The darker band between header and footer, with the gradient line above it and the separator below. */
    public static void drawBand(IonSettingsMenu.Layout layout, int width) {
        int bandTop = layout.bandTop;
        int bandBottom = layout.bandBottom;
        drawRect(0, bandTop, width, bandBottom, IonSettingsMenu.BAND_FILL);
        IonBrandText.drawGradientLine(0, bandTop - IonSettingsMenu.SEPARATOR_HEIGHT, width, bandTop, width);
        drawRect(0, bandBottom, width, bandBottom + 1, IonSettingsMenu.FOOTER_LINE_DARK);
        drawRect(0, bandBottom + 1, width, bandBottom + 2, IonSettingsMenu.FOOTER_LINE_LIGHT);
    }

    /** Clips to the band until the scissor test is disabled. Scissor works in window pixels, counted from the bottom. */
    public static void startClip(Minecraft mc, IonSettingsMenu.Layout layout, int height) {
        double scale = (double) mc.displayHeight / height;
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(0, (int) Math.round((height - layout.bandBottom) * scale), mc.displayWidth,
                (int) Math.round((layout.bandBottom - layout.bandTop) * scale));
    }

    /** The scrollbar beside the band's contents; nothing when they all fit. */
    public static void drawScrollbar(IonSettingsMenu.Layout layout, int scroll) {
        if (layout.maxScroll == 0) {
            return;
        }
        int barLeft = layout.scrollbarX;
        int barRight = barLeft + IonSettingsMenu.SCROLLBAR_WIDTH;
        int thumbTop = layout.thumbY(scroll);
        int thumbBottom = thumbTop + layout.thumbHeight();
        drawRect(barLeft, layout.bandTop, barRight, layout.bandBottom, IonSettingsMenu.SCROLLBAR_TRACK);
        drawRect(barLeft, thumbTop, barRight, thumbBottom, IonSettingsMenu.SCROLLBAR_THUMB);
        drawRect(barLeft, thumbTop, barRight - 1, thumbBottom - 1, IonSettingsMenu.SCROLLBAR_THUMB_LIGHT);
    }

    /** Opens a web page in the system browser: xdg-open on Linux (AWT often cannot there), else AWT like vanilla. */
    private static void openLink(String url) {
        try {
            if (de.ionnetwork.client.compat.LinkOpener.open(url)) {
                return;
            }
            Class<?> desktop = Class.forName("java.awt.Desktop");
            Object instance = desktop.getMethod("getDesktop").invoke(null);
            desktop.getMethod("browse", URI.class).invoke(instance, new URI(url));
        } catch (Throwable t) {
            IonClient.LOGGER.error("Could not open {}", url, t);
        }
    }
}
